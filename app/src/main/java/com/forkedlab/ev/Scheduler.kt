package com.forkedlab.ev

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.forkedlab.ev.core.Job
import com.forkedlab.ev.core.Schedule
import java.io.File

/** Persists timed jobs and arms Doze-exempt RTC alarms; the alarm receiver calls back into AgentService. */
class Scheduler(private val ctx: Context) {
    private val file = File(ctx.filesDir, "schedule.txt")
    private val alarm = ctx.getSystemService(AlarmManager::class.java)
    @Volatile var all: List<Job> = runCatching { file.readLines().mapNotNull(Job::of) }.getOrDefault(emptyList()); private set

    @Synchronized private fun save(list: List<Job>) { all = list; file.writeText(list.joinToString("\n") { it.line() }) }

    /** Re-read before every change so the settings screen and the service never overwrite each other. */
    private fun sync() { all = runCatching { file.readLines().mapNotNull(Job::of) }.getOrDefault(emptyList()) }

    @Synchronized fun add(job: Job) { sync(); save(all + job); arm(job) }

    @Synchronized fun cancelAll(): Int {
        sync()
        val n = all.size; all.forEach(::disarm); save(emptyList()); return n
    }

    @Synchronized fun cancel(id: Long): Boolean {
        sync()
        val job = all.firstOrNull { it.id == id } ?: return false
        disarm(job); save(all - job); return true
    }

    @Synchronized fun cancel(prefix: String): List<Job> {
        sync()
        val q = Schedule.keys(prefix)
        val drop = all.filter { j -> q.isNotEmpty() && (Schedule.keys(j.words) intersect q).size >= (q.size + 1) / 2 }
        drop.forEach(::disarm); save(all - drop); return drop
    }

    /** Re-arms after boot or service start; drops expired one-time jobs. */
    @Synchronized fun rearm(now: Long = System.currentTimeMillis()) {
        sync()
        val kept = ArrayList<Job>()
        for (j in all) {
            val next = j.next(now)
            if (!j.recurring && next <= now) { disarm(j); continue }
            kept += j; arm(j, next)
        }
        save(kept)
    }

    @Synchronized fun trigger(id: Long) {
        sync()
        val job = all.firstOrNull { it.id == id } ?: return
        if (job.recurring) arm(job) else { disarm(job); save(all - job) }
        AgentService.me?.scheduled(job)
    }

    @Synchronized fun learn(id: Long, steps: String, answer: String) {
        sync()
        save(all.map { if (it.id == id) it.copy(steps = steps, keys = Schedule.keys(answer).joinToString(" "), lastOutput = answer) else it })
    }

    @Synchronized fun record(id: Long, output: String) {
        sync()
        save(all.map { if (it.id == id) it.copy(lastOutput = output) else it })
    }

    private fun arm(j: Job, at: Long = j.next()) {
        // setAndAllowWhileIdle works in Doze without needing SCHEDULE_EXACT_ALARM on Android 12+.
        runCatching {
            val pi = PendingIntent.getBroadcast(ctx, j.id.toInt(), Intent(ctx, ScheduleReceiver::class.java)
                .setAction(ACTION_RUN).putExtra("id", j.id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun disarm(j: Job) {
        runCatching {
            val pi = PendingIntent.getBroadcast(ctx, j.id.toInt(), Intent(ctx, ScheduleReceiver::class.java)
                .setAction(ACTION_RUN).putExtra("id", j.id), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            if (pi != null) { alarm.cancel(pi); pi.cancel() }
        }
    }

    companion object { const val ACTION_RUN = "com.forkedlab.ev.SCHEDULE" }
}

class ScheduleReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val s = Scheduler(c)
        when (i.action) {
            Intent.ACTION_BOOT_COMPLETED -> s.rearm()
            Scheduler.ACTION_RUN -> s.trigger(i.getLongExtra("id", -1))
        }
    }
}
