package com.justnews.app.data

import android.util.Xml
import java.io.ByteArrayInputStream
import java.net.URI
import org.jsoup.Jsoup
import org.xmlpull.v1.XmlPullParser

/** A feed that was found and read, ready to be added. */
data class FoundFeed(val url: String, val title: String, val site: String?, val items: List<ParsedItem>)

/** Parsing helpers shared by the refresh engine and the "add source" flow. */
object FeedReader {
    class NotAFeed : Exception("Not a feed")

    fun looksLikeFeed(bytes: ByteArray): Boolean {
        val head = String(bytes, 0, minOf(bytes.size, 2048), Charsets.UTF_8).lowercase()
        return head.contains("<rss") || head.contains("<feed") || head.contains("<rdf:rdf") || head.contains("<rdf ")
    }

    fun parse(bytes: ByteArray): ParsedFeed {
        // Reject entity declarations: a hostile feed could use them to blow up memory.
        val head = String(bytes, 0, minOf(bytes.size, 8192), Charsets.UTF_8)
        if (head.contains("<!ENTITY", ignoreCase = true)) throw NotAFeed()
        var start = 0
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) start = 3
        while (start < bytes.size && (bytes[start] == ' '.code.toByte() || bytes[start] == '\n'.code.toByte() || bytes[start] == '\r'.code.toByte() || bytes[start] == '\t'.code.toByte())) start++
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(bytes, start, bytes.size - start), null)
        return FeedParser.parse(parser)
    }
}

object Discovery {
    private val commonPaths = listOf("/feed", "/feed/", "/rss", "/rss.xml", "/feed.xml", "/atom.xml", "/index.xml", "/feeds/posts/default")

    /** Turns what the user typed into a feed: a feed address works as is, a website address is searched for its feed. */
    suspend fun find(input: String): Result<FoundFeed> {
        val url = normalize(input) ?: return Result.failure(IllegalArgumentException("That doesn't look like a web address."))
        return try {
            direct(url)?.let { return Result.success(it) }
            val page = Net.get(url, accept = "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.5", maxBytes = Net.MAX_PAGE_BYTES)
            if (page.code !in 200..299 || page.bytes == null) {
                return Result.failure(IllegalStateException("The site answered with error ${page.code}."))
            }
            val html = String(page.bytes, Charsets.UTF_8)
            val doc = Jsoup.parse(html, page.finalUrl)
            val links = doc.select("link[rel~=(?i)alternate][type~=(?i)(rss|atom|xml)]")
                .mapNotNull { it.attr("abs:href").takeIf { h -> h.startsWith("http") } }
                .distinct()
            for (candidate in links) direct(candidate)?.let { return Result.success(it) }
            val origin = origin(page.finalUrl)
            if (origin != null) for (path in commonPaths) direct(origin + path)?.let { return Result.success(it) }
            Result.failure(IllegalStateException("No feed found on that page. Try the address of the feed itself."))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(describe(e)))
        }
    }

    private suspend fun direct(url: String): FoundFeed? = try {
        val res = Net.get(url)
        val bytes = res.bytes
        if (res.code in 200..299 && bytes != null && FeedReader.looksLikeFeed(bytes)) {
            val feed = FeedReader.parse(bytes)
            if (feed.items.isNotEmpty()) FoundFeed(res.finalUrl, feed.title ?: TextUtil.host(res.finalUrl), feed.site, feed.items) else null
        } else null
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    fun normalize(input: String): String? {
        var s = input.trim()
        if (s.isEmpty() || s.contains(' ')) return null
        s = s.removePrefix("feed://").removePrefix("rss://")
        if (!s.contains("://")) s = "https://$s"
        if (s.startsWith("http://")) s = "https://" + s.substring(7)
        if (!s.startsWith("https://") || !s.substringAfter("://").contains('.')) return null
        return specialCases(s)
    }

    /** Reddit and YouTube hide their feeds behind other addresses. */
    private fun specialCases(url: String): String {
        val host = TextUtil.host(url)
        val path = url.substringAfter("://").substringAfter('/', "")
        if (host.endsWith("reddit.com") && path.startsWith("r/") && !url.contains(".rss")) {
            return "https://www.reddit.com/" + path.trimEnd('/').substringBefore('?') + "/.rss"
        }
        if (host.endsWith("youtube.com") && path.startsWith("channel/")) {
            val id = path.removePrefix("channel/").substringBefore('/').substringBefore('?')
            if (id.isNotBlank()) return "https://www.youtube.com/feeds/videos.xml?channel_id=$id"
        }
        return url
    }

    private fun origin(url: String): String? = try {
        val u = URI(url)
        "${u.scheme}://${u.authority}"
    } catch (_: Exception) {
        null
    }

    fun describe(e: Exception): String = when (e) {
        is java.net.UnknownHostException -> "Can't reach that address. Check the spelling and your connection."
        is java.net.SocketTimeoutException -> "The site took too long to answer."
        is javax.net.ssl.SSLException -> "A secure connection could not be made."
        is java.net.UnknownServiceException -> "Only secure (https) addresses are supported."
        is FeedReader.NotAFeed -> "That isn't a feed."
        else -> "Couldn't read that address."
    }
}
