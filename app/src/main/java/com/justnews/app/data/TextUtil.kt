package com.justnews.app.data

import org.jsoup.parser.Parser

object TextUtil {
    private val scriptStyle = Regex("(?is)<(script|style)[^>]*>.*?</\\1>")
    private val blockTag = Regex("(?i)</?(p|div|li|ul|ol|br|h[1-6]|tr|td|table|blockquote|section|article|figure|figcaption|pre)\\b[^>]*>")
    private val tags = Regex("<[^>]*>")
    private val spaces = Regex("[\\s\\u00A0]+")
    private val wpFooter = Regex("(?i)\\s*The post .{1,300}? appeared first on .{1,120}?\\.?\\s*$")
    private val readMore = Regex("(?i)\\s*(\\[\\u2026\\]|\\[\\.\\.\\.\\]|continue reading.*|read more.*|read the full story.*|\\u2026\\s*read more.*)\\s*$")

    /** Plain text from an HTML fragment (no DOM, so it is cheap enough for every feed item). */
    fun stripHtml(html: String?): String {
        if (html.isNullOrEmpty()) return ""
        var s = html
        if (s.indexOf('<') >= 0) {
            s = scriptStyle.replace(s, " ")
            s = blockTag.replace(s, " ")
            s = tags.replace(s, "")
        }
        if (s.indexOf('&') >= 0) s = Parser.unescapeEntities(s, false)
        return spaces.replace(s, " ").trim()
    }

    fun summary(html: String?, max: Int = 320): String {
        var s = stripHtml(html)
        s = wpFooter.replace(s, "")
        s = readMore.replace(s, "")
        return truncate(s.trim(), max)
    }

    fun truncate(s: String, max: Int): String {
        if (s.length <= max) return s
        val cut = s.lastIndexOf(' ', max).let { if (it < max / 2) max else it }
        return s.substring(0, cut).trimEnd(',', ';', ':', '-', ' ', '.') + "…"
    }

    fun host(url: String): String {
        val noScheme = url.substringAfter("://", url)
        return noScheme.substringBefore('/').substringBefore('?').substringBefore(':').removePrefix("www.")
    }

    /** Short relative time, e.g. "now", "5m", "3h", "2d", "Mar 4". */
    fun ago(then: Long, now: Long = System.currentTimeMillis()): String {
        val d = now - then
        if (d < 0) return "now"
        val min = d / 60_000
        return when {
            min < 1 -> "now"
            min < 60 -> "${min}m"
            min < 60 * 24 -> "${min / 60}h"
            min < 60 * 24 * 7 -> "${min / (60 * 24)}d"
            else -> {
                val c = java.util.Calendar.getInstance().apply { timeInMillis = then }
                val m = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
                "${m[c.get(java.util.Calendar.MONTH)]} ${c.get(java.util.Calendar.DAY_OF_MONTH)}"
            }
        }
    }
}
