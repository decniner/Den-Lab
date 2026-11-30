package com.example.droidmacro.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

private val Context.dataStore by preferencesDataStore("macros")

@Serializable data class TapAction(val x: Int, val y: Int, val delayBeforeSeconds: Double = 0.0, val tapDurationMs: Long = 50L, val id: String = UUID.randomUUID().toString())
@Serializable data class Macro(val id: String, val name: String, val startDelaySeconds: Double = 0.0, val repeatCount: Int = 1, val infinite: Boolean = false, val steps: List<TapAction> = emptyList())

class MacroStore(private val context: Context) {
    private val key = stringPreferencesKey("saved_macros")
    private val json = Json { ignoreUnknownKeys = true }
    val macros: Flow<List<Macro>> = context.dataStore.data.map { prefs ->
        runCatching { json.decodeFromString<List<Macro>>(prefs[key] ?: "[]") }.getOrDefault(emptyList())
    }
    suspend fun save(macro: Macro) { context.dataStore.edit { prefs ->
        val all = runCatching { json.decodeFromString<List<Macro>>(prefs[key] ?: "[]") }.getOrDefault(emptyList())
        prefs[key] = json.encodeToString(all.filterNot { it.id == macro.id } + macro)
    } }
    suspend fun delete(id: String) { context.dataStore.edit { prefs ->
        val all = runCatching { json.decodeFromString<List<Macro>>(prefs[key] ?: "[]") }.getOrDefault(emptyList())
        prefs[key] = json.encodeToString(all.filterNot { it.id == id })
    } }
}
