package io.github.ak800i.bblog.core.legacy

import java.sql.Connection

/** Test-only [LegacyRowSource] backed by sqlite-jdbc. */
class JdbcRowSource(private val conn: Connection) : LegacyRowSource {
    override fun tables(): Set<String> = conn.createStatement().use { st ->
        st.executeQuery("SELECT name FROM sqlite_master WHERE type='table'").use { rs ->
            buildSet { while (rs.next()) add(rs.getString(1)) }
        }
    }

    override fun rows(table: String): List<Map<String, Any?>> = conn.createStatement().use { st ->
        st.executeQuery("SELECT * FROM $table").use { rs ->
            val md = rs.metaData
            buildList {
                while (rs.next()) {
                    add((1..md.columnCount).associate { md.getColumnName(it) to rs.getObject(it) })
                }
            }
        }
    }
}
