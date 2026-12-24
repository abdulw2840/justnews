package com.justnews.app.data

import org.xmlpull.v1.XmlPullParser

/**
 * One streaming parser for RSS 2.0, RSS 1.0 (RDF) and Atom. It works on a plain [XmlPullParser], so the app
 * uses the platform one and the unit tests use kxml2.
 */
object FeedParser {
    const val MAX_ITEMS = 60
    private const val MAX_CONTENT = 150_000

    private val imgTag = Regex("(?i)<img\\s[^>]*?>")
    private val srcAttr = Regex("(?i)\\b(?:data-src|data-lazy-src|src)\\s*=\\s*[\"']([^\"']+)[\"']")
    private val sizeOne = Regex("(?i)\\b(?:width|height)\\s*=\\s*[\"']?[01][\"']?[\\s/>]")
    private val badImage = Regex("(?i)(pixel|tracking|feedburner|doubleclick|/ads?/|spacer|blank\\.gif|1x1|beacon|emoji|gravatar)")
    private val imageExt = Regex("(?i)\\.(jpe?g|png|webp|gif|avif)(\\?.*)?$")
    private val bbcSize = Regex("(ichef\\.bbci\\.co\\.uk/[^/]+(?:/[^/]+)?/)(\\d{2,3})/")

    private class Candidate(val url: String, val score: Int)

    private class ItemBuilder {
        var title: String = ""
        var link: String? = null
        var linkIsAlternate = false
        var guid: String? = null
        var desc: String? = null
        var content: String? = null
        var mediaDesc: String? = null
        var author: String? = null
        var published: String? = null
        var updated: String? = null
        val images = ArrayList<Candidate>(4)
    }

    fun parse(p: XmlPullParser, now: Long = System.currentTimeMillis()): ParsedFeed {
        var feedTitle: String? = null
        var feedSite: String? = null
        val items = ArrayList<ParsedItem>()
        var guard = 0
        while (true) {
            val ev = p.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            if (ev != XmlPullParser.START_TAG) continue
            if (++guard > 200_000) break
            when (val name = localName(p)) {
                "item", "entry" -> {
                    readItem(p, now)?.let { if (items.size < MAX_ITEMS) items += it }
                    if (items.size >= MAX_ITEMS) break
                }
                "image", "textinput", "skiphours", "skipdays" -> skipTree(p)
                "title" -> {
                    val t = readText(p)
                    if (feedTitle == null && t.isNotBlank()) feedTitle = TextUtil.stripHtml(t)
                }
                "link" -> {
                    val href = p.getAttributeValue(null, "href")
                    if (href != null) {
                        val rel = p.getAttributeValue(null, "rel")
                        if (feedSite == null && (rel == null || rel == "alternate")) feedSite = href
                        skipTree(p)
                    } else {
                        val t = readText(p)
                        if (feedSite == null && t.startsWith("http")) feedSite = t
                    }
                }
                else -> Unit
            }
        }
        return ParsedFeed(feedTitle, feedSite, items)
    }

    private fun localName(p: XmlPullParser): String = p.name.lowercase().removePrefix("atom:")

    private fun readItem(p: XmlPullParser, now: Long): ParsedItem? {
        val b = ItemBuilder()
        val depth = p.depth
        while (true) {
            val ev = p.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            if (ev == XmlPullParser.END_TAG && p.depth == depth) break
            if (ev != XmlPullParser.START_TAG) continue
            when (val n = localName(p)) {
                "title" -> if (b.title.isEmpty()) b.title = readText(p) else skipTree(p)
                "link" -> {
                    val href = p.getAttributeValue(null, "href")
                    if (href != null) {
                        val rel = p.getAttributeValue(null, "rel")
                        val type = p.getAttributeValue(null, "type").orEmpty()
                        if (rel == "enclosure" && type.startsWith("image")) b.images += Candidate(href, 600)
                        else if ((rel == null || rel == "alternate") && (b.link == null || !b.linkIsAlternate)) {
                            b.link = href
                            b.linkIsAlternate = rel == "alternate"
                        }
                        skipTree(p)
                    } else {
                        val t = readText(p)
                        if (t.isNotBlank() && b.link == null) b.link = t
                    }
                }
                "guid", "id" -> b.guid = readText(p)
                "description", "summary" -> if (b.desc == null) b.desc = readText(p) else skipTree(p)
                "content:encoded", "content" -> {
                    val src = p.getAttributeValue(null, "src")
                    if (src != null) skipTree(p) else b.content = readText(p)
                }
                "media:description" -> b.mediaDesc = readText(p)
                "dc:creator", "itunes:author" -> if (b.author == null) b.author = readText(p) else skipTree(p)
                "author" -> if (b.author == null) b.author = readAuthor(p) else skipTree(p)
                "pubdate", "published", "dc:date", "date", "issued", "created" ->
                    if (b.published == null) b.published = readText(p) else skipTree(p)
                "updated", "modified", "dcterms:modified" -> if (b.updated == null) b.updated = readText(p) else skipTree(p)
                "media:content" -> {
                    val url = p.getAttributeValue(null, "url")
                    val medium = p.getAttributeValue(null, "medium").orEmpty()
                    val type = p.getAttributeValue(null, "type").orEmpty()
                    val width = p.getAttributeValue(null, "width")?.toIntOrNull()
                    if (url != null && medium != "video" && medium != "audio" && !type.startsWith("video") && !type.startsWith("audio") &&
                        (medium == "image" || type.startsWith("image") || imageExt.containsMatchIn(url) || (medium.isEmpty() && type.isEmpty()))
                    ) {
                        b.images += Candidate(url, width ?: 700)
                    }
                }
                "media:thumbnail" -> {
                    val url = p.getAttributeValue(null, "url")
                    if (url != null) b.images += Candidate(url, p.getAttributeValue(null, "width")?.toIntOrNull() ?: 150)
                }
                "enclosure" -> {
                    val url = p.getAttributeValue(null, "url")
                    val type = p.getAttributeValue(null, "type").orEmpty()
                    if (url != null && (type.startsWith("image") || (type.isEmpty() && imageExt.containsMatchIn(url)))) {
                        b.images += Candidate(url, 600)
                    }
                    skipTree(p)
                }
                "itunes:image" -> {
                    val href = p.getAttributeValue(null, "href")
                    if (href != null) b.images += Candidate(href, 400)
                }
                "source" -> skipTree(p)
                else -> if (n.startsWith("gd:") || n == "category" || n == "comments") skipTree(p)
            }
        }
        return build(b, now)
    }

    private fun build(b: ItemBuilder, now: Long): ParsedItem? {
        val title = TextUtil.stripHtml(b.title)
        if (title.isBlank()) return null
        val rawLink = (b.link?.takeIf { it.startsWith("http") || it.startsWith("//") }
            ?: b.guid?.takeIf { it.startsWith("http") })?.trim() ?: return null
        val cleaned = LinkCleaner.clean(rawLink)

        val body = b.content
        var summary = ""
        for (source in listOf(b.desc, body, b.mediaDesc)) {
            val t = TextUtil.summary(source)
            if (t.isNotBlank() && !t.equals(title, ignoreCase = true)) {
                summary = t
                break
            }
        }

        val longDesc = b.desc?.takeIf { it.length > 700 && it.indexOf('<') >= 0 }
        val content = (body?.takeIf { it.length > 40 } ?: longDesc)?.take(MAX_CONTENT)

        val candidates = ArrayList(b.images)
        firstHtmlImage(b.desc)?.let { candidates += Candidate(it, 500) }
        if (candidates.none { it.score >= 500 }) firstHtmlImage(body)?.let { candidates += Candidate(it, 500) }
        val image = candidates
            .mapNotNull { c -> normalizeImage(c.url)?.let { Candidate(it, c.score) } }
            .maxByOrNull { it.score }?.url

        val time = DateParser.parse(b.published) ?: DateParser.parse(b.updated)
        val published = time?.coerceAtMost(now)

        val author = b.author?.let { TextUtil.stripHtml(it) }?.takeIf { it.isNotBlank() && it.length < 80 }
        return ParsedItem(
            guid = b.guid?.trim()?.takeIf { it.isNotEmpty() },
            title = title,
            link = cleaned.url,
            summary = summary,
            content = content,
            author = author,
            published = published,
            image = image,
            strippedParams = cleaned.removed,
        )
    }

    private fun firstHtmlImage(html: String?): String? {
        if (html.isNullOrEmpty() || html.indexOf("<img", ignoreCase = true) < 0) return null
        for (m in imgTag.findAll(html)) {
            val tag = m.value
            if (sizeOne.containsMatchIn(tag)) continue
            val src = srcAttr.find(tag)?.groupValues?.get(1) ?: continue
            if (src.startsWith("data:") || badImage.containsMatchIn(src)) continue
            return src.replace("&amp;", "&")
        }
        return null
    }

    internal fun normalizeImage(raw: String): String? {
        var u = raw.trim().replace("&amp;", "&")
        if (u.startsWith("//")) u = "https:$u"
        if (u.startsWith("http://")) u = "https://" + u.substring(7)
        if (!u.startsWith("https://")) return null
        if (badImage.containsMatchIn(u)) return null
        // The BBC serves the same picture in several widths; ask for a sharp one.
        val bbc = bbcSize.find(u)
        if (bbc != null) {
            val w = bbc.groupValues[2].toInt()
            if (w in 96..480) u = u.replaceRange(bbc.range, bbc.groupValues[1] + "800/")
        }
        return u
    }

    private fun readAuthor(p: XmlPullParser): String {
        val depth = p.depth
        val direct = StringBuilder()
        var name: String? = null
        while (true) {
            val ev = p.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            if (ev == XmlPullParser.END_TAG && p.depth == depth) break
            when (ev) {
                XmlPullParser.TEXT -> if (p.depth == depth) direct.append(p.text)
                XmlPullParser.START_TAG -> if (p.name.equals("name", true) && name == null) name = readText(p) else skipTree(p)
            }
        }
        return (name ?: direct.toString()).trim()
    }

    /** Reads the text of the current element and leaves the parser on its end tag. */
    private fun readText(p: XmlPullParser): String {
        val depth = p.depth
        val sb = StringBuilder()
        while (true) {
            val ev = p.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            if (ev == XmlPullParser.END_TAG && p.depth == depth) break
            if (ev == XmlPullParser.TEXT || ev == XmlPullParser.CDSECT || ev == XmlPullParser.ENTITY_REF) sb.append(p.text)
        }
        return sb.toString().trim()
    }

    private fun skipTree(p: XmlPullParser) {
        val depth = p.depth
        while (true) {
            val ev = p.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            if (ev == XmlPullParser.END_TAG && p.depth == depth) break
        }
    }
}
