package com.studytimer.timer

import android.app.*
import android.content.*
import android.os.*
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.studytimer.MainActivity
import com.studytimer.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

object TimerEngine {
    const val PAUSE = "pause"; const val RESUME = "resume"; const val CANCEL = "cancel"; const val FINISH = "finish"; const val DISMISS = "dismiss"
    private fun alarmIntent(c: Context) = PendingIntent.getBroadcast(c, 1, Intent(c, AlarmReceiver::class.java).setAction(FINISH), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun schedule(c: Context, end: Long) {
        val am = c.getSystemService(AlarmManager::class.java)
        val pi = alarmIntent(c)
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, end, pi)
        else am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, end, pi)
    }
    fun cancelAlarm(c: Context) { c.getSystemService(AlarmManager::class.java).cancel(alarmIntent(c)) }
    fun startService(c: Context) { c.startForegroundService(Intent(c, TimerService::class.java)) }
    suspend fun start(c: Context, ms: Long, study: Boolean, label: String) {
        if (ms <= 0) return
        val s = Store(c); val end = SystemClock.elapsedRealtime() + ms
        s.edit { p ->
            if (p[Keys.study] == true && (p[Keys.running] == true || (p[Keys.remaining] ?: 0) > 0)) Store.appendHistory(p, ((p[Keys.duration] ?: 0) - Store.remaining(p)).coerceAtLeast(0), false)
            p[Keys.running] = true; p[Keys.end] = end; p[Keys.remaining] = ms; p[Keys.duration] = ms; p[Keys.study] = study; p[Keys.label] = label; p[Keys.boot] = Store.bootId()
        }
        schedule(c, end); startService(c)
    }
    suspend fun pause(c: Context) {
        val s = Store(c); s.edit { p -> if (p[Keys.running] == true) { p[Keys.remaining] = Store.remaining(p); p[Keys.running] = false } }
        cancelAlarm(c); startService(c)
    }
    suspend fun resume(c: Context) {
        val s = Store(c); var end = 0L
        s.edit { p -> if (p[Keys.running] != true && (p[Keys.remaining] ?: 0) > 0) { end = SystemClock.elapsedRealtime() + (p[Keys.remaining] ?: 0); p[Keys.end] = end; p[Keys.boot] = Store.bootId(); p[Keys.running] = true } }
        if (end > 0) { schedule(c, end); startService(c) }
    }
    suspend fun cancel(c: Context) {
        Store(c).edit { p ->
            if (p[Keys.study] == true && (p[Keys.running] == true || (p[Keys.remaining] ?: 0) > 0)) Store.appendHistory(p, ((p[Keys.duration] ?: 0) - Store.remaining(p)).coerceAtLeast(0), false)
            p[Keys.running] = false; p[Keys.remaining] = 0; p[Keys.study] = false
        }
        cancelAlarm(c); c.stopService(Intent(c, TimerService::class.java)); c.getSystemService(NotificationManager::class.java).cancel(1)
    }
    suspend fun finish(c: Context) {
        var finished = false; var study = false
        Store(c).edit { p ->
            if (p[Keys.running] == true && Store.sameBoot(p[Keys.boot] ?: 0) && Store.remaining(p) <= 0) {
                study = p[Keys.study] == true
                if (study) Store.appendHistory(p, p[Keys.duration] ?: 0, true)
                p[Keys.running] = false; p[Keys.remaining] = 0; p[Keys.study] = false; finished = true
            }
        }
        if (finished) { cancelAlarm(c); c.stopService(Intent(c, TimerService::class.java)); completion(c, study) }
    }
    private suspend fun completion(c: Context, study: Boolean) {
        val p = Store(c).get(); val sound = p[Keys.sound] ?: true; val vibrate = p[Keys.vibrate] ?: true
        val id = "complete_${sound}_$vibrate"
        val nm = c.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(id, "Timer completion (${if (sound) "sound" else "silent"}, ${if (vibrate) "vibration" else "no vibration"})", NotificationManager.IMPORTANCE_HIGH)
        channel.enableVibration(vibrate); if (!sound) channel.setSound(null, null)
        nm.createNotificationChannel(channel)
        val dismiss = PendingIntent.getBroadcast(c, 2, Intent(c, AlarmReceiver::class.java).setAction(DISMISS), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        nm.notify(2, NotificationCompat.Builder(c, id).setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(if (study) "Study session complete" else "Timer complete").setContentText("Your time is up.").setAutoCancel(true).addAction(0, "Dismiss", dismiss).setContentIntent(open(c)).build())
    }
    fun open(c: Context) = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun action(c: Context, action: String, code: Int) = PendingIntent.getBroadcast(c, code, Intent(c, AlarmReceiver::class.java).setAction(action), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch { try {
            when (intent.action) {
                TimerEngine.FINISH -> TimerEngine.finish(context)
                TimerEngine.PAUSE -> TimerEngine.pause(context)
                TimerEngine.RESUME -> TimerEngine.resume(context)
                TimerEngine.CANCEL -> TimerEngine.cancel(context)
                TimerEngine.DISMISS -> context.getSystemService(NotificationManager::class.java).cancel(2)
            }
        } finally { pending.finish() } }
    }
}
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch { try {
            Store(context).edit { p ->
                if (p[Keys.running] == true) { p[Keys.running] = false; p[Keys.remaining] = 0; p[Keys.study] = false }
                p[Keys.swRunning] = false
            }
        } finally { pending.finish() } }
    }
}
class TimerService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    override fun onBind(intent: Intent?) = null
    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("running", "Active timers", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, notification(0, true))
        scope.launch { while (isActive) {
            val p = Store(this@TimerService).data.first(); val remaining = Store.remaining(p); val running = p[Keys.running] == true
            if (running && remaining <= 0) { TimerEngine.finish(this@TimerService); break }
            getSystemService(NotificationManager::class.java).notify(1, notification(remaining, running)); delay(1000)
        } }
    }
    private fun notification(ms: Long, running: Boolean): Notification {
        val seconds = (ms + 999) / 1000
        return NotificationCompat.Builder(this, "running").setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(if (running) "Timer running" else "Timer paused").setContentText("%02d:%02d:%02d remaining".format(seconds / 3600, seconds / 60 % 60, seconds % 60)).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(TimerEngine.open(this))
            .addAction(0, if (running) "Pause" else "Resume", TimerEngine.action(this, if (running) TimerEngine.PAUSE else TimerEngine.RESUME, 3))
            .addAction(0, "Cancel", TimerEngine.action(this, TimerEngine.CANCEL, 4)).build()
    }
    override fun onDestroy() { scope.cancel(); super.onDestroy() }
}
