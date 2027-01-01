package com.ev

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import com.ev.core.Dir
import com.ev.core.El
import com.ev.core.Screen
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.hypot

/** Real touches, with the pointer flying to each place first so you can see what it presses. */
class Hands(private val s: AccessibilityService, private val overlay: Overlay, private val watch: Stopwatch) {
    /** Our own touches also show up as touches. This is how the "you touched the screen, so I stop" check tells them apart. */
    @Volatile var busyUntil = 0L; private set

    fun tap(x: Int, y: Int, long: Boolean = false): Boolean {
        Guard.check()
        overlay.fly(x, y, press = true)
        return play(listOf(Path().apply { moveTo(x.toFloat(), y.toFloat()) } to if (long) 650L else 45L))
    }

    /** Double tap / double click at (x, y) within Android's double-tap window. */
    fun doubleTap(x: Int, y: Int): Boolean {
        Guard.check()
        overlay.fly(x, y, press = true)
        val p1 = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
        val p2 = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
        return play(listOf(p1 to 45L, p2 to 45L), gap = 75L)
    }

    /** Presses the button itself instead of the spot it was seen at, so a page that is still sliding in can't make us hit its neighbour. */
    fun press(x: Int, y: Int, n: AccessibilityNodeInfo?, long: Boolean = false): Boolean {
        Guard.check()
        if (n == null || !n.refresh()) return false
        if (long && !n.isLongClickable) return false
        if (!long && !n.isClickable) return false
        overlay.fly(x, y, press = true)
        watch.action()
        busyUntil = SystemClock.uptimeMillis() + 400
        return n.performAction(if (long) AccessibilityNodeInfo.ACTION_LONG_CLICK else AccessibilityNodeInfo.ACTION_CLICK)
    }

    /** Press-and-hold at (fromX, fromY), drag to (toX, toY), and release as a single continuous gesture. */
    fun drag(fromX: Int, fromY: Int, toX: Int, toY: Int, holdMs: Long = 500L, moveMs: Long = 450L): Boolean {
        Guard.check()
        val hold = holdMs.coerceAtLeast(0L)
        val move = moveMs.coerceIn(100L, 4000L)
        val movePath = Path().apply {
            moveTo(fromX.toFloat(), fromY.toFloat())
            lineTo(toX.toFloat(), toY.toFloat())
        }
        overlay.fly(fromX, fromY, press = true)
        overlay.trail(movePath, hold + move)
        val g = GestureDescription.Builder()
        if (hold > 0L) {
            val holdPath = Path().apply { moveTo(fromX.toFloat(), fromY.toFloat()) }
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                val start = GestureDescription.StrokeDescription(holdPath, 0L, hold, true)
                g.addStroke(start)
                g.addStroke(start.continueStroke(movePath, hold, move, false))
            } else {
                // API 24-25 has no continueStroke: a hold stroke followed by the move stroke at the same point.
                g.addStroke(GestureDescription.StrokeDescription(holdPath, 0L, hold))
                g.addStroke(GestureDescription.StrokeDescription(movePath, hold, move))
            }
        } else {
            g.addStroke(GestureDescription.StrokeDescription(movePath, 0L, move))
        }
        return dispatch(g.build(), hold + move)
    }

    fun swipe(d: Dir, sc: Screen, fast: Boolean): Boolean {
        Guard.check()
        val cx = sc.w / 2f; val cy = sc.h * .55f; val dx = sc.w * .28f; val dy = sc.h * .16f
        val p = Path()
        when (d) {
            Dir.LEFT -> { p.moveTo(cx + dx, cy); p.lineTo(cx - dx, cy) }
            Dir.RIGHT -> { p.moveTo(cx - dx, cy); p.lineTo(cx + dx, cy) }
            Dir.UP -> { p.moveTo(cx, cy + dy); p.lineTo(cx, cy - dy) }
            Dir.DOWN -> { p.moveTo(cx, cy - dy); p.lineTo(cx, cy + dy) }
        }
        overlay.trail(p, if (fast) 90 else 180)
        return play(listOf(p to if (fast) 90L else 180L))
    }

    /** Pulls the page up by this many pixels, and ends sideways, so the page does not glide on. */
    fun pull(by: Int, sc: Screen): Boolean {
        Guard.check()
        val cx = sc.w / 2f; val y = sc.h * .74f
        return play(listOf(Path().apply { moveTo(cx, y); lineTo(cx, y - by); lineTo(cx + 170, y - by) } to 330L))
    }

    /** "Scroll down" moves the page up, like a thumb would. */
    fun scroll(d: Dir, sc: Screen, inside: El?): Boolean {
        Guard.check()
        val l = inside?.l ?: 0; val r = inside?.r ?: sc.w
        val t = maxOf(inside?.t ?: 0, (sc.h * .18).toInt()); val b = minOf(inside?.b ?: sc.h, (sc.h * .82).toInt())
        val cx = (l + r) / 2f; val cy = (t + b) / 2f; val dy = (b - t) * .4f; val dx = (r - l) * .35f
        val p = Path()
        when (d) {
            Dir.DOWN -> { p.moveTo(cx, cy + dy); p.lineTo(cx, cy - dy) }
            Dir.UP -> { p.moveTo(cx, cy - dy); p.lineTo(cx, cy + dy) }
            Dir.RIGHT -> { p.moveTo(cx + dx, cy); p.lineTo(cx - dx, cy) }
            Dir.LEFT -> { p.moveTo(cx - dx, cy); p.lineTo(cx + dx, cy) }
        }
        overlay.trail(p, 260)
        return play(listOf(p to 260L))
    }

    fun draw(pts: List<Pair<Int, Int>>): Boolean {
        Guard.check()
        val p = Path(); var len = 0.0
        pts.forEachIndexed { i, (x, y) ->
            if (i == 0) p.moveTo(x.toFloat(), y.toFloat())
            else { p.lineTo(x.toFloat(), y.toFloat()); len += hypot((x - pts[i - 1].first).toDouble(), (y - pts[i - 1].second).toDouble()) }
        }
        val ms = (len / 3.2).toLong().coerceIn(120, 6000)
        overlay.trail(p, ms)
        return play(listOf(p to ms))
    }

    fun type(n: AccessibilityNodeInfo, text: String): Boolean {
        Guard.check()
        n.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        watch.action()
        return n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        })
    }

    fun enter(n: AccessibilityNodeInfo): Boolean {
        Guard.check(); watch.action()
        return if (android.os.Build.VERSION.SDK_INT >= 30) {
            n.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
        } else {
            false
        }
    }

    fun global(what: String): Boolean {
        Guard.check()
        watch.action()
        return s.performGlobalAction(when (what) {
            "BACK" -> AccessibilityService.GLOBAL_ACTION_BACK
            "HOME" -> AccessibilityService.GLOBAL_ACTION_HOME
            "RECENTS" -> AccessibilityService.GLOBAL_ACTION_RECENTS
            else -> AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
        })
    }

    private fun play(strokes: List<Pair<Path, Long>>, gap: Long = 30L): Boolean {
        Guard.check()
        val g = GestureDescription.Builder()
        var at = 0L
        for ((p, ms) in strokes) { g.addStroke(GestureDescription.StrokeDescription(p, at, ms)); at += ms + gap }
        return dispatch(g.build(), at)
    }

    private fun dispatch(gesture: GestureDescription, totalMs: Long): Boolean {
        Guard.check()
        val done = CountDownLatch(1); var ok = false
        busyUntil = SystemClock.uptimeMillis() + totalMs + 400
        watch.action()
        val sent = s.dispatchGesture(gesture, object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(d: GestureDescription?) { ok = true; done.countDown() }
            override fun onCancelled(d: GestureDescription?) { done.countDown() }
        }, null)
        if (sent) done.await(totalMs + 1500, TimeUnit.MILLISECONDS)
        busyUntil = SystemClock.uptimeMillis() + 250
        return sent && ok
    }
}
