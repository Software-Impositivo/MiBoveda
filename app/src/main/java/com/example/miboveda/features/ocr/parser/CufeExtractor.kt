package com.example.miboveda.features.ocr.parser

data class CufeInfo(val value: String, val isComplete: Boolean)

/**
 * CUFE/CUDE impreso: 96 caracteres hexadecimales (SHA-384), casi siempre partido
 * en dos filas. En las tirillas suele perderse un carácter en el borde del papel,
 * por eso solo se acepta como completo si quedan exactamente 96.
 */
object CufeExtractor {

    const val LENGTH = 96
    private val LABEL = Regex("""\b(CUFE|CUDE)\b\s*:?\s*""")
    private val HEX_ONLY = Regex("""^[0-9a-f]+$""")

    fun extract(rows: List<TextRow>): CufeInfo? {
        val start = rows.indexOfFirst { LABEL.containsMatchIn(it.norm) }
        if (start < 0) return null
        val labelMatch = LABEL.find(rows[start].norm)!!
        val builder = StringBuilder(clean(rows[start].originalFrom(labelMatch.range.last + 1)))

        var next = start + 1
        while (builder.length < LENGTH && next < rows.size) {
            val continuation = clean(rows[next].original)
            val raw = rows[next].original.replace(" ", "")
            val looksHex = continuation.length >= 8 && continuation.length >= raw.length * 0.9
            if (!looksHex) break
            builder.append(continuation)
            next++
        }
        val value = builder.toString()
        if (value.length < 20) return null
        return CufeInfo(value.take(LENGTH), value.length == LENGTH && HEX_ONLY.matches(value))
    }

    /** Corrige confusiones típicas del OCR en hexadecimal y deja solo [0-9a-f]. */
    fun clean(text: String): String =
        text.lowercase()
            .map { c ->
                when (c) {
                    'o' -> '0'
                    'l', 'i', '|' -> '1'
                    's' -> '5'
                    'g' -> '9'
                    'z' -> '2'
                    else -> c
                }
            }
            .filter { it in '0'..'9' || it in 'a'..'f' }
            .joinToString("")
}
