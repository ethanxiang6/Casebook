package com.casebook.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.casebook.MainActivity
import com.casebook.R
import com.casebook.domain.Alert
import com.casebook.domain.Alerting
import com.casebook.domain.Meter
import com.casebook.domain.Regen
import com.casebook.domain.UserState
import com.casebook.widget.CaseWidgets
import com.casebook.work.ReminderWorker

class Notifier(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    fun ensureChannels() {
        manager.createNotificationChannelsCompat(Alerting.entries.map { a ->
            NotificationChannelCompat.Builder("case_" + a.name.lowercase(), NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(a.title).setDescription(a.body).build()
        })
    }

    fun canPost(): Boolean = manager.areNotificationsEnabled() && (Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    @SuppressLint("MissingPermission")
    fun post(alerts: List<Alert>): List<Alert> {
        if (alerts.isEmpty() || !canPost()) return emptyList()
        alerts.forEach { a ->
            val intent = Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, a.route)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val pi = PendingIntent.getActivity(context, a.key.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val n = NotificationCompat.Builder(context, "case_" + a.kind.name.lowercase())
                .setSmallIcon(R.drawable.ic_stat_case)
                .setColor(0xFFC9A24A.toInt())
                .setContentTitle(a.title)
                .setContentText(a.text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(a.text))
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            manager.notify(a.key.hashCode(), n)
        }
        return alerts
    }
}

/**
 * Wakes the app when a meter reaches its reminder level, so the alert isn't up to 15 minutes late.
 * Inexact on purpose: no exact-alarm permission needed. The 15-minute check is the fallback.
 */
object MeterAlarm {
    fun schedule(context: Context, u: UserState) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        Meter.entries.forEachIndexed { i, m ->
            val pi = PendingIntent.getBroadcast(context, 7_100 + i, Intent(context, MeterReceiver::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            am.cancel(pi)
            val s = u.meter(m)
            val target = s.target(m)
            if (!s.enabled || s.count >= target) return@forEachIndexed
            val at = Regen.reachesAt(m, s, target)
            if (at > System.currentTimeMillis()) runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at + 5_000, pi) }
        }
    }
}

class MeterReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderWorker.runNow(context)
        CaseWidgets.request(context)
    }
}
