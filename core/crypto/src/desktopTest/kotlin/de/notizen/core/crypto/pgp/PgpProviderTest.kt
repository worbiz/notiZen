package de.notizen.core.crypto.pgp

import de.notizen.core.model.Outcome
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.security.Provider
import java.security.Security

class PgpProviderTest {
    private var foreignBc: Provider? = null
    private var hadPlatformBc = false

    @Before
    fun installForeignBcProvider() {
        hadPlatformBc = Security.getProvider(PLATFORM_BC) != null
        if (!hadPlatformBc) {
            foreignBc = object : Provider(PLATFORM_BC, "1.0", "foreign provider without services") {}
            Security.addProvider(foreignBc)
        }
    }

    @After
    fun removeForeignBcProvider() {
        foreignBc?.let { Security.removeProvider(it.name) }
    }

    @Test
    fun bundledProviderIsRegisteredUnderUniqueName() {
        PgpSupport.ensureProvider()

        assertNotEquals(PLATFORM_BC, PgpSupport.PROVIDER)
        val provider = Security.getProvider(PgpSupport.PROVIDER)
        assertNotNull(provider)
        assertEquals(PgpSupport.PROVIDER, provider!!.name)
        assertNotNull(provider.getService("KeyPairGenerator", "EC"))
        assertNotNull(provider.getService("KeyPairGenerator", "RSA"))
        assertNotNull(provider.getService("MessageDigest", "SHA-256"))
    }

    @Test
    fun keyGenerationWorksWhenPlatformBcNameIsAlreadyTaken() {
        // Simulate Android, where a provider named "BC" already exists.
        Security.removeProvider(PgpSupport.PROVIDER)

        val engine = BouncyCastlePgpEngine()
        val passphrase = "testpass".toCharArray()
        try {
            listOf(PgpAlgorithm.RSA_2048, PgpAlgorithm.ECDSA_P256).forEach { algorithm ->
                val result = engine.generateKey(
                    PgpKeySpec(
                        userId = "Provider Test <provider@example.invalid>",
                        algorithm = algorithm,
                        passphrase = passphrase,
                    ),
                )
                assertTrue("$algorithm failed: $result", result is Outcome.Ok<*>)
            }
        } finally {
            passphrase.fill('\u0000')
        }
    }

    private companion object {
        const val PLATFORM_BC = "BC"
    }
}
