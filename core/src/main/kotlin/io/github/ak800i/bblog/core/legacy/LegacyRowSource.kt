package io.github.ak800i.bblog.core.legacy

/** Read-only access to the original app's SQLite database. Values are Long, Int, Double, String, ByteArray or null. */
interface LegacyRowSource {
    fun tables(): Set<String>

    /** All rows of [table] as column-name → value maps (`SELECT *`). */
    fun rows(table: String): List<Map<String, Any?>>
}
