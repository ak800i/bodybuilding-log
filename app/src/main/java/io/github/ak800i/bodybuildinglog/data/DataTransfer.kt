package io.github.ak800i.bodybuildinglog.data

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.provider.OpenableColumns
import io.github.ak800i.bblog.core.backup.JsonBackup
import io.github.ak800i.bblog.core.csv.CsvExporter
import io.github.ak800i.bblog.core.data.BundleMerger
import io.github.ak800i.bblog.core.legacy.LegacyBackupCrypto
import io.github.ak800i.bblog.core.legacy.LegacyCsvParser
import io.github.ak800i.bblog.core.legacy.LegacyDbMapper
import io.github.ak800i.bblog.core.legacy.LegacyFormatException
import io.github.ak800i.bblog.core.legacy.LegacyRowSource
import io.github.ak800i.bblog.core.model.DataBundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.ZoneId

enum class ImportKind(val label: String) {
    LEGACY_BACKUP("Bodybuilding Workout Log backup (bbworkoutlog.db)"),
    LEGACY_DATABASE("Bodybuilding Workout Log database"),
    LEGACY_CSV("Bodybuilding Workout Log CSV export"),
    JSON_BACKUP("Bodybuilding Log backup"),
}

data class ParsedImport(val kind: ImportKind, val bundle: DataBundle, val skippedRows: Int, val fileName: String?)

/** Reads every supported import format and writes exports through the Storage Access Framework. */
class DataTransfer(private val context: Context, private val repo: Repository, private val zone: () -> ZoneId = ZoneId::systemDefault) {

    suspend fun parse(uri: Uri, password: String? = null): ParsedImport = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw LegacyFormatException("Could not open the file")
        parseBytes(bytes, password).copy(fileName = displayName(uri))
    }

    fun parseBytes(bytes: ByteArray, password: String? = null): ParsedImport {
        if (bytes.isEmpty()) throw LegacyFormatException("The file is empty")
        if (LegacyBackupCrypto.isSqlite(bytes)) {
            val r = readLegacyDb(bytes)
            return ParsedImport(ImportKind.LEGACY_DATABASE, r.bundle, r.skippedRows, null)
        }
        if (LegacyBackupCrypto.looksEncrypted(bytes)) {
            val pw = password?.takeIf { it.isNotEmpty() }?.toCharArray() ?: LegacyBackupCrypto.ORIGINAL_PASSWORD
            val r = readLegacyDb(LegacyBackupCrypto.toSqlite(bytes, pw))
            return ParsedImport(ImportKind.LEGACY_BACKUP, r.bundle, r.skippedRows, null)
        }
        val text = bytes.decodeToString()
        if (JsonBackup.looksLikeBackup(text)) return ParsedImport(ImportKind.JSON_BACKUP, JsonBackup.decode(text), 0, null)
        val r = LegacyCsvParser.parse(text, zone())
        return ParsedImport(ImportKind.LEGACY_CSV, r.bundle, r.skippedRows, null)
    }

    private fun readLegacyDb(bytes: ByteArray): io.github.ak800i.bblog.core.legacy.ImportResult {
        val file = File.createTempFile("legacy-import", ".db", context.cacheDir)
        try {
            file.writeBytes(bytes)
            val db = try {
                SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
            } catch (e: Exception) {
                throw LegacyFormatException("The database could not be opened", e)
            }
            return db.use { LegacyDbMapper.map(CursorRowSource(it), zone()) }
        } finally {
            file.delete()
            File(file.path + "-journal").delete()
        }
    }

    suspend fun apply(parsed: ParsedImport, merge: Boolean) {
        val result = if (merge) BundleMerger.merge(repo.snapshot(), parsed.bundle) else parsed.bundle
        repo.replaceAll(result)
    }

    suspend fun exportCsv(uri: Uri) = write(uri, CsvExporter.export(repo.snapshot(), zone()))

    suspend fun exportJson(uri: Uri) = write(uri, JsonBackup.encode(repo.snapshot()))

    private suspend fun write(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) }
            ?: throw IllegalStateException("Could not write the file")
    }

    private fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
}

/** [LegacyRowSource] over an Android SQLite database. */
class CursorRowSource(private val db: SQLiteDatabase) : LegacyRowSource {
    override fun tables(): Set<String> =
        db.rawQuery("SELECT name FROM sqlite_master WHERE type = 'table'", null).use { c ->
            buildSet { while (c.moveToNext()) add(c.getString(0)) }
        }

    override fun rows(table: String): List<Map<String, Any?>> =
        db.rawQuery("SELECT * FROM \"${table.replace("\"", "")}\"", null).use { c ->
            val names = c.columnNames
            buildList {
                while (c.moveToNext()) {
                    val row = HashMap<String, Any?>(names.size * 2)
                    for (i in names.indices) {
                        row[names[i]] = when (c.getType(i)) {
                            Cursor.FIELD_TYPE_NULL -> null
                            Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                            Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                            Cursor.FIELD_TYPE_STRING -> c.getString(i)
                            else -> c.getBlob(i)
                        }
                    }
                    add(row)
                }
            }
        }
}
