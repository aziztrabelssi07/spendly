package com.spendly.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "session")

data class Session(
    val token: String,
    val name: String,
    val onboardingCompleted: Boolean,
    val email: String = "",
    val languageCode: String = "",
    val languageSetupCompleted: Boolean = false,
    val currencyCode: String = ""
)

class SessionStore(private val context: Context) {

    private val tokenKey = stringPreferencesKey("token")
    private val nameKey = stringPreferencesKey("name")
    private val onboardingKey = booleanPreferencesKey("onboarding_completed")
    private val accountKey = stringPreferencesKey("account_key")

    // Preferences are stored per account so switching users never leaks a language.
    private fun languageKey(account: String) = stringPreferencesKey("language_code_$account")
    private fun languageSetupKey(account: String) =
        booleanPreferencesKey("language_setup_$account")
    private fun currencyKey(account: String) = stringPreferencesKey("currency_code_$account")

    val session: Flow<Session?> = context.dataStore.data.map { prefs ->
        val token = prefs[tokenKey]
        if (token == null) {
            null
        } else {
            val account = prefs[accountKey] ?: ""
            Session(
                token = token,
                name = prefs[nameKey] ?: "",
                onboardingCompleted = prefs[onboardingKey] ?: false,
                email = account,
                languageCode = if (account.isBlank()) "" else prefs[languageKey(account)] ?: "",
                languageSetupCompleted = if (account.isBlank()) false else
                    prefs[languageSetupKey(account)] ?: false,
                currencyCode = if (account.isBlank()) "" else prefs[currencyKey(account)] ?: ""
            )
        }
    }

    suspend fun currentToken(): String? = session.first()?.token

    /**
     * Starts a session for [email]. The language and currency stored for that exact
     * account are restored; another user's choices are never reused.
     */
    suspend fun save(
        token: String,
        name: String,
        onboardingCompleted: Boolean,
        email: String,
        languageCode: String = "",
        currencyCode: String = ""
    ) {
        val account = email.ifBlank { name }
        context.dataStore.edit { prefs ->
            prefs[accountKey] = account
            prefs[tokenKey] = token
            prefs[nameKey] = name
            prefs[onboardingKey] = onboardingCompleted

            if (languageCode.isNotBlank()) prefs[languageKey(account)] = languageCode
            if (currencyCode.isNotBlank()) prefs[currencyKey(account)] = currencyCode

            // A user whose server onboarding is already done has already picked a language.
            if (!prefs.contains(languageSetupKey(account))) {
                prefs[languageSetupKey(account)] = onboardingCompleted
            }
        }
    }

    suspend fun saveLanguage(code: String) {
        val account = session.first()?.email ?: return
        if (account.isBlank()) return
        context.dataStore.edit { it[languageKey(account)] = code }
    }

    suspend fun markLanguageSelected() {
        val account = session.first()?.email ?: return
        if (account.isBlank()) return
        context.dataStore.edit { it[languageSetupKey(account)] = true }
    }

    suspend fun saveCurrency(code: String) {
        val account = session.first()?.email ?: return
        if (account.isBlank()) return
        context.dataStore.edit { it[currencyKey(account)] = code }
    }

    suspend fun markOnboardingCompleted() {
        val account = session.first()?.email
        context.dataStore.edit { prefs ->
            prefs[onboardingKey] = true
            if (!account.isNullOrBlank()) prefs[languageSetupKey(account)] = true
        }
    }

    /** Forgets only the signed-in account; every user keeps their own saved preferences. */
    suspend fun clear() {
        context.dataStore.edit { prefs ->
            prefs.remove(tokenKey)
            prefs.remove(nameKey)
            prefs.remove(onboardingKey)
            prefs.remove(accountKey)
        }
    }
}
