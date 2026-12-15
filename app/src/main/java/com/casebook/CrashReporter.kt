package com.casebook

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Saves the last uncaught exception to a file so the next launch can show it on screen instead
 * of the app just closing. Installed first thing in [CasebookApp.onCreate].
 */
object CrashReporter {
    private const val FILE = "last_crash.txt"

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { save(app, error, "thread ${thread.name}") }
            previous?.uncaughtException(thread, error)
        }
    }

    fun save(context: Context, error: Throwable, where: String) {
        val sw = StringWriter()
        error.printStackTrace(PrintWriter(sw))
        val info = buildString {
            appendLine("Casebook ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Where: $where")
            appendLine()
            append(sw.toString())
        }
        File(context.filesDir, FILE).writeText(info)
    }

    fun read(context: Context): String? = File(context.filesDir, FILE).takeIf { it.exists() }?.readText()

    fun clear(context: Context) { File(context.filesDir, FILE).delete() }

    /** Last resort if stored data itself is the problem: wipes the database and settings. */
    fun resetAppData(context: Context) {
        File(context.filesDir, "datastore").deleteRecursively()
        clear(context)
    }
}
