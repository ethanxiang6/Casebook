package com.casebook.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.casebook.CasebookApp
import com.casebook.MainActivity
import com.casebook.R
import com.casebook.core.shortDuration
import com.casebook.domain.BannerKind
import com.casebook.domain.GameData
import com.casebook.domain.Meter
import com.casebook.domain.PullLog
import com.casebook.domain.Regen
import com.casebook.domain.Routes
import com.casebook.domain.UserState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

/** What the widget shows; built without Android types so it can be tested. */
data class WidgetContent(val label: String, val headline: String, val sub: String, val pity: String, val vitality: String?) {
    companion object {
        fun build(data: GameData, u: UserState, now: Instant): WidgetContent {
            val b = data.currentLimited(now)
            val next = data.nextLimited(now)
            val (label, headline, sub) = when {
                b != null -> Triple(b.title.uppercase() + " · ENDS IN", b.endAt?.let { shortDuration(Duration.between(now, it.instant)) } ?: "Live",
                    next?.let { "Next: ${it.title}" } ?: b.name)
                next != null -> Triple(next.title.uppercase() + " · STARTS IN", next.startAt?.let { shortDuration(Duration.between(now, it.instant)) } ?: "Soon", next.name)
                else -> Triple("CASEBOOK", "No banner dates", "Open the app to refresh")
            }
            val st = PullLog.stats(BannerKind.LIMITED_CHARACTER, u.sessions, u.startPity[BannerKind.LIMITED_CHARACTER] ?: 0)
            val pity = "Limited pity ${st.pity}/${BannerKind.LIMITED_CHARACTER.guarantee}"
            val v = u.meter(Meter.VITALITY)
            val vit = if (!v.enabled) null else Regen.current(Meter.VITALITY, v, now.toEpochMilli()).let { cur ->
                if (cur >= Meter.VITALITY.cap) "Vitality full · $cur/${Meter.VITALITY.cap}"
                else "Vitality $cur/${Meter.VITALITY.cap} · full in " + shortDuration(Duration.ofMillis(Regen.reachesAt(Meter.VITALITY, v) - now.toEpochMilli()))
            }
            return WidgetContent(label, headline, sub, pity, vit)
        }
    }
}

class CaseWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch { try { CaseWidgets.update(context) } finally { pending.finish() } }
    }
}

object CaseWidgets {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun request(context: Context) { val app = context.applicationContext; scope.launch { update(app) } }

    suspend fun update(context: Context) {
        runCatching {
            val mgr = AppWidgetManager.getInstance(context) ?: return
            val ids = mgr.getAppWidgetIds(ComponentName(context, CaseWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val c = (context.applicationContext as CasebookApp).container
            val w = WidgetContent.build(c.game.data.value, c.user.current(), Instant.now())
            val v = RemoteViews(context.packageName, R.layout.widget_case)
            v.setTextViewText(R.id.w_label, w.label)
            v.setTextViewText(R.id.w_headline, w.headline)
            v.setTextViewText(R.id.w_sub, w.sub)
            v.setTextViewText(R.id.w_pity, w.pity)
            if (w.vitality == null) v.setViewVisibility(R.id.w_vitality, View.GONE)
            else { v.setTextViewText(R.id.w_vitality, w.vitality); v.setViewVisibility(R.id.w_vitality, View.VISIBLE) }
            v.setOnClickPendingIntent(R.id.w_root, open(context, Routes.HOME, 1))
            v.setOnClickPendingIntent(R.id.w_pity, open(context, Routes.PULLS, 2))
            v.setOnClickPendingIntent(R.id.w_vitality, open(context, Routes.DAILIES, 3))
            mgr.updateAppWidget(ids, v)
        }.onFailure { Log.w("CaseWidgets", "Widget update failed", it) }
    }

    private fun open(context: Context, route: String, request: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, route)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(context, 9_100 + request, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}
