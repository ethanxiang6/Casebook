package com.casebook

import android.content.Context
import com.casebook.data.GameRepository
import com.casebook.data.UserStore
import com.casebook.domain.Alert
import com.casebook.domain.AlertPlanner
import com.casebook.domain.Alerting
import com.casebook.domain.Routes
import com.casebook.notify.MeterAlarm
import com.casebook.notify.Notifier
import com.casebook.widget.CaseWidgets
import com.casebook.work.ReminderWorker
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.Instant

class AppContainer(context: Context) {
    private val app = context.applicationContext
    val game = GameRepository(app)
    val user = UserStore(app)
    val notifier = Notifier(app)
    private val alertLock = Mutex()

    init {
        user.onChanged = { s ->
            MeterAlarm.schedule(app, s)
            CaseWidgets.request(app)
        }
    }

    /** Refreshes game data and announces new codes and app updates. */
    suspend fun refreshAll() {
        val newCodes = game.refresh()
        deliver(newCodes.map {
            Alert(Alerting.CODES, "code:" + it.code.uppercase(), "New redeem code: ${it.code}", it.rewards.ifBlank { "Tap to copy it." }, Routes.CODES)
        })
        game.checkForUpdate()?.let { r ->
            deliver(listOf(Alert(Alerting.UPDATE, "app:" + r.versionName, "Casebook ${r.versionName} is out",
                r.notes.ifBlank { "Open the app to download it." }, Routes.HOME)))
        }
        ReminderWorker.runNow(app)
        CaseWidgets.request(app)
    }

    suspend fun checkAlerts() = deliver(AlertPlanner.plan(game.data.value, user.current(), Instant.now()))

    /** Posts alerts not sent before and records them, pruning keys older than 60 days. */
    suspend fun deliver(alerts: List<Alert>) = alertLock.withLock {
        val u = user.current()
        val fresh = alerts.filter { u.alertOn(it.kind) && it.key !in u.sent }
        if (fresh.isEmpty()) return@withLock
        val posted = notifier.post(fresh)
        if (posted.isEmpty()) return@withLock
        val now = System.currentTimeMillis()
        val cutoff = now - Duration.ofDays(60).toMillis()
        user.update { s -> s.copy(sent = s.sent.filterValues { it > cutoff } + posted.associate { it.key to now }) }
        Unit
    }
}
