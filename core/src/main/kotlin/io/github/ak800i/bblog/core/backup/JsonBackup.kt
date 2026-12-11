package io.github.ak800i.bblog.core.backup

import io.github.ak800i.bblog.core.model.DataBundle
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

class InvalidBackupException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** This app's own full backup format. */
object JsonBackup {
    const val FORMAT = "bodybuilding-log-backup"
    const val VERSION = 1
    const val FILE_EXTENSION = "json"

    @Serializable
    private data class Envelope(
        @SerialName("format") val format: String,
        @SerialName("version") val version: Int,
        @SerialName("exportedAt") val exportedAt: Long,
        @SerialName("data") val data: DataBundle,
    )

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun encode(bundle: DataBundle, exportedAt: Long = System.currentTimeMillis()): String =
        json.encodeToString(Envelope.serializer(), Envelope(FORMAT, VERSION, exportedAt, bundle))

    fun decode(text: String): DataBundle {
        val envelope = try {
            json.decodeFromString(Envelope.serializer(), text)
        } catch (e: SerializationException) {
            throw InvalidBackupException("Not a Bodybuilding Log backup", e)
        } catch (e: IllegalArgumentException) {
            throw InvalidBackupException("Not a Bodybuilding Log backup", e)
        }
        if (envelope.format != FORMAT) throw InvalidBackupException("Not a Bodybuilding Log backup")
        if (envelope.version > VERSION) throw InvalidBackupException("Backup was created by a newer app version")
        return envelope.data
    }

    fun looksLikeBackup(text: String): Boolean = text.trimStart().startsWith("{") && text.contains(FORMAT)
}
