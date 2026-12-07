package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.UserSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.academyDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "our_new_era_academy_prefs"
)

class SessionManager(private val context: Context) {

    companion object {
        const val DEFAULT_BASE_URL = "https://oneacademy.moodiy.school/"

        private val KEY_BASE_URL = stringPreferencesKey("base_url")
        private val KEY_TOKEN = stringPreferencesKey("moodle_token_enc")
        private val KEY_PRIVATE_TOKEN = stringPreferencesKey("moodle_private_token_enc")
        private val KEY_USER_ID = intPreferencesKey("user_id")
        private val KEY_USERNAME = stringPreferencesKey("username")
        private val KEY_PASSWORD = stringPreferencesKey("moodle_password_enc")
        private val KEY_FULL_NAME = stringPreferencesKey("full_name")
        private val KEY_SITE_NAME = stringPreferencesKey("site_name")
        private val KEY_USER_PICTURE = stringPreferencesKey("user_picture_url")
        private val KEY_DARK_MODE = booleanPreferencesKey("dark_mode")

        fun normalizeBaseUrl(rawUrl: String): String {
            var trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return DEFAULT_BASE_URL
            if (!trimmed.startsWith("http://", ignoreCase = true) &&
                !trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed = "https://$trimmed"
            }
            if (!trimmed.endsWith("/")) {
                trimmed = "$trimmed/"
            }
            return trimmed
        }
    }

    val sessionFlow: Flow<UserSession?> = context.academyDataStore.data.map { prefs ->
        val encryptedToken = prefs[KEY_TOKEN].orEmpty()
        val token = CryptoHelper.decrypt(encryptedToken)
        val userId = prefs[KEY_USER_ID] ?: 0
        if (token.isBlank() || userId <= 0) {
            null
        } else {
            UserSession(
                baseUrl = prefs[KEY_BASE_URL] ?: DEFAULT_BASE_URL,
                token = token,
                privateToken = CryptoHelper.decrypt(prefs[KEY_PRIVATE_TOKEN].orEmpty()),
                userId = userId,
                username = prefs[KEY_USERNAME].orEmpty(),
                password = CryptoHelper.decrypt(prefs[KEY_PASSWORD].orEmpty()),
                fullName = prefs[KEY_FULL_NAME].orEmpty(),
                siteName = prefs[KEY_SITE_NAME].orEmpty(),
                userPictureUrl = prefs[KEY_USER_PICTURE].orEmpty()
            )
        }
    }

    val savedBaseUrlFlow: Flow<String> = context.academyDataStore.data.map { prefs ->
        prefs[KEY_BASE_URL] ?: DEFAULT_BASE_URL
    }

    val darkModeFlow: Flow<Boolean> = context.academyDataStore.data.map { prefs ->
        prefs[KEY_DARK_MODE] ?: false
    }

    suspend fun saveSession(session: UserSession) {
        context.academyDataStore.edit { prefs ->
            prefs[KEY_BASE_URL] = normalizeBaseUrl(session.baseUrl)
            prefs[KEY_TOKEN] = CryptoHelper.encrypt(session.token)
            prefs[KEY_PRIVATE_TOKEN] = CryptoHelper.encrypt(session.privateToken)
            prefs[KEY_USER_ID] = session.userId
            prefs[KEY_USERNAME] = session.username
            if (session.password.isNotEmpty()) {
                prefs[KEY_PASSWORD] = CryptoHelper.encrypt(session.password)
            }
            prefs[KEY_FULL_NAME] = session.fullName
            prefs[KEY_SITE_NAME] = session.siteName
            prefs[KEY_USER_PICTURE] = session.userPictureUrl
        }
    }

    suspend fun updateBaseUrl(baseUrl: String) {
        context.academyDataStore.edit { prefs ->
            prefs[KEY_BASE_URL] = normalizeBaseUrl(baseUrl)
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.academyDataStore.edit { prefs ->
            prefs[KEY_DARK_MODE] = enabled
        }
    }

    suspend fun clearSession() {
        context.academyDataStore.edit { prefs ->
            prefs.remove(KEY_TOKEN)
            prefs.remove(KEY_PRIVATE_TOKEN)
            prefs.remove(KEY_USER_ID)
            prefs.remove(KEY_USERNAME)
            prefs.remove(KEY_PASSWORD)
            prefs.remove(KEY_FULL_NAME)
            prefs.remove(KEY_SITE_NAME)
            prefs.remove(KEY_USER_PICTURE)
        }
    }
}
