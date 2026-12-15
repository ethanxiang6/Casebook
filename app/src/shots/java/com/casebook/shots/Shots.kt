package com.casebook.shots

import android.content.Intent
import android.graphics.Bitmap
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import androidx.core.view.drawToBitmap
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.casebook.CasebookApp
import com.casebook.CrashReporter
import com.casebook.MainActivity
import com.casebook.R
import com.casebook.domain.BannerKind
import com.casebook.domain.Hit
import com.casebook.domain.Meter
import com.casebook.domain.MeterState
import com.casebook.domain.Routes
import com.casebook.domain.Session
import com.casebook.domain.Wallet
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/** Renders the real screens to PNGs (-Pcasebook.shots=true) so the UI can be reviewed without a phone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h2600dp-xhdpi")
class Shots {
    private val app get() = ApplicationProvider.getApplicationContext<CasebookApp>()
    private val out = File(System.getProperty("casebook.shots.dir") ?: "shots").apply { mkdirs() }

    private fun settle(n: Int) = repeat(n) { Thread.sleep(40); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(120)) }

    private fun trimmed(bmp: Bitmap): Bitmap {
        val bg = bmp.getPixel(2, bmp.height - 2)
        var last = bmp.height - 1
        outer@ while (last > 400) {
            for (x in 0 until bmp.width step 3) if (bmp.getPixel(x, last) != bg) break@outer
            last -= 4
        }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, (last + 60).coerceAtMost(bmp.height))
    }

    private fun seed() = runBlocking {
        val now = System.currentTimeMillis()
        val day = 86_400_000L
        val lim = BannerKind.LIMITED_CHARACTER
        app.container.user.update {
            it.copy(
                sessions = listOf(
                    Session(1, BannerKind.DEBUT, now - 3 * day, 10, listOf(Hit(4, 4, "Lorin"))),
                    Session(2, BannerKind.DEBUT, now - 3 * day + 1, 10, listOf(Hit(2, 4, "Firtho"), Hit(9, 5, "Gratia"))),
                    Session(3, lim, now - 2 * day, 10, listOf(Hit(10, 4, "Alf"))),
                    Session(4, lim, now - 2 * day + 1, 10, listOf(Hit(6, 4, "Argos"))),
                    Session(5, lim, now - day, 10, listOf(Hit(3, 4, "Lorin"), Hit(8, 5, "Rex", featured = false))),
                    Session(6, lim, now - day + 1, 10, listOf(Hit(7, 4, "Feys"))),
                    Session(7, lim, now - 3_600_000, 10, listOf(Hit(1, 4, "Alf"), Hit(5, 5, "Cinderella", featured = true))),
                    Session(8, lim, now - 60_000, 10, listOf(Hit(9, 4, "Bentham"))),
                    Session(9, BannerKind.STANDARD_CHARACTER, now - 60_000, 10, listOf(Hit(10, 4))),
                ),
                startPity = mapOf(BannerKind.LIMITED_MOTIVE to 23),
                meters = mapOf(
                    Meter.VITALITY to MeterState(171, now - 25 * 60_000, enabled = true),
                    Meter.FREE_TIME to MeterState(240, now - 10 * 60_000, enabled = true),
                ),
                wallet = Wallet(crystals = 9_600, judgement = 14, simulation = 8),
                redeemed = setOf("SP777"),
            ).let { s -> s.setDone(s.tasks.first(), true, java.time.Instant.now()) }
        }
    }

    private fun shoot(name: String, route: String?, rounds: Int = 50) {
        val intent = Intent(app, MainActivity::class.java).apply { route?.let { putExtra(MainActivity.EXTRA_ROUTE, it) } }
        ActivityScenario.launch<MainActivity>(intent).use { sc ->
            settle(rounds)
            sc.onActivity { a ->
                val bmp = trimmed(a.window.decorView.drawToBitmap())
                File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    @Test
    fun screens() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        CrashReporter.clear(app)
        seed()
        settle(20)
        shoot("01-home", null, rounds = 90)
        shoot("02-banners", Routes.BANNERS)
        shoot("03-banner-cinderella", Routes.banner("cinderella-1-0"))
        shoot("04-pulls", Routes.PULLS)
        shoot("05-odds", Routes.CALC)
        shoot("06-record", "pulls/record/LIMITED_CHARACTER")
        shoot("07-events", Routes.EVENTS)
        shoot("08-dailies", Routes.DAILIES)
        shoot("09-codes", Routes.CODES)
        shoot("10-more", Routes.MORE)
        shoot("11-settings", Routes.SETTINGS)
        CrashReporter.read(app)?.let { File(out, "crash.txt").writeText(it) }

        val host = FrameLayout(app)
        val d = app.resources.displayMetrics.density
        val v = LayoutInflater.from(app).inflate(R.layout.widget_case, host, false)
        host.addView(v, FrameLayout.LayoutParams((300 * d).toInt(), (170 * d).toInt()))
        host.setBackgroundColor(0xFF3A4150.toInt()); host.setPadding((10 * d).toInt(), (10 * d).toInt(), 0, 0)
        host.measure(View.MeasureSpec.makeMeasureSpec((320 * d).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec((190 * d).toInt(), View.MeasureSpec.EXACTLY))
        host.layout(0, 0, host.measuredWidth, host.measuredHeight)
        File(out, "12-widget.png").outputStream().use { host.drawToBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
