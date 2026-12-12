package com.imhamiddev.wgclient.data

/**
 * WireGuard itself carries no data-limit information, but many providers put it in a comment,
 * e.g. "# Data: 50 GB". We look only at comment lines that contain a volume-like keyword.
 */
object QuotaDetector {
    private val keyword = Regex("(?i)(data|volume|traffic|quota|limit|bandwidth|حجم|ترافیک|سهمیه)")
    private val amount = Regex(
        "(?i)(\\d+(?:[.,]\\d+)?)\\s*(TiB|TB|GiB|GB|MiB|MB|ترابایت|گیگابایت|گیگ|مگابایت|مگ|T|G|M)(?![A-Za-z])"
    )

    fun detect(config: String): Long? {
        for (raw in config.lineSequence()) {
            val line = raw.trim()
            if (!(line.startsWith("#") || line.startsWith(";") || line.startsWith("//"))) continue
            val text = normalizeDigits(line)
            if (!keyword.containsMatchIn(text)) continue
            val m = amount.find(text) ?: continue
            val value = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: continue
            val unit = m.groupValues[2].lowercase()
            val mult = when {
                unit.startsWith("t") || unit.contains("ترا") -> DataUnit.TB.bytes
                unit.startsWith("g") || unit.contains("گیگ") -> DataUnit.GB.bytes
                else -> DataUnit.MB.bytes
            }
            val bytes = (value * mult).toLong()
            if (bytes > 0) return bytes
        }
        return null
    }

    fun normalizeDigits(s: String): String = buildString(s.length) {
        for (c in s) append(
            when (c) {
                in '\u06F0'..'\u06F9' -> '0' + (c - '\u06F0')
                in '\u0660'..'\u0669' -> '0' + (c - '\u0660')
                '\u066B' -> '.'
                else -> c
            }
        )
    }

    /** Parses user-typed amounts like "12.5", "۱۲٫۵" or "12,5". */
    fun parseDecimal(s: String): Double? =
        normalizeDigits(s.trim()).replace(',', '.').toDoubleOrNull()
}
