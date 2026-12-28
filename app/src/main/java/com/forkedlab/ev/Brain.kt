package com.forkedlab.ev

import com.forkedlab.ev.core.LineBuffer
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class BrainError(message: String) : Exception(message)

/**
 * Talks to Google Gemini over the Messages-style generateContent API with SSE streaming.
 * Plain HTTP on purpose: no extra libraries to load at start, and a line can be acted on the moment it arrives.
 */
class Brain(private val config: Config) {
    @Volatile private var live: HttpURLConnection? = null
    @Volatile var cancelled = false; private set

    class Reply(val text: String, val stop: String, val cached: Long, val input: Long, val output: Long, val written: Long = 0)

    fun begin() { cancelled = false }
    fun cancel() {
        cancelled = true
        val c = live
        Thread { runCatching { c?.disconnect() } }.start()
    }

    /** Opens the connection while the person is still talking, so the first request doesn't pay for the handshake. */
    fun warmUp() = Thread {
        runCatching {
            (URL("https://generativelanguage.googleapis.com/").openConnection() as HttpURLConnection).run {
                requestMethod = "HEAD"; connectTimeout = 3000; readTimeout = 3000
                responseCode
                (errorStream ?: inputStream)?.use { it.readBytes() }
            }
        }
    }.start()

    private class Silent(e: Exception) : Exception(e)

    /** An answer normally starts within about a second. If nothing at all comes back, the connection is stuck, so ask once more on a new one. */
    fun ask(system: String, messages: JSONArray, onFirstText: () -> Unit, onLine: (String) -> Unit): Reply =
        try { once(system, messages, onFirstText, onLine, 6000) } catch (_: Silent) {
            try { once(system, messages, onFirstText, onLine, 12000) } catch (e: Silent) { throw BrainError("No connection to Gemini (${e.cause?.javaClass?.simpleName}).") }
        }

    /** Converts the app's conversation format into Gemini contents; images go inline. */
    private fun contents(messages: JSONArray): JSONArray {
        val out = JSONArray()
        for (i in 0 until messages.length()) {
            val m = messages.getJSONObject(i)
            val parts = JSONArray()
            val blocks = m.getJSONArray("content")
            for (j in 0 until blocks.length()) {
                val b = blocks.getJSONObject(j)
                when (b.optString("type")) {
                    "text" -> parts.put(JSONObject().put("text", b.getString("text")))
                    "image" -> {
                        val src = b.getJSONObject("source")
                        parts.put(JSONObject().put("inlineData", JSONObject()
                            .put("mimeType", src.optString("media_type", "image/jpeg"))
                            .put("data", src.getString("data"))))
                    }
                }
            }
            if (parts.length() > 0) out.put(JSONObject()
                .put("role", if (m.getString("role") == "assistant") "model" else "user")
                .put("parts", parts))
        }
        return out
    }

    private fun once(system: String, messages: JSONArray, onFirstText: () -> Unit, onLine: (String) -> Unit, patience: Int): Reply {
        var answered = false
        val key = config.apiKey
        if (key.isEmpty()) throw BrainError("Add your Gemini API key in the app first.")
        val model = config.model
        val body = JSONObject()
            .put("contents", contents(messages))
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("generationConfig", JSONObject()
                .put("maxOutputTokens", 2048)
                .put("thinkingConfig", JSONObject().put("thinkingLevel", "low")))
        val c = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:streamGenerateContent?alt=sse")
            .openConnection() as HttpURLConnection
        live = c
        try {
            if (cancelled) throw BrainError("cancelled")
            c.requestMethod = "POST"; c.doOutput = true
            c.connectTimeout = 4000; c.readTimeout = patience
            c.setRequestProperty("content-type", "application/json")
            c.setRequestProperty("x-goog-api-key", key)
            val bytes = body.toString().toByteArray()
            c.setFixedLengthStreamingMode(bytes.size)
            c.outputStream.use { it.write(bytes) }
            val code = c.responseCode; answered = true
            if (code != 200) {
                val e = c.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val msg = runCatching { JSONObject(e).getJSONObject("error").getString("message") }.getOrDefault("error $code")
                throw BrainError(msg.take(200))
            }
            val all = StringBuilder()
            var stop = ""
            var first = true
            var cached = 0L; var written = 0L; var input = 0L; var output = 0L
            val lines = LineBuffer { if (!cancelled) onLine(it) }
            c.inputStream.bufferedReader().use { r ->
                while (!cancelled) {
                    val s = r.readLine() ?: break
                    if (!s.startsWith("data:")) continue
                    val payload = s.substring(5).trim()
                    if (payload.isEmpty() || payload == "[DONE]" || payload == "DONE") break
                    val d = JSONObject(payload)
                    if (d.has("error")) throw BrainError(d.getJSONObject("error").optString("message", "stream error").take(200))
                    d.optJSONObject("usageMetadata")?.let {
                        input = it.optLong("promptTokenCount")
                        cached = it.optLong("cachedContentTokenCount")
                        output = it.optLong("candidatesTokenCount")
                        written = 0
                    }
                    val block = d.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
                    if (block.isNotEmpty()) { stop = "refusal"; break }
                    val cand = d.optJSONArray("candidates")?.optJSONObject(0) ?: continue
                    val parts = cand.optJSONObject("content")?.optJSONArray("parts")
                    if (parts != null) for (j in 0 until parts.length()) {
                        val p = parts.getJSONObject(j)
                        if (p.optBoolean("thought")) continue
                        val t = p.optString("text")
                        if (t.isEmpty()) continue
                        if (first) { first = false; onFirstText() }
                        all.append(t); lines.add(t)
                    }
                    when (cand.optString("finishReason")) {
                        "MAX_TOKENS" -> stop = "max_tokens"
                        "SAFETY", "RECITATION", "BLOCKLIST", "PROHIBITED_CONTENT", "SPII" -> stop = "refusal"
                        "STOP" -> if (stop.isEmpty()) stop = "STOP"
                    }
                }
            }
            // A half-written last line after the length limit could be a wrong action, so it is dropped.
            if (stop != "max_tokens" && stop != "refusal") lines.end()
            return Reply(all.toString(), if (cancelled) "cancelled" else stop.ifEmpty { "STOP" }, cached, input, output, written)
        } catch (e: java.io.IOException) {
            if (cancelled) return Reply("", "cancelled", 0, 0, 0)
            if (!answered) throw Silent(e)
            throw BrainError("No connection to Gemini (${e.javaClass.simpleName}).")
        } finally { live = null }
    }
}
