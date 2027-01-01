package com.ev

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Reads the notifications that are on the phone right now. Nothing is stored and nothing is sent anywhere. */
class Inbox : NotificationListenerService() {
    class Msg(val app: String, val pkg: String, val from: String, val lines: List<String>, val at: Long, val chat: Boolean, val mail: Boolean, val answer: Notification.Action?, val open: PendingIntent?)

    override fun onListenerConnected() { me = this }
    override fun onListenerDisconnected() { me = null }

    fun all(): List<Msg> = runCatching { activeNotifications }.getOrNull().orEmpty()
        // A work profile is somebody else's business.
        .filter { it.user == Process.myUserHandle() && !it.isOngoing && it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 }
        .filter { it.packageName != packageName || BuildConfig.TESTS }
        .filter { Guard.blocklist?.has(it.packageName) != true }
        .mapNotNull(::read).sortedByDescending { it.at }

    private fun read(s: StatusBarNotification): Msg? {
        val n = s.notification; val x = n.extras
        val title = x.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val chat = n.category == Notification.CATEGORY_MESSAGE || x.containsKey(Notification.EXTRA_MESSAGES) || s.packageName in CHATS
        val parts = messages(x)
        val lastFrom = parts.lastOrNull()?.sender
        val lines = if (parts.isNotEmpty()) parts.takeLastWhile { it.sender == lastFrom }.takeLast(3).mapNotNull { it.text }
            else listOfNotNull((x.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: x.getCharSequence(Notification.EXTRA_TEXT))?.toString())
        val group = x.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
        val from = when { lastFrom == null -> title; group.isNullOrBlank() || group == lastFrom -> lastFrom; else -> "$lastFrom, $group" }
        if (from.isBlank() && lines.isEmpty()) return null
        val label = runCatching { packageManager.run { getApplicationLabel(getApplicationInfo(s.packageName, 0)).toString() } }.getOrDefault("")
        val answer = n.actions?.firstOrNull { a -> a.remoteInputs?.any { it.allowFreeFormInput } == true }
        return Msg(label, s.packageName, from, lines, s.postTime, chat, n.category == Notification.CATEGORY_EMAIL || s.packageName in MAIL, answer, n.contentIntent)
    }

    private class Part(val sender: String?, val text: String?)

    /** MessagingStyle bundles changed shape between API 24 and 30; read whichever this phone uses. */
    @Suppress("DEPRECATION")
    private fun messages(x: Bundle): List<Part> {
        val arr = x.getParcelableArray(Notification.EXTRA_MESSAGES) ?: return emptyList()
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            return Notification.MessagingStyle.Message.getMessagesFromBundleArray(arr).map { m ->
                val from = if (android.os.Build.VERSION.SDK_INT >= 28) m.senderPerson?.name?.toString() else m.sender?.toString()
                Part(from, m.text?.toString())
            }
        }
        return arr.mapNotNull { it as? Bundle }.map { b ->
            val from = if (android.os.Build.VERSION.SDK_INT >= 28) {
                (b.getParcelable<android.app.Person>("senderPerson")?.name ?: b.getCharSequence("sender"))?.toString()
            } else b.getCharSequence("sender")?.toString()
            Part(from, b.getCharSequence("text")?.toString())
        }
    }

    companion object {
        @Volatile var me: Inbox? = null; private set
        private val CHATS = setOf("com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "com.viber.voip", "com.facebook.orca", "com.instagram.android", "com.google.android.apps.messaging", "com.samsung.android.messaging", "com.discord", "org.thoughtcrime.securesms")
        private val MAIL = setOf("com.google.android.gm", "com.microsoft.office.outlook", "com.samsung.android.email.provider")

        /** Answers from the notification itself, so the app doesn't even have to open. */
        fun answer(ctx: Context, m: Msg, text: String): Boolean {
            if (Guard.blocklist?.has(m.pkg) == true) throw Blocked(m.pkg)
            val a = m.answer ?: return false
            val fill = Intent(); val b = Bundle()
            a.remoteInputs.filter { it.allowFreeFormInput }.forEach { b.putCharSequence(it.resultKey, text) }
            RemoteInput.addResultsToIntent(a.remoteInputs, fill, b)
            return runCatching { a.actionIntent.send(ctx, 0, fill) }.isSuccess
        }
    }
}
