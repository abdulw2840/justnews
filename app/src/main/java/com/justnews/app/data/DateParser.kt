package com.justnews.app.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale

/** Reads the many date spellings found in RSS (RFC 822) and Atom (ISO 8601) feeds. */
object DateParser {
    private fun fmt(pattern: String): DateTimeFormatter =
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(pattern).toFormatter(Locale.ENGLISH)

    private val rfcFormats = listOf(
        fmt("d MMM yyyy HH:mm:ss Z"),
        fmt("d MMM yyyy HH:mm Z"),
        fmt("d MMM yy HH:mm:ss Z"),
        fmt("d MMM yyyy H:mm:ss Z"),
        fmt("d MMMM yyyy HH:mm:ss Z"),
    )
    private val looseFormats = listOf(
        fmt("yyyy-MM-dd HH:mm:ss Z"),
        fmt("yyyy-MM-dd HH:mm:ss"),
        fmt("yyyy/MM/dd HH:mm:ss"),
        fmt("yyyy-MM-dd HH:mm"),
        fmt("d MMM yyyy HH:mm:ss"),
        fmt("MMM d, yyyy HH:mm:ss"),
    )
    private val dateOnly = listOf(fmt("yyyy-MM-dd"), fmt("d MMM yyyy"), fmt("MMM d, yyyy"), fmt("MMMM d, yyyy"))

    private val zones = mapOf(
        "UT" to "+0000", "UTC" to "+0000", "GMT" to "+0000", "Z" to "+0000",
        "EST" to "-0500", "EDT" to "-0400", "CST" to "-0600", "CDT" to "-0500",
        "MST" to "-0700", "MDT" to "-0600", "PST" to "-0800", "PDT" to "-0700",
        "IST" to "+0530", "BST" to "+0100", "CET" to "+0100", "CEST" to "+0200",
        "EET" to "+0200", "EEST" to "+0300", "JST" to "+0900", "AEST" to "+1000", "AEDT" to "+1100",
    )
    private val zoneWord = Regex("\\s+([A-Za-z]{1,4})$")
    private val numericZone = Regex("[+-]\\d{4}$")
    private val dayName = Regex("^[A-Za-z]{3,9},?\\s+")
    private val isoOffsetNoColon = Regex("([+-]\\d{2})(\\d{2})$")
    private val spaces = Regex("\\s+")

    fun parse(raw: String?): Long? {
        val s = raw?.trim().orEmpty()
        if (s.length < 6) return null

        if (s.contains('T') || (s.length >= 10 && s[4] == '-' && s[7] == '-')) {
            val iso = if (s.contains('T')) isoOffsetNoColon.replace(s, "$1:$2") else s
            attempt { Instant.parse(iso).toEpochMilli() }?.let { return it }
            attempt { OffsetDateTime.parse(iso).toInstant().toEpochMilli() }?.let { return it }
            attempt { ZonedDateTime.parse(iso).toInstant().toEpochMilli() }?.let { return it }
            attempt { LocalDateTime.parse(iso).toInstant(ZoneOffset.UTC).toEpochMilli() }?.let { return it }
        }

        var n = spaces.replace(s, " ")
        n = dayName.replace(n, "")
        val zm = zoneWord.find(n)
        if (zm != null) {
            val off = zones[zm.groupValues[1].uppercase()]
            if (off != null) n = n.substring(0, zm.range.first) + " " + off
        }
        val hasNumeric = numericZone.containsMatchIn(n)
        val withZone = if (hasNumeric) n else "$n +0000"
        for (f in rfcFormats) {
            attempt { ZonedDateTime.parse(withZone, f).toInstant().toEpochMilli() }?.let { return it }
        }
        for (f in looseFormats) {
            val text = if (f === looseFormats[0]) withZone else n
            attempt { ZonedDateTime.parse(text, f).toInstant().toEpochMilli() }?.let { return it }
            attempt { LocalDateTime.parse(n, f).toInstant(ZoneOffset.UTC).toEpochMilli() }?.let { return it }
        }
        for (f in dateOnly) {
            attempt { LocalDate.parse(n, f).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() }?.let { return it }
        }
        // Seconds since 1970 (a few custom feeds).
        if (s.all { it.isDigit() } && s.length in 9..13) {
            val v = s.toLongOrNull() ?: return null
            return if (s.length >= 12) v else v * 1000
        }
        return null
    }

    private inline fun attempt(block: () -> Long): Long? = try {
        block()
    } catch (_: Exception) {
        null
    }
}
