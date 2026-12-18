package de.notizen.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class OutcomeTest {
    @Test
    fun okWrapsValue() {
        val result: Outcome<String> = Outcome.Ok("notiz")

        val ok = assertIs<Outcome.Ok<String>>(result)
        assertEquals("notiz", ok.value)
    }

    @Test
    fun errKeepsTypedError() {
        val result: Outcome<String> = Outcome.Err(AppError.VaultLocked)

        val err = assertIs<Outcome.Err>(result)
        assertEquals(AppError.VaultLocked, err.error)
    }
}
