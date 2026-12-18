package de.notizen.core.data

import de.notizen.core.model.AppError
import de.notizen.core.model.Outcome
import de.notizen.core.model.ThemeMode
import de.notizen.db.NotizenDatabase

/**
 * Small, non-secret settings store in the same app-private SQLite database.
 * Themes are public metadata; note content and key material are not stored
 * here.
 */
class SettingsRepository(
    private val database: NotizenDatabase,
) {
    fun getTheme(): ThemeMode {
        val stored = try {
            database.settingsQueries.selectSetting(THEME_KEY).executeAsOneOrNull()
        } catch (_: Exception) {
            null
        }
        return ThemeMode.entries.firstOrNull { it.name == stored } ?: ThemeMode.SYSTEM
    }

    fun setTheme(mode: ThemeMode): Outcome<Unit> =
        try {
            database.settingsQueries.putSetting(THEME_KEY, mode.name)
            Outcome.Ok(Unit)
        } catch (e: Exception) {
            Outcome.Err(AppError.Io("Theme konnte nicht gespeichert werden: ${e.message}"))
        }

    fun getAppLockEnabled(): Boolean {
        val stored = try {
            database.settingsQueries.selectSetting(APP_LOCK_KEY).executeAsOneOrNull()
        } catch (_: Exception) {
            null
        }
        return stored?.toBooleanStrictOrNull() ?: true
    }

    fun setAppLockEnabled(enabled: Boolean): Outcome<Unit> =
        try {
            database.settingsQueries.putSetting(APP_LOCK_KEY, enabled.toString())
            Outcome.Ok(Unit)
        } catch (e: Exception) {
            Outcome.Err(AppError.Io("App-Lock konnte nicht gespeichert werden: ${e.message}"))
        }

    private companion object {
        const val THEME_KEY = "theme"
        const val APP_LOCK_KEY = "appLockEnabled"
    }
}
