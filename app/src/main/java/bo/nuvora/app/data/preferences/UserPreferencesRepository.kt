package bo.nuvora.app.data.preferences

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import bo.nuvora.app.core.designsystem.ThemeMode
import bo.nuvora.app.core.security.PinKeystoreHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.nuvoraDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nuvora_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

data class UserPreferencesState(
    val themeMode: ThemeMode = ThemeMode.AUTOMATICO,
    val hasCompletedWelcome: Boolean = false,
    val selectedYear: Int = 2026,
    val selectedMonth: Int = 1,
    val pinEnabled: Boolean = false,
    val pinSaltBase64: String = "",
    val pinSealedHash: String = "",
    val biometricEnabled: Boolean = false,
    val inactivityTimeoutSeconds: Int = 120
)

class UserPreferencesRepository(
    private val context: Context,
    private val customDataStore: DataStore<Preferences>? = null
) {

    private val dataStore: DataStore<Preferences>
        get() = customDataStore ?: context.nuvoraDataStore

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val WELCOME_DONE = booleanPreferencesKey("welcome_done")
        val SELECTED_YEAR = intPreferencesKey("selected_year")
        val SELECTED_MONTH = intPreferencesKey("selected_month")
        val PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val INACTIVITY_TIMEOUT = intPreferencesKey("inactivity_timeout_seconds")
    }

    val preferencesFlow: Flow<UserPreferencesState> = dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE] ?: ThemeMode.AUTOMATICO.name
        val themeMode = ThemeMode.entries.firstOrNull { it.name == themeStr } ?: ThemeMode.AUTOMATICO
        UserPreferencesState(
            themeMode = themeMode,
            hasCompletedWelcome = prefs[Keys.WELCOME_DONE] ?: false,
            selectedYear = prefs[Keys.SELECTED_YEAR] ?: 2026,
            selectedMonth = (prefs[Keys.SELECTED_MONTH] ?: 1).coerceIn(1, 12),
            pinEnabled = prefs[Keys.PIN_ENABLED] ?: false,
            pinSaltBase64 = prefs[Keys.PIN_SALT] ?: "",
            pinSealedHash = prefs[Keys.PIN_HASH] ?: "",
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            inactivityTimeoutSeconds = prefs[Keys.INACTIVITY_TIMEOUT] ?: 120
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setWelcomeCompleted() {
        dataStore.edit { it[Keys.WELCOME_DONE] = true }
    }

    suspend fun setSelectedPeriod(year: Int, month: Int) {
        dataStore.edit {
            it[Keys.SELECTED_YEAR] = year
            it[Keys.SELECTED_MONTH] = month.coerceIn(1, 12)
        }
    }

    suspend fun configurePin(pin: String) {
        val salt = PinKeystoreHelper.generateSalt()
        val hash = PinKeystoreHelper.hashPin(pin, salt)
        val sealed = PinKeystoreHelper.sealHashWithKeystore(hash)
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        dataStore.edit {
            it[Keys.PIN_ENABLED] = true
            it[Keys.PIN_SALT] = saltB64
            it[Keys.PIN_HASH] = sealed
        }
    }

    suspend fun disablePin() {
        dataStore.edit {
            it[Keys.PIN_ENABLED] = false
            it[Keys.PIN_SALT] = ""
            it[Keys.PIN_HASH] = ""
            it[Keys.BIOMETRIC_ENABLED] = false
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setInactivityTimeoutSeconds(seconds: Int) {
        dataStore.edit { it[Keys.INACTIVITY_TIMEOUT] = seconds }
    }
}
