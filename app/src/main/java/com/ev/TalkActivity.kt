package com.ev

import android.annotation.SuppressLint
import android.app.Activity
import android.app.KeyguardManager
import android.os.Bundle
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * Starts E.V from a dark or locked phone: the side button can open this, and so can the quick settings button.
 * A lock that needs a PIN or a finger still asks for it. Only the plain swipe is skipped.
 */
class TalkActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (android.os.Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true); setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        val talk = !intent.getBooleanExtra("unlock", false)
        val k = getSystemService(KeyguardManager::class.java)
        if (!k.isKeyguardLocked) { if (talk) AgentService.me?.togglePill(); finish(); return }
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            k.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() { if (talk) AgentService.me?.startTalking(); finish() }
                override fun onDismissCancelled() = finish()
                override fun onDismissError() = finish()
            })
        } else {
            // API 24-25 has no requestDismissKeyguard; the window flags skip only an unsecured swipe lock.
            @Suppress("DEPRECATION")
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (talk) AgentService.me?.startTalking()
            finish()
        }
    }
}

/** The button in the quick settings, also on the lock screen. */
class TalkTile : TileService() {
    override fun onStartListening() { qsTile?.run { state = if (AgentService.me?.listener?.on == true) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE; updateTile() } }
    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        val i = android.content.Intent(this, TalkActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        if (android.os.Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(android.app.PendingIntent.getActivity(this, 0, i, android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT))
        else @Suppress("DEPRECATION") startActivityAndCollapse(i)
    }
}
