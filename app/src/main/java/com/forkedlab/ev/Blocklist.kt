package com.forkedlab.ev

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.forkedlab.ev.core.Screen
import java.io.File

/** Apps the assistant may not open or control. Stored as package names in the app's private folder. */
class Blocklist(ctx: Context) {
    private val file = File(ctx.filesDir, "blocklist.txt")
    private val pm = ctx.packageManager
    @Volatile private var pkgs: Set<String> = runCatching {
        file.readLines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }.getOrDefault(emptySet())

    val all: Set<String> get() = pkgs
    fun has(pkg: String) = pkg.isNotEmpty() && pkg in pkgs

    @Synchronized fun set(list: Collection<String>) {
        pkgs = list.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        file.writeText(pkgs.joinToString("\n"))
    }
    @Synchronized fun add(pkg: String) = set(pkgs + pkg)
    @Synchronized fun remove(pkg: String) = set(pkgs - pkg)

    fun label(pkg: String) = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)

    /** Apps with a launcher entry: display label to package name. */
    fun installed(): List<Pair<String, String>> = runCatching {
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .mapNotNull { runCatching { pm.getApplicationLabel(it.activityInfo.applicationInfo).toString() to it.activityInfo.packageName }.getOrNull() }
            .distinctBy { it.second }.sortedBy { it.first.lowercase() }
    }.getOrDefault(emptyList())

    /** Matches a typed app name against the labels of blocked apps. */
    fun blockedName(name: String): String? {
        val q = Screen.norm(name)
        if (q.isEmpty()) return null
        return installed().firstOrNull { (it.second in pkgs) && (Screen.norm(it.first) == q || Screen.norm(it.first).startsWith(q)) }?.second
    }

    companion object { @Volatile var me: Blocklist? = null }
}
