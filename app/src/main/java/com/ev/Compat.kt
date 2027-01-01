package com.ev

import android.content.Context
import android.graphics.Point
import android.graphics.Rect
import android.os.Build
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo

/** Small API-level helpers so E.V runs cleanly on Android 7.0+ (API 24 and up). */
object Compat {
    data class BarInsets(val left: Int, val bottom: Int, val right: Int)

    /** hintText and isShowingHintText arrived in API 26; older devices only have contentDescription. */
    fun hintText(n: AccessibilityNodeInfo): CharSequence? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) n.hintText else null

    fun showingHintText(n: AccessibilityNodeInfo): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) n.isShowingHintText else false

    fun windowBounds(ctx: Context): Rect {
        val wm = ctx.getSystemService(WindowManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return wm.maximumWindowMetrics.bounds
        }
        val p = Point()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealSize(p)
        return Rect(0, 0, p.x, p.y)
    }

    fun currentBounds(ctx: Context): Rect {
        val wm = ctx.getSystemService(WindowManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return wm.currentWindowMetrics.bounds
        }
        return windowBounds(ctx)
    }

    fun statusBarHeight(ctx: Context): Int {
        val wm = ctx.getSystemService(WindowManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return wm.maximumWindowMetrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
        }
        return dimen(ctx, "status_bar_height")
    }

    fun navBarInsets(ctx: Context): BarInsets {
        val wm = ctx.getSystemService(WindowManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val ins = wm.maximumWindowMetrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars())
            return BarInsets(ins.left, ins.bottom, ins.right)
        }
        val real = Point()
        val usable = Point()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealSize(real)
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getSize(usable)
        val dh = (real.y - usable.y).coerceAtLeast(0)
        val dw = (real.x - usable.x).coerceAtLeast(0)
        val navFallback = dimen(ctx, "navigation_bar_height")
        return if (dw > dh) {
            BarInsets(0, 0, dw)
        } else {
            BarInsets(0, if (dh > 0) dh else navFallback, 0)
        }
    }

    private fun dimen(ctx: Context, name: String): Int {
        val id = ctx.resources.getIdentifier(name, "dimen", "android")
        return if (id > 0) ctx.resources.getDimensionPixelSize(id) else 0
    }
}
