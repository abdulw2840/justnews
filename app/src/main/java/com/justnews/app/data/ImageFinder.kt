package com.justnews.app.data

import org.jsoup.Jsoup

/**
 * Finds the picture a story page declares for link previews (Open Graph / Twitter card), for stories whose
 * feed carries no picture. Only the top of the page is ever needed.
 */
object ImageFinder {
    private val selectors = listOf(
        "meta[property=og:image:secure_url]",
        "meta[property=og:image]",
        "meta[name=og:image]",
        "meta[name=twitter:image]",
        "meta[property=twitter:image]",
        "meta[name=twitter:image:src]",
        "meta[itemprop=image]",
        "link[rel=image_src]",
    )

    /** Site logos and placeholders make poor story pictures; the card's own artwork is nicer. */
    private val generic = Regex("(?i)(logo|favicon|placeholder|fallback|default[-_]?(share|og|social|image|thumb)|share[-_]?default|sprite|blank\\.)")

    fun find(html: String, pageUrl: String): String? {
        val doc = Jsoup.parse(html, pageUrl)
        for (selector in selectors) {
            for (el in doc.select(selector)) {
                val raw = (if (el.normalName() == "link") el.attr("abs:href") else el.attr("abs:content")).trim()
                if (raw.isEmpty() || generic.containsMatchIn(raw)) continue
                FeedParser.normalizeImage(raw)?.let { return it }
            }
        }
        return null
    }

    private val markers = listOf("og:image", "twitter:image")

    /** True once [lowerTail] holds a complete preview-image tag or the end of the page head. */
    fun headComplete(lowerTail: String): Boolean {
        if (lowerTail.contains("</head>")) return true
        for (m in markers) {
            val i = lowerTail.lastIndexOf(m)
            if (i >= 0 && lowerTail.indexOf('>', i) > 0) return true
        }
        return false
    }
}
