package com.justnews.app.data

import org.jsoup.Jsoup

/** Picks a source's logo from its home page: the touch icon or the largest declared icon, never an SVG. */
object LogoFinder {
    private val sizeRe = Regex("(\\d{2,4})")

    /** Candidate logo addresses for a site, best first. [origin] is like "https://www.example.com". */
    fun candidates(html: String?, pageUrl: String, origin: String): List<String> {
        val scored = ArrayList<Pair<Int, String>>()
        if (!html.isNullOrBlank()) {
            val doc = Jsoup.parse(html, pageUrl)
            for (el in doc.select("link[rel][href]")) {
                val rel = el.attr("rel").lowercase()
                if (!rel.contains("icon") || rel.contains("mask")) continue
                val href = el.attr("abs:href").trim()
                if (!href.startsWith("http") || href.lowercase().substringBefore('?').endsWith(".svg")) continue
                val size = sizeRe.find(el.attr("sizes"))?.value?.toIntOrNull() ?: 0
                val score = size + (if (rel.contains("apple-touch")) 1000 else 0)
                scored += score to href
            }
        }
        val out = scored.sortedByDescending { it.first }.map { it.second }.toMutableList()
        out += "$origin/apple-touch-icon.png"
        out += "$origin/favicon.ico"
        return out.map { if (it.startsWith("http://")) "https://" + it.substring(7) else it }.distinct()
    }

    /** Whether [bytes] (with [contentType]) is a picture a phone can draw. */
    fun isPicture(bytes: ByteArray, contentType: String?): Boolean {
        if (bytes.size < 64) return false
        val ct = contentType.orEmpty().lowercase()
        if (ct.contains("svg")) return false
        if (ct.startsWith("image/")) return true
        val b = bytes
        val png = b[0] == 0x89.toByte() && b[1] == 'P'.code.toByte()
        val jpg = b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte()
        val ico = b[0] == 0.toByte() && b[1] == 0.toByte() && b[2] == 1.toByte() && b[3] == 0.toByte()
        val gif = b[0] == 'G'.code.toByte() && b[1] == 'I'.code.toByte()
        val webp = b.size > 12 && b[8] == 'W'.code.toByte() && b[9] == 'E'.code.toByte()
        return png || jpg || ico || gif || webp
    }

    /** Hosts that serve only feeds; their logo lives on the main site instead. */
    fun isFeedHost(host: String): Boolean {
        val h = host.lowercase()
        return h.startsWith("feeds.") || h.startsWith("rss.") || h.startsWith("feed.") || h.contains("feedburner") || h.startsWith("api.")
    }
}
