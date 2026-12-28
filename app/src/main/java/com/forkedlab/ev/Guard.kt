package com.forkedlab.ev

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityWindowInfo

/** Thrown whenever an action targets a forbidden app. */
class Blocked(val pkg: String) : Exception("blocked: $pkg")

/**
 * Single gate for the blocklist. Checked before reading the screen and before every gesture,
 * so a forbidden app stays untouchable even when the person opens it themselves.
 */
object Guard {
    @Volatile var service: AccessibilityService? = null
    @Volatile var blocklist: Blocklist? = null

    /** Package of the app currently on screen. */
    fun foreground(): String? {
        val s = service ?: return null
        val wins = runCatching { s.windows }.getOrDefault(emptyList())
        val active = wins.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isActive }
            ?: wins.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        return active?.root?.packageName?.toString()
            ?: runCatching { s.rootInActiveWindow?.packageName?.toString() }.getOrNull()
    }

    /** Returns the foreground package if it is forbidden, else null. */
    fun blocked(): String? = foreground()?.takeIf { blocklist?.has(it) == true }

    /** Refuses to read or control the screen while a forbidden app is in front. */
    @Throws(Blocked::class)
    fun check() { blocked()?.let { throw Blocked(it) } }

    /** Refuses to open or interact with a specific package. */
    @Throws(Blocked::class)
    fun checkPackage(pkg: String) { if (blocklist?.has(pkg) == true) throw Blocked(pkg) }

    fun label(pkg: String) = blocklist?.label(pkg) ?: pkg

    /** Tells the model which apps are off limits, though the phone enforces it either way. */
    fun note(): String {
        val b = blocklist?.all.orEmpty()
        if (b.isEmpty()) return ""
        return "\n\nBLOCKED APPS — the person forbids these. Never open, read or touch them, and never try to work around this: " +
            b.joinToString(", ") { "${label(it)} ($it)" }
    }
}
