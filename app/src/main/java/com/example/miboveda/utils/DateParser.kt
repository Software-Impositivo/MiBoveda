package com.example.miboveda.utils

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.DateTimeParseException
import java.util.Locale

/**
 * Convierte las fechas que devuelve el OCR a epoch millis.
 * Soportes: "09/09/2026", "09-09-2026", "8 sep 2026", "2026-09-08".
 * Devuelve null si no reconoce el formato.
 */
fun parseDateToMillis(text: String): Long? {
    val t = text.trim().replace(",", " ")
    if (t.isBlank()) return null

    val formatters = listOf(
        DateTimeFormatter.ofPattern("d/M/yyyy"),
        DateTimeFormatter.ofPattern("d/M/yy"),
        DateTimeFormatter.ofPattern("d-M-yyyy"),
        DateTimeFormatter.ofPattern("yyyy-M-d"),
        DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("d MMM yyyy")
            .toFormatter(Locale.forLanguageTag("es")),
        DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("d MMM yyyy")
            .toFormatter(Locale.forLanguageTag("en")),
    )

    for (f in formatters) {
        try {
            val date = LocalDate.parse(t, f)
            return date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        } catch (_: DateTimeParseException) {
            // intenta el siguiente formato
        }
    }
    return null
}

private val displayFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es"))

/** De epoch millis a "8 sep 2026". */
fun millisToDisplay(millis: Long): String =
    java.time.Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .format(displayFormatter)

/**
 * De epoch millis en UTC (como los que devuelve Material DatePicker) a "8 sep 2026".
 * Se usa en el calendario para evitar el corrimiento de un día por zona horaria.
 */
fun utcMillisToDisplay(millis: Long): String =
    java.time.Instant.ofEpochMilli(millis)
        .atZone(java.time.ZoneOffset.UTC)
        .toLocalDate()
        .format(displayFormatter)
