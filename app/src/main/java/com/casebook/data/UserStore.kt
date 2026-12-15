package com.casebook.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.casebook.domain.UserState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.userStore: DataStore<Preferences> by preferencesDataStore(name = "casebook")

/** Everything personal, as one JSON value: pulls, pity, meters, checklist, settings. */
class UserStore(private val context: Context) {
    private val key = stringPreferencesKey("state")

    /** Called after every change (alarms and the widget follow it). */
    var onChanged: ((UserState) -> Unit)? = null

    val state: Flow<UserState> = context.userStore.data.map { decode(it[key]) }.distinctUntilChanged()

    suspend fun current(): UserState = state.first()

    suspend fun update(f: (UserState) -> UserState): UserState {
        var out = UserState()
        context.userStore.edit { p ->
            out = f(decode(p[key]))
            p[key] = encode(out)
        }
        runCatching { onChanged?.invoke(out) }
        return out
    }

    fun encode(s: UserState): String = CaseJson.encodeToString(UserState.serializer(), s)

    fun decode(raw: String?): UserState =
        raw?.let { runCatching { CaseJson.decodeFromString(UserState.serializer(), it) }.getOrNull() } ?: UserState()

    /** For restore: throws with a readable message if the file isn't a Casebook backup. */
    fun decodeBackup(raw: String): UserState {
        val obj = runCatching { CaseJson.parseToJsonElement(raw) }.getOrNull()
        require(obj is kotlinx.serialization.json.JsonObject && ("sessions" in obj || "meters" in obj || "tasks" in obj)) {
            "That file isn't a Casebook backup."
        }
        return CaseJson.decodeFromString(UserState.serializer(), raw)
    }
}
