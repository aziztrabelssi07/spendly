package com.spendly.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "session")

data class Session(val token: String, val name: String)

class SessionStore(private val context: Context) {

    private val tokenKey = stringPreferencesKey("token")
    private val nameKey = stringPreferencesKey("name")

    val session: Flow<Session?> = context.dataStore.data.map { prefs ->
        val token = prefs[tokenKey]
        if (token == null) null else Session(token, prefs[nameKey] ?: "")
    }

    suspend fun save(token: String, name: String) {
        context.dataStore.edit {
            it[tokenKey] = token
            it[nameKey] = name
        }
    }

    suspend fun clear() {
        context.dataStore.edit { it.clear() }
    }
}