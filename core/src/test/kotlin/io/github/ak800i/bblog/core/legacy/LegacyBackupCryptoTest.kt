package io.github.ak800i.bblog.core.legacy

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyBackupCryptoTest {
    private val sqliteBytes = "SQLite format 3\u0000".toByteArray() + ByteArray(5000) { (it % 251).toByte() }

    @Test
    fun decryptsWhatTheOriginalAlgorithmEncrypts() {
        val encrypted = LegacyBackupCrypto.encrypt(sqliteBytes, LegacyBackupCrypto.ORIGINAL_PASSWORD, 128)
        assertEquals(16, encrypted[0].toInt())
        assertArrayEquals(sqliteBytes, LegacyBackupCrypto.decrypt(encrypted))
    }

    @Test
    fun supports256BitKeys() {
        val encrypted = LegacyBackupCrypto.encrypt(sqliteBytes, "secret".toCharArray(), 256)
        assertArrayEquals(sqliteBytes, LegacyBackupCrypto.decrypt(encrypted, "secret".toCharArray()))
    }

    @Test
    fun wrongPasswordIsDetected() {
        val encrypted = LegacyBackupCrypto.encrypt(sqliteBytes, "a".toCharArray(), 128)
        assertThrows(WrongPasswordException::class.java) { LegacyBackupCrypto.decrypt(encrypted, "b".toCharArray()) }
    }

    @Test
    fun plainSqliteIsPassedThrough() {
        assertTrue(LegacyBackupCrypto.isSqlite(sqliteBytes))
        assertArrayEquals(sqliteBytes, LegacyBackupCrypto.toSqlite(sqliteBytes))
    }

    @Test
    fun garbageIsRejected() {
        assertThrows(LegacyFormatException::class.java) { LegacyBackupCrypto.toSqlite(ByteArray(10)) }
        assertThrows(LegacyFormatException::class.java) { LegacyBackupCrypto.toSqlite("hello world, this is not a database at all!!".toByteArray()) }
    }
}
