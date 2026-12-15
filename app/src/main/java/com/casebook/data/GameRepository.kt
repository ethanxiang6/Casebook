package com.casebook.data

import android.content.Context
import android.util.Log
import com.casebook.BuildConfig
import com.casebook.domain.AppRelease
import com.casebook.domain.AppVersions
import com.casebook.domain.GameData
import com.casebook.domain.RedeemCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * Game data comes from casebook.json in the public data repo, so banners, events and codes can
 * change without an app update. The last good copy is cached; the bundled asset covers first launch.
 */
class GameRepository(context: Context) {
    private val app = context.applicationContext
    private val cache = File(app.filesDir, "casebook.json")
    private val lock = Mutex()
    private val http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()

    private val _data = MutableStateFlow(load())
    val data: StateFlow<GameData> = _data.asStateFlow()

    private val _status = MutableStateFlow<String?>(null)
    /** Null when the last refresh worked; otherwise why it didn't. */
    val status: StateFlow<String?> = _status.asStateFlow()

    private val _lastRefresh = MutableStateFlow<Long?>(null)
    val lastRefresh: StateFlow<Long?> = _lastRefresh.asStateFlow()

    private val _update = MutableStateFlow<UpdateStatus>(UpdateStatus.Idle)
    val update: StateFlow<UpdateStatus> = _update.asStateFlow()

    private fun parse(text: String): GameData? =
        runCatching { CaseJson.decodeFromString(GameData.serializer(), text) }.getOrNull()?.takeIf { it.banners.isNotEmpty() }

    private fun bundled(): GameData? =
        runCatching { app.assets.open("casebook.json").bufferedReader().use { parse(it.readText()) } }.getOrNull()

    /** The newer of the cached and bundled copies (an app update may ship newer data than the cache). */
    private fun load(): GameData {
        val cached = runCatching { if (cache.exists()) parse(cache.readText()) else null }.getOrNull()
        val asset = bundled()
        return listOfNotNull(cached, asset).maxByOrNull { it.updated.orEmpty() } ?: GameData()
    }

    /** Fetches the latest data. Returns active codes that weren't listed before. */
    suspend fun refresh(): List<RedeemCode> = lock.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                http.newCall(Request.Builder().url(BuildConfig.DATA_URL).header("Cache-Control", "no-cache").build()).execute().use { r ->
                    if (!r.isSuccessful) error("server answered ${r.code}")
                    val body = r.body?.string().orEmpty()
                    (parse(body) ?: error("the file couldn't be read")) to body
                }
            }.fold(
                onSuccess = { (fresh, body) ->
                    val added = _data.value.newCodesIn(fresh, Instant.now())
                    runCatching { cache.writeText(body) }
                    _data.value = fresh
                    _status.value = null
                    _lastRefresh.value = System.currentTimeMillis()
                    added
                },
                onFailure = { e ->
                    Log.w(TAG, "Refresh failed", e)
                    _status.value = "Couldn't refresh (${e.message ?: "offline"}). Showing saved data."
                    emptyList()
                },
            )
        }
    }

    sealed interface UpdateStatus {
        data object Idle : UpdateStatus
        data object Checking : UpdateStatus
        data class UpToDate(val latest: String?) : UpdateStatus
        data class Available(val release: AppRelease) : UpdateStatus
        data class Failed(val reason: String) : UpdateStatus
    }

    /** Reads app-version.json beside casebook.json. Returns the release when it's newer. */
    suspend fun checkForUpdate(): AppRelease? = withContext(Dispatchers.IO) {
        _update.value = UpdateStatus.Checking
        val url = BuildConfig.DATA_URL.substringBeforeLast('/') + "/app-version.json"
        runCatching {
            http.newCall(Request.Builder().url(url).header("Cache-Control", "no-cache").build()).execute().use { r ->
                if (r.code == 404) return@use null
                if (!r.isSuccessful) error("server answered ${r.code}")
                CaseJson.decodeFromString(AppRelease.serializer(), r.body?.string().orEmpty())
            }
        }.fold(
            onSuccess = { latest ->
                if (latest != null && AppVersions.isNewer(latest.versionName, BuildConfig.VERSION_NAME)) {
                    _update.value = UpdateStatus.Available(latest); latest
                } else { _update.value = UpdateStatus.UpToDate(latest?.versionName); null }
            },
            onFailure = { e -> _update.value = UpdateStatus.Failed(e.message ?: "offline"); null },
        )
    }

    companion object { private const val TAG = "GameRepository" }
}
