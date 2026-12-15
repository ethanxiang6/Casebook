package com.casebook

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.casebook.ui.components.LocalContainer
import com.casebook.ui.nav.CasebookRoot
import com.casebook.ui.theme.CasebookTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val pendingRoute = mutableStateOf<String?>(null)
    private var crash by mutableStateOf<String?>(null)
    private var started = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        crash = CrashReporter.read(this)
        if (savedInstanceState == null) pendingRoute.value = intent?.getStringExtra(EXTRA_ROUTE)
        if (crash == null) startOnce()

        setContent {
            val report = crash
            if (report != null) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Column(
                        Modifier.fillMaxSize().background(Color(0xFF070B1A)).safeDrawingPadding().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Casebook closed unexpectedly", color = Color(0xFFEEE7D5), fontSize = 22.sp)
                        Text("Copy the report and send it along so it can be fixed. Continue tries again; Reset clears saved data.",
                            color = Color(0xFFA9B3C5), fontSize = 14.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                                    .setPrimaryClip(ClipData.newPlainText("Casebook crash report", report))
                            }) { Text("Copy report") }
                            OutlinedButton(onClick = { CrashReporter.clear(this@MainActivity); crash = null; startOnce() }) { Text("Continue") }
                            OutlinedButton(onClick = {
                                CrashReporter.resetAppData(this@MainActivity)
                                startActivity(Intent(this@MainActivity, MainActivity::class.java)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                                Runtime.getRuntime().exit(0)
                            }) { Text("Reset") }
                        }
                        Column(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF0C1330)).padding(8.dp)
                            .verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
                            Text(report, color = Color(0xFFC9A24A), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            } else {
                CasebookTheme {
                    CompositionLocalProvider(LocalContainer provides (application as CasebookApp).container) {
                        CasebookRoot(deepLink = pendingRoute.value, onDeepLinkHandled = { pendingRoute.value = null })
                    }
                }
            }
        }
    }

    private fun startOnce() {
        if (started) return
        started = true
        lifecycleScope.launch { runCatching { (application as CasebookApp).container.refreshAll() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_ROUTE)?.let { pendingRoute.value = it }
    }

    companion object { const val EXTRA_ROUTE = "route" }
}
