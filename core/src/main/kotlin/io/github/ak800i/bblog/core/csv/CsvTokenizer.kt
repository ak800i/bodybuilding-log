package io.github.ak800i.bblog.core.csv

/** Minimal RFC 4180 reader: quoted fields, doubled quotes, embedded separators/newlines, CRLF. */
object CsvTokenizer {
    fun detectSeparator(text: String): Char {
        val firstLine = firstRecordLine(text)
        val commas = countOutsideQuotes(firstLine, ',')
        val semicolons = countOutsideQuotes(firstLine, ';')
        return if (semicolons > commas) ';' else ','
    }

    fun parse(text: String, separator: Char = detectSeparator(text)): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val s = text.removePrefix("\uFEFF")
        var rowHasContent = false
        while (i < s.length) {
            val c = s[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < s.length && s[i + 1] == '"') {
                        field.append('"'); i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> { inQuotes = true; rowHasContent = true }
                    separator -> { row.add(field.toString()); field.clear(); rowHasContent = true }
                    '\r' -> {}
                    '\n' -> {
                        if (rowHasContent || field.isNotEmpty()) {
                            row.add(field.toString()); rows.add(row)
                        }
                        row = mutableListOf(); field.clear(); rowHasContent = false
                    }
                    else -> { field.append(c); rowHasContent = true }
                }
            }
            i++
        }
        if (rowHasContent || field.isNotEmpty()) {
            row.add(field.toString()); rows.add(row)
        }
        return rows
    }

    fun quote(value: String): String = "\"" + value.replace("\"", "\"\"") + "\""

    private fun firstRecordLine(text: String): String {
        var inQuotes = false
        val sb = StringBuilder()
        for (c in text) {
            if (c == '"') inQuotes = !inQuotes
            if (c == '\n' && !inQuotes) break
            sb.append(c)
        }
        return sb.toString()
    }

    private fun countOutsideQuotes(line: String, ch: Char): Int {
        var inQuotes = false
        var n = 0
        for (c in line) {
            if (c == '"') inQuotes = !inQuotes else if (c == ch && !inQuotes) n++
        }
        return n
    }
}
