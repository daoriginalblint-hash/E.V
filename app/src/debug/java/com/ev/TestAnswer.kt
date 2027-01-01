package com.ev

import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/** A pretend chat, so that reading and answering can be tested without touching anybody's real messages. */
class TestAnswer : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Log.i("EV", "TEST CHAT got: ${RemoteInput.getResultsFromIntent(i)?.getCharSequence("text")}")
        c.getSystemService(NotificationManager::class.java).cancel(77)
    }
    companion object {
        fun show(c: Context, from: String, text: String) {
            val nm = c.getSystemService(NotificationManager::class.java)
            val flags = if (android.os.Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_UPDATE_CURRENT
            val p = PendingIntent.getBroadcast(c, 7, Intent(c, TestAnswer::class.java), flags)
            val reply = Notification.Action.Builder(null, "Reply", p).addRemoteInput(RemoteInput.Builder("text").setLabel("Reply").build()).build()
            val builder = if (android.os.Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(NotificationChannel("test", "Test chat", NotificationManager.IMPORTANCE_DEFAULT))
                Notification.Builder(c, "test")
            } else {
                @Suppress("DEPRECATION") Notification.Builder(c)
            }
            val style = if (android.os.Build.VERSION.SDK_INT >= 28) {
                val who = Person.Builder().setName(from).build()
                Notification.MessagingStyle(Person.Builder().setName("Me").build()).addMessage(text, System.currentTimeMillis(), who)
            } else {
                @Suppress("DEPRECATION") Notification.MessagingStyle("Me").addMessage(text, System.currentTimeMillis(), from)
            }
            nm.notify(77, builder.setSmallIcon(R.drawable.ic_app).setCategory(Notification.CATEGORY_MESSAGE)
                .setStyle(style).addAction(reply).build())
        }
    }
}
