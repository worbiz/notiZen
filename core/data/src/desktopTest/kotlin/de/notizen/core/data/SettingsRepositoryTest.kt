package de.notizen.core.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import de.notizen.core.model.Outcome
import de.notizen.core.model.ThemeMode
import de.notizen.db.NotizenDatabase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

class SettingsRepositoryTest {
    @Test
    fun missingSettingDefaultsToSystemTheme() {
        withDatabase { database ->
            assertEquals(ThemeMode.SYSTEM, SettingsRepository(database).getTheme())
        }
    }

    @Test
    fun themePersistsAcrossRepositoryInstances() {
        withDatabase { database ->
            ok(SettingsRepository(database).setTheme(ThemeMode.DARK))

            assertEquals(ThemeMode.DARK, SettingsRepository(database).getTheme())
        }
    }

    @Test
    fun settingCanBeOverwritten() {
        withDatabase { database ->
            val repository = SettingsRepository(database)
            ok(repository.setTheme(ThemeMode.DARK))
            ok(repository.setTheme(ThemeMode.LIGHT))

            assertEquals(ThemeMode.LIGHT, repository.getTheme())
        }
    }

    @Test
    fun invalidStoredValueFallsBackToSystemTheme() {
        withDatabase { database ->
            database.settingsQueries.putSetting("theme", "NOT_A_THEME")

            assertEquals(ThemeMode.SYSTEM, SettingsRepository(database).getTheme())
        }
    }

    private fun withDatabase(block: (NotizenDatabase) -> Unit) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            NotizenDatabase.Schema.create(driver)
            block(NotizenDatabase(driver))
        } finally {
            driver.close()
        }
    }

    private fun ok(outcome: Outcome<Unit>) {
        when (outcome) {
            is Outcome.Ok -> Unit
            is Outcome.Err -> fail("Expected Ok but got ${outcome.error}")
        }
    }
}
