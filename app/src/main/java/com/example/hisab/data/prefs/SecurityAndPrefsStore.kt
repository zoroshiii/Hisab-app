package com.example.hisab.data.prefs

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
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.hisabPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "hisab_security_prefs")

class SecurityAndPrefsStore(private val context: Context) {

    private object Keys {
        val ACTIVE_USER_ID = stringPreferencesKey("active_user_id")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val BILL_REMINDERS_ENABLED = booleanPreferencesKey("bill_reminders_enabled")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
    }

    val activeUserIdFlow: Flow<String?> = context.hisabPrefsDataStore.data.map { it[Keys.ACTIVE_USER_ID] }
    val pinEnabledFlow: Flow<Boolean> = context.hisabPrefsDataStore.data.map { it[Keys.PIN_ENABLED] ?: false }
    val biometricEnabledFlow: Flow<Boolean> = context.hisabPrefsDataStore.data.map { it[Keys.BIOMETRIC_ENABLED] ?: false }
    val billRemindersEnabledFlow: Flow<Boolean> = context.hisabPrefsDataStore.data.map { it[Keys.BILL_REMINDERS_ENABLED] ?: true }
    val darkThemeFlow: Flow<Boolean> = context.hisabPrefsDataStore.data.map { it[Keys.DARK_THEME] ?: true }

    suspend fun getActiveUserIdSync(): String? = activeUserIdFlow.first()

    suspend fun setActiveUserId(userId: String?) {
        context.hisabPrefsDataStore.edit { prefs ->
            if (userId == null) prefs.remove(Keys.ACTIVE_USER_ID)
            else prefs[Keys.ACTIVE_USER_ID] = userId
        }
    }

    suspend fun setPin(pin: String) {
        val salt = generateSaltHex()
        val hash = hashSecret(pin, salt)
        context.hisabPrefsDataStore.edit { prefs ->
            prefs[Keys.PIN_SALT] = salt
            prefs[Keys.PIN_HASH] = hash
            prefs[Keys.PIN_ENABLED] = true
        }
    }

    suspend fun disablePin() {
        context.hisabPrefsDataStore.edit { prefs ->
            prefs.remove(Keys.PIN_HASH)
            prefs.remove(Keys.PIN_SALT)
            prefs[Keys.PIN_ENABLED] = false
            prefs[Keys.BIOMETRIC_ENABLED] = false
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val prefs = context.hisabPrefsDataStore.data.first()
        val storedHash = prefs[Keys.PIN_HASH] ?: return false
        val storedSalt = prefs[Keys.PIN_SALT] ?: return false
        return MessageDigest.isEqual(
            storedHash.toByteArray(),
            hashSecret(pin, storedSalt).toByteArray()
        )
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.hisabPrefsDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setBillRemindersEnabled(enabled: Boolean) {
        context.hisabPrefsDataStore.edit { it[Keys.BILL_REMINDERS_ENABLED] = enabled }
    }

    suspend fun setDarkTheme(dark: Boolean) {
        context.hisabPrefsDataStore.edit { it[Keys.DARK_THEME] = dark }
    }

    companion object {
        fun generateSaltHex(): String {
            val bytes = ByteArray(16)
            SecureRandom().nextBytes(bytes)
            return bytes.joinToString("") { "%02x".format(it) }
        }

        fun hashSecret(secret: String, saltHex: String): String {
            val spec = PBEKeySpec(secret.toCharArray(), saltHex.toByteArray(), 12_000, 256)
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val bytes = factory.generateSecret(spec).encoded
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
