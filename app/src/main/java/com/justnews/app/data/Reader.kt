package com.justnews.app.data

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

data class Span(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val code: Boolean = false,
    val link: String? = null,
)

sealed interface Block {
    data class Heading(val level: Int, val spans: List<Span>) : Block
    data class Para(val spans: List<Span>) : Block
    data class Quote(val spans: List<Span>) : Block
    data class Bullet(val marker: String, val spans: List<Span>) : Block
    data class Picture(val url: String, val caption: String?) : Block
    data class Code(val text: String) : Block
    data object Rule : Block
}

data class ExtractedPage(
    val title: String?,
    val image: String?,
    val byline: String?,
    /** Cleaned HTML of the story only; this is what gets stored for offline reading. */
    val html: String,
    val blocks: List<Block>,
)

/**
 * Turns article HTML into a small list of blocks the reader draws natively. Nothing from the page is ever
 * executed: no scripts, no frames, no trackers, only text, links and pictures.
 */
object Reader {
    private const val MAX_BLOCKS = 400

    private val dropTags = "script,style,noscript,iframe,form,button,svg,canvas,template,object,embed,link,meta,input,select,textarea,dialog"
    private val pageDropTags = "nav,aside,footer,header,figure.ad,.ad,.ads,.advert,.advertisement"
    private val unlikely = Regex(
        "(?i)(^|[\\s_-])(related|share|sharing|social|comment|comments|promo|newsletter|subscribe|subscription|sidebar|advert|ad-slot|adslot|" +
            "cookie|breadcrumb|breadcrumbs|author-box|authorbox|recirc|more-from|trending|taboola|outbrain|paywall|toolbar|follow-us|read-next|" +
            "most-read|signup|sign-up|print-only|skip-link|byline-social|tags|tag-list|embed-container|video-player)($|[\\s_-])",
    )
    private val blockTags = setOf(
        "p", "div", "section", "article", "main", "header", "footer", "ul", "ol", "li", "blockquote", "pre", "figure",
        "h1", "h2", "h3", "h4", "h5", "h6", "hr", "table", "tr", "dl", "dt", "dd", "figcaption", "details", "summary", "center",
    )
    private val wpFooter = Regex("(?i)^The post .{1,300}? appeared first on .{1,120}$")
    private val tinyImage = Regex("(?i)(pixel|tracking|1x1|spacer|blank\\.gif|beacon|emoji|gravatar|/ads?/)")
    private val whitespaceRun = Regex("\\s+")
    private val lineBreakPad = Regex(" ?\n ?")

    private val sizeSuffix = Regex("(?i)-\\d{2,4}x\\d{2,4}(?=\\.[a-z]{3,4}$)")

    /** What identifies a picture across sizes and crops: its longest id-like path segment, or its path. */
    internal fun pictureKey(url: String): String {
        val path = url.substringAfter("://").substringAfter('/').substringBefore('?').substringBefore('#').lowercase()
        val segments = path.split('/').map { sizeSuffix.replace(it, "") }
        val id = segments.filter { it.length >= 16 }.maxByOrNull { it.length }
        return id ?: path
    }

    private fun plain(spans: List<Span>) = spans.joinToString("") { it.text }.lowercase().filter { it.isLetterOrDigit() }

    /**
     * Removes what the reader already shows above the story: a repeat of the headline, and the lead picture when it
     * is the same as the header picture. In that case the story's own copy becomes the header picture, because the
     * preview image sites declare often carries their logo stamped on it.
     */
    fun tidy(blocks: List<Block>, title: String, hero: String?): Pair<String?, List<Block>> {
        val t = title.lowercase().filter { it.isLetterOrDigit() }
        var header = hero
        val out = ArrayList<Block>(blocks.size)
        blocks.forEachIndexed { i, b ->
            if (i < 5) {
                val text = when (b) {
                    is Block.Heading -> plain(b.spans)
                    is Block.Para -> plain(b.spans)
                    else -> null
                }
                if (text != null && text.length > 15 && t.length > 15 && (text == t || t.startsWith(text) || text.startsWith(t))) return@forEachIndexed
                if (b is Block.Picture && hero != null && pictureKey(b.url) == pictureKey(hero)) {
                    header = b.url
                    return@forEachIndexed
                }
            }
            out += b
        }
        return header to out
    }

    /** Blocks for a fragment that came inside the feed itself. */
    fun fromFragment(html: String, baseUrl: String?): List<Block> {
        val doc = Jsoup.parseBodyFragment(html, baseUrl.orEmpty())
        doc.select(dropTags).remove()
        return toBlocks(doc.body())
    }

    /** Finds the story inside a full web page and returns it as blocks. */
    fun fromPage(html: String, pageUrl: String): ExtractedPage {
        val doc = Jsoup.parse(html, pageUrl)
        val title = doc.selectFirst("meta[property=og:title]")?.attr("content")?.takeIf { it.isNotBlank() } ?: doc.title().takeIf { it.isNotBlank() }
        val image = (doc.selectFirst("meta[property=og:image]") ?: doc.selectFirst("meta[name=twitter:image]"))
            ?.attr("abs:content")?.takeIf { it.startsWith("http") }
        val byline = doc.selectFirst("meta[name=author]")?.attr("content")?.takeIf { it.isNotBlank() && it.length < 80 }
        doc.select(dropTags).remove()
        doc.select(pageDropTags).remove()
        val container = findContainer(doc) ?: return ExtractedPage(title, image, byline, "", emptyList())
        for (el in container.allElements.toList()) {
            if (el === container || el.parent() == null) continue
            val marker = el.className() + " " + el.id()
            if (marker.isNotBlank() && unlikely.containsMatchIn(marker) && el.text().length < 1500) el.remove()
        }
        val html = container.html().take(400_000)
        var blocks = toBlocks(container)
        // The page title is shown by the reader already.
        if (title != null && blocks.firstOrNull() is Block.Heading) {
            val first = blocks.first() as Block.Heading
            val ft = first.spans.joinToString("") { it.text }
            if (ft.length > 12 && title.contains(ft.take(ft.length.coerceAtMost(30)), ignoreCase = true)) blocks = blocks.drop(1)
        }
        return ExtractedPage(title, image, byline, html, blocks)
    }

    private fun findContainer(doc: org.jsoup.nodes.Document): Element? {
        val preferred = listOf(
            "[itemprop=articleBody]", "article", ".article-body", ".article__body", ".story-body", ".entry-content",
            ".post-content", ".article-content", ".articleBody", "#article-body", "#story-body", "main",
        )
        var best: Element? = null
        var bestScore = 0
        for (sel in preferred) {
            for (el in doc.select(sel)) {
                val s = paragraphScore(el)
                if (s > bestScore) {
                    bestScore = s
                    best = el
                }
            }
            if (bestScore >= 900) return best
        }
        if (bestScore >= 400) return best
        // Fall back to the block that holds the most paragraph text.
        val scores = HashMap<Element, Int>()
        for (p in doc.select("p")) {
            val len = p.text().length
            if (len < 40) continue
            val parent = p.parent() ?: continue
            scores.merge(parent, len + 10, Int::plus)
            parent.parent()?.let { scores.merge(it, (len + 10) / 2, Int::plus) }
        }
        val top = scores.maxByOrNull { it.value }
        return if (top != null && top.value >= 200) top.key else best
    }

    private fun paragraphScore(el: Element): Int {
        var total = 0
        for (p in el.select("p")) {
            val len = p.text().length
            if (len >= 40) total += len
        }
        return total
    }

    // ---- HTML to blocks -------------------------------------------------------------------------------------

    private class Ctx(val out: MutableList<Block>) {
        val inline = ArrayList<Span>()

        fun flushPara(quote: Boolean = false) {
            val spans = trimSpans(inline)
            inline.clear()
            if (spans.isEmpty()) return
            val plain = spans.joinToString("") { it.text }
            if (wpFooter.matches(plain)) return
            if (plain.length < 50 && (plain.startsWith("Updated ") || plain.startsWith("Published ") || plain.startsWith("Posted "))) return
            out += if (quote) Block.Quote(spans) else Block.Para(spans)
        }
    }

    private fun toBlocks(root: Element): List<Block> {
        val out = ArrayList<Block>()
        val ctx = Ctx(out)
        walkChildren(root, ctx, quote = false)
        ctx.flushPara()
        return out.take(MAX_BLOCKS)
    }

    private fun walkChildren(parent: Element, ctx: Ctx, quote: Boolean) {
        for (child in parent.childNodes()) {
            if (ctx.out.size >= MAX_BLOCKS) return
            walk(child, ctx, quote)
        }
    }

    private fun walk(node: Node, ctx: Ctx, quote: Boolean) {
        when (node) {
            is TextNode -> addInline(ctx.inline, node.wholeText, Style())
            is Element -> {
                val tag = node.normalName()
                when {
                    tag == "br" -> addInline(ctx.inline, "\n", Style())
                    tag == "img" -> {
                        ctx.flushPara(quote)
                        imageBlock(node, null)?.let { ctx.out += it }
                    }
                    tag == "figure" -> {
                        ctx.flushPara(quote)
                        val img = node.selectFirst("img")
                        val cap = node.selectFirst("figcaption")?.text()?.trim()?.takeIf { it.isNotEmpty() }
                        if (img != null) imageBlock(img, cap)?.let { ctx.out += it }
                        else walkChildren(node, ctx, quote)
                    }
                    tag == "picture" -> {
                        ctx.flushPara(quote)
                        node.selectFirst("img")?.let { img -> imageBlock(img, null)?.let { ctx.out += it } }
                    }
                    tag == "hr" -> {
                        ctx.flushPara(quote)
                        ctx.out += Block.Rule
                    }
                    tag.length == 2 && tag[0] == 'h' && tag[1] in '1'..'6' -> {
                        ctx.flushPara(quote)
                        val spans = ArrayList<Span>()
                        collectInline(node, spans, Style())
                        val trimmed = trimSpans(spans)
                        if (trimmed.isNotEmpty()) ctx.out += Block.Heading(tag[1] - '0', trimmed)
                    }
                    tag == "pre" -> {
                        ctx.flushPara(quote)
                        val text = node.wholeText().trim('\n')
                        if (text.isNotBlank()) ctx.out += Block.Code(text.take(4000))
                    }
                    tag == "blockquote" -> {
                        ctx.flushPara(quote)
                        walkChildren(node, ctx, quote = true)
                        ctx.flushPara(quote = true)
                    }
                    tag == "ul" || tag == "ol" -> {
                        ctx.flushPara(quote)
                        var n = 0
                        for (li in node.children()) {
                            if (li.normalName() != "li") continue
                            n++
                            val spans = ArrayList<Span>()
                            collectInline(li, spans, Style(), skipLists = true)
                            val trimmed = trimSpans(spans)
                            if (trimmed.isNotEmpty()) ctx.out += Block.Bullet(if (tag == "ol") "$n." else "•", trimmed)
                            for (nested in li.children()) {
                                if (nested.normalName() == "ul" || nested.normalName() == "ol") walk(nested, ctx, quote)
                            }
                        }
                    }
                    tag == "table" -> {
                        ctx.flushPara(quote)
                        for (row in node.select("tr")) {
                            val line = row.children().joinToString("  ·  ") { it.text().trim() }.trim()
                            if (line.isNotBlank()) ctx.out += Block.Para(listOf(Span(line)))
                        }
                    }
                    tag == "p" -> {
                        ctx.flushPara(quote)
                        collectInline(node, ctx.inline, Style(), ctx = ctx)
                        ctx.flushPara(quote)
                    }
                    tag == "a" && node.selectFirst("img") != null && node.text().isBlank() -> {
                        ctx.flushPara(quote)
                        node.selectFirst("img")?.let { img -> imageBlock(img, null)?.let { ctx.out += it } }
                    }
                    tag in blockTags -> {
                        ctx.flushPara(quote)
                        walkChildren(node, ctx, quote)
                        ctx.flushPara(quote)
                    }
                    else -> collectInline(node, ctx.inline, Style(), ctx = ctx)
                }
            }
            else -> Unit
        }
    }

    private data class Style(val bold: Boolean = false, val italic: Boolean = false, val code: Boolean = false, val link: String? = null)

    /** Inline content of [el] (bold, italic, links, line breaks). Block images inside paragraphs are lifted out. */
    private fun collectInline(el: Element, out: MutableList<Span>, style: Style, skipLists: Boolean = false, ctx: Ctx? = null) {
        for (n in el.childNodes()) {
            when (n) {
                is TextNode -> addInline(out, n.wholeText, style)
                is Element -> {
                    val t = n.normalName()
                    when (t) {
                        "br" -> addInline(out, "\n", style)
                        "b", "strong" -> collectInline(n, out, style.copy(bold = true), skipLists, ctx)
                        "i", "em", "cite", "dfn" -> collectInline(n, out, style.copy(italic = true), skipLists, ctx)
                        "code", "kbd", "samp", "tt" -> collectInline(n, out, style.copy(code = true), skipLists, ctx)
                        "a" -> {
                            val href = n.attr("abs:href").ifBlank { n.attr("href") }
                            val ok = href.startsWith("http")
                            collectInline(n, out, if (ok) style.copy(link = href) else style, skipLists, ctx)
                        }
                        "ul", "ol" -> if (!skipLists) collectInline(n, out, style, skipLists, ctx)
                        "img", "picture", "figure" -> if (ctx != null) {
                            // A picture inside running text becomes its own block, between two paragraphs.
                            ctx.flushPara()
                            (if (t == "img") n else n.selectFirst("img"))?.let { img -> imageBlock(img, null)?.let { ctx.out += it } }
                        }
                        "sup", "sub" -> if (n.text().length < 4) Unit else collectInline(n, out, style, skipLists, ctx)
                        else -> collectInline(n, out, style, skipLists, ctx)
                    }
                }
                else -> Unit
            }
        }
    }

    private fun addInline(out: MutableList<Span>, raw: String, style: Style) {
        if (raw.isEmpty()) return
        val text = if (raw == "\n") "\n" else raw.replace(' ', ' ').replace(Regex("[\\s]+"), " ")
        if (text.isEmpty()) return
        val last = out.lastOrNull()
        if (last != null && last.bold == style.bold && last.italic == style.italic && last.code == style.code && last.link == style.link) {
            out[out.lastIndex] = last.copy(text = last.text + text)
        } else {
            out += Span(text, style.bold, style.italic, style.code, style.link)
        }
    }

    private fun trimSpans(spans: List<Span>): List<Span> {
        if (spans.isEmpty()) return emptyList()
        val list = spans.toMutableList()
        list[0] = list[0].copy(text = list[0].text.trimStart(' ', '\n'))
        list[list.lastIndex] = list.last().copy(text = list.last().text.trimEnd(' ', '\n'))
        return list.filter { it.text.isNotEmpty() }.map { it.copy(text = it.text.replace(lineBreakPad, "\n")) }
            .let { l -> if (l.sumOf { it.text.length } == 0) emptyList() else l }
    }

    private fun imageBlock(img: Element, caption: String?): Block.Picture? {
        var src = img.attr("abs:src")
        if (src.isBlank() || src.startsWith("data:")) src = img.attr("abs:data-src").ifBlank { img.attr("abs:data-lazy-src") }
        if (src.isBlank()) {
            val set = img.attr("srcset").ifBlank { img.attr("data-srcset") }
            src = bestFromSrcset(set, img)
        }
        if (!src.startsWith("http")) return null
        if (tinyImage.containsMatchIn(src)) return null
        val w = img.attr("width").toIntOrNull()
        val h = img.attr("height").toIntOrNull()
        if ((w != null && w <= 40) || (h != null && h <= 40)) return null
        val url = if (src.startsWith("http://")) "https://" + src.substring(7) else src
        return Block.Picture(url, caption ?: img.attr("alt").trim().takeIf { it.length > 8 })
    }

    /** The sharpest picture up to about 1200 px wide: big enough for a phone, small enough not to waste data. */
    private fun bestFromSrcset(set: String, img: Element): String {
        if (set.isBlank()) return ""
        var best = ""
        var bestW = -1
        var smallestOver = ""
        var smallestOverW = Int.MAX_VALUE
        for (part in set.split(',')) {
            val bits = part.trim().split(whitespaceRun)
            if (bits.isEmpty() || bits[0].isBlank()) continue
            val w = bits.getOrNull(1)?.removeSuffix("w")?.toIntOrNull() ?: 0
            if (w in 0..1200) {
                if (w >= bestW) {
                    bestW = w
                    best = bits[0]
                }
            } else if (w < smallestOverW) {
                smallestOverW = w
                smallestOver = bits[0]
            }
        }
        val pick = best.ifBlank { smallestOver }
        return if (pick.isBlank()) "" else resolve(pick, img)
    }

    private fun resolve(url: String, img: Element): String = try {
        java.net.URI(img.baseUri().ifBlank { "https://invalid.invalid/" }).resolve(url).toString()
    } catch (_: Exception) {
        url
    }
}
