package io.github.ak800i.bblog.core.legacy

import java.security.SecureRandom
import javax.crypto.BadPaddingException
import javax.crypto.Cipher
import javax.crypto.IllegalBlockSizeException
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class WrongPasswordException : Exception("The backup password is wrong")

/**
 * The original app's backup file (`bbworkoutlog.db`) is its SQLite database encrypted as:
 * `[keyBits/8][16-byte salt][8-byte auth][16-byte IV][AES/CBC/PKCS5Padding ciphertext]`, where
 * PBKDF2WithHmacSHA1(password, salt, 32768 iterations, keyBits + 64) yields auth (first 8 bytes) + AES key.
 */
object LegacyBackupCrypto {
    const val BACKUP_FILE_NAME = "bbworkoutlog.db"
    private const val SALT = 16
    private const val AUTH = 8
    private const val IV = 16
    private const val ITERATIONS = 32768
    private val SQLITE_MAGIC = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    /** Fixed password the original app uses for every backup (interoperability constant). */
    val ORIGINAL_PASSWORD: CharArray get() = LegacyBackupPassword.VALUE.toCharArray()

    fun isSqlite(bytes: ByteArray): Boolean =
        bytes.size >= SQLITE_MAGIC.size && SQLITE_MAGIC.indices.all { bytes[it] == SQLITE_MAGIC[it] }

    fun looksEncrypted(bytes: ByteArray): Boolean =
        bytes.size > 1 + SALT + AUTH + IV && bytes[0].toInt() in setOf(16, 24, 32) &&
            (bytes.size - (1 + SALT + AUTH + IV)) % 16 == 0

    /** Returns raw SQLite bytes from either an encrypted backup or a plain database file. */
    fun toSqlite(bytes: ByteArray, password: CharArray = ORIGINAL_PASSWORD): ByteArray {
        if (isSqlite(bytes)) return bytes
        if (!looksEncrypted(bytes)) throw LegacyFormatException("Not a Bodybuilding Workout Log backup")
        val plain = decrypt(bytes, password)
        if (!isSqlite(plain)) throw LegacyFormatException("Backup decrypted but does not contain a database")
        return plain
    }

    fun decrypt(bytes: ByteArray, password: CharArray = ORIGINAL_PASSWORD): ByteArray {
        val keyBits = bytes[0].toInt() * 8
        if (keyBits != 128 && keyBits != 192 && keyBits != 256) throw LegacyFormatException("Unsupported backup format")
        if (bytes.size < 1 + SALT + AUTH + IV) throw LegacyFormatException("Backup file is truncated")
        val salt = bytes.copyOfRange(1, 1 + SALT)
        val auth = bytes.copyOfRange(1 + SALT, 1 + SALT + AUTH)
        val iv = bytes.copyOfRange(1 + SALT + AUTH, 1 + SALT + AUTH + IV)
        val (key, expectedAuth) = keygen(keyBits, password, salt)
        if (!expectedAuth.contentEquals(auth)) throw WrongPasswordException()
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return try {
            cipher.doFinal(bytes, 1 + SALT + AUTH + IV, bytes.size - (1 + SALT + AUTH + IV))
        } catch (e: BadPaddingException) {
            throw LegacyFormatException("Backup file is corrupted", e)
        } catch (e: IllegalBlockSizeException) {
            throw LegacyFormatException("Backup file is corrupted", e)
        }
    }

    /** Produces a file the original app can restore. */
    fun encrypt(plain: ByteArray, password: CharArray = ORIGINAL_PASSWORD, keyBits: Int = 128): ByteArray {
        require(keyBits == 128 || keyBits == 192 || keyBits == 256)
        val salt = ByteArray(SALT).also { SecureRandom().nextBytes(it) }
        val (key, auth) = keygen(keyBits, password, salt)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"))
        val body = cipher.doFinal(plain)
        return byteArrayOf((keyBits / 8).toByte()) + salt + auth + cipher.iv + body
    }

    private fun keygen(keyBits: Int, password: CharArray, salt: ByteArray): Pair<ByteArray, ByteArray> {
        val spec = PBEKeySpec(password, salt, ITERATIONS, keyBits + AUTH * 8)
        val encoded = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
        return encoded.copyOfRange(AUTH, encoded.size) to encoded.copyOfRange(0, AUTH)
    }
}
