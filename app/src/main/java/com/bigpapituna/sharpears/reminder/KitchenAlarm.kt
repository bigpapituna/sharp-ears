package com.bigpapituna.sharpears.reminder

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.bigpapituna.sharpears.MainActivity
import com.bigpapituna.sharpears.R
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.engine.cooking.CookTimers
import com.bigpapituna.sharpears.engine.cooking.KitchenTimer

/**
 * cook-audit: a kitchen timer off screen. While a cook runs, each running timer has a system alarm at its end
 * (ELAPSED_REALTIME_WAKEUP, the clock the timers already use); when it goes off with the cook not on screen (the phone locked,
 * another app in front, or the process gone) [KitchenAlarmReceiver] posts "Time's up" with sound. On screen the session's own
 * chime and line do it, so nothing is posted ([inFront]). The session cancels a timer's alarm when the timer is put away and
 * every alarm when the cook ends or is left.
 * The alarm is exact where the app may set one (USE_EXACT_ALARM from Android 13, SCHEDULE_EXACT_ALARM on 12; the manifest), else
 * inexact (setAndAllowWhileIdle: it may come some minutes late in Doze). Like [Reminder], the notification needs POST_NOTIFICATIONS
 * from Android 13: the session asks the first time a timer starts.
 */
object KitchenAlarm {
    private const val CHANNEL = "kitchen_timers"
    /** Request codes and notification ids: this base plus the step (a recipe has 20 steps at most). */
    private const val BASE = 7_000
    const val EXTRA_STEP = "kitchen_step"
    const val EXTRA_LABEL = "kitchen_label"

    /** The cook session is on screen (started): its own chime sounds, so an alarm that fires posts nothing. */
    @Volatile var inFront = false

    private fun pending(context: Context, step: Int, label: String?, flags: Int): PendingIntent? = PendingIntent.getBroadcast(context, BASE + step,
        Intent(context, KitchenAlarmReceiver::class.java).putExtra(EXTRA_STEP, step).putExtra(EXTRA_LABEL, label), PendingIntent.FLAG_IMMUTABLE or flags)

    /**
     * [t]'s alarm at its end (set again, the same one, when it already is: a resumed or extended timer's old time is replaced).
     * cook-step 2: a paused timer has none (CookTimers.alarmAt): its alarm is taken down instead.
     */
    fun schedule(context: Context, t: KitchenTimer) {
        if (t.paused) { cancel(context, t.step); return }
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = pending(context, t.step, CookTimers.label(t), PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        val exact = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()
        runCatching {
            if (exact) alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, t.endsAt, pi)
            else alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, t.endsAt, pi)
        }.onFailure {
            // An exact alarm refused after all (the permission taken back between the check and the call): inexact.
            alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, t.endsAt, pi)
        }
        Log.d(TAG, "kitchen alarm: step ${t.step + 1} set (${if (exact) "exact" else "inexact"})")
    }

    /** [step]'s alarm off, and its notification if it was posted. */
    fun cancel(context: Context, step: Int) {
        pending(context, step, null, PendingIntent.FLAG_NO_CREATE)?.let { pi ->
            context.getSystemService(AlarmManager::class.java)?.cancel(pi); pi.cancel()
            Log.d(TAG, "kitchen alarm: step ${step + 1} cancelled")
        }
        context.getSystemService(NotificationManager::class.java)?.cancel(BASE + step)
    }

    /** Every step's alarm and notification off (the cook ended or was left). */
    fun cancelAll(context: Context, steps: Int) { for (s in 0 until steps) cancel(context, s) }

    /** The posted "Time's up" notifications taken down (the cook is on screen again: its own chips say it). */
    fun clearPosted(context: Context, steps: Int) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        for (s in 0 until steps) nm.cancel(BASE + s)
    }

    /** "Time's up" for [step] ([label]: "Onion", "Step 5"), with the channel's sound, opening the app where it was. */
    fun post(context: Context, step: Int, label: String?) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Kitchen timers", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "A cooking timer that ends while the app is not on screen."
        })
        val text = CookTimers.alarmText(step, label)
        if (!Reminder.canNotify(context)) { Log.d(TAG, "kitchen alarm: no notification permission; would say \"$text\""); return }
        val open = PendingIntent.getActivity(context, BASE, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_logo_mono)
            .setContentTitle(CookTimers.UP)
            .setContentText(text)
            .setCategory(Notification.CATEGORY_ALARM)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(BASE + step, n)
        Log.d(TAG, "kitchen alarm: posted \"$text\"")
    }
}

/** A kitchen timer's alarm went off: "Time's up" posted unless the cook is on screen (its own chime then). Not exported. */
class KitchenAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val step = intent.getIntExtra(KitchenAlarm.EXTRA_STEP, -1).takeIf { it >= 0 } ?: return
        if (KitchenAlarm.inFront) { Log.d(TAG, "kitchen alarm: step ${step + 1} up, the cook is on screen (its own chime)"); return }
        KitchenAlarm.post(context, step, intent.getStringExtra(KitchenAlarm.EXTRA_LABEL))
    }
}
