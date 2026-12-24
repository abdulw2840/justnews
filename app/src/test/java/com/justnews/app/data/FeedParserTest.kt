package com.justnews.app.data

import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.kxml2.io.KXmlParser

class FeedParserTest {
    private fun parse(xml: String): ParsedFeed {
        val p = KXmlParser()
        p.setFeature("http://xmlpull.org/v1/doc/features.html#relaxed", true)
        p.setInput(ByteArrayInputStream(xml.toByteArray()), null)
        return FeedParser.parse(p, now = 1_800_000_000_000L)
    }

    @Test
    fun rssWithMediaAndTracking() {
        val feed = parse(
            """<?xml version="1.0"?>
            <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:content="http://purl.org/rss/1.0/modules/content/">
              <channel>
                <title>Example News</title><link>https://example.com/</link>
                <image><title>Logo title</title><url>https://example.com/logo.png</url></image>
                <item>
                  <title><![CDATA[Parliament passes &amp; amends the bill]]></title>
                  <link>http://example.com/a/1?utm_source=rss&amp;id=7&amp;fbclid=abc</link>
                  <guid isPermaLink="false">g1</guid>
                  <dc:creator>Jane Doe</dc:creator>
                  <pubDate>Thu, 24 Dec 2026 10:38:10 +0000</pubDate>
                  <description><![CDATA[<p>The vote was <b>close</b>.&nbsp;Read more</p><img src="https://example.com/x.jpg">]]></description>
                  <media:thumbnail url="https://ichef.bbci.co.uk/ace/standard/240/cpsprodpb/abc/live/pic.jpg" width="240"/>
                  <media:content url="https://example.com/big.jpg" medium="image" width="1000"/>
                </item>
                <item>
                  <title>Second</title>
                  <link>https://example.com/a/2</link>
                </item>
              </channel>
            </rss>""",
        )
        assertEquals("Example News", feed.title)
        assertEquals("https://example.com/", feed.site)
        assertEquals(2, feed.items.size)
        val a = feed.items[0]
        assertEquals("Parliament passes & amends the bill", a.title)
        assertEquals("https://example.com/a/1?id=7", a.link)
        assertEquals(2, a.strippedParams)
        assertEquals("Jane Doe", a.author)
        assertEquals(1798108690000L, a.published)
        assertEquals("https://example.com/big.jpg", a.image)
        assertTrue(a.summary.startsWith("The vote was close."))
        assertTrue("html must be stripped: ${a.summary}", !a.summary.contains("<"))
        // The second item has no date and no image.
        assertNull(feed.items[1].published)
        assertNull(feed.items[1].image)
    }

    @Test
    fun bbcThumbnailIsUpscaled() {
        val feed = parse(
            """<rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/"><channel><title>BBC</title>
            <item><title>T</title><link>https://bbc.co.uk/n/1</link>
            <media:thumbnail width="240" height="135" url="https://ichef.bbci.co.uk/ace/standard/240/cpsprodpb/abc/live/pic.jpg"/>
            </item></channel></rss>""",
        )
        assertEquals("https://ichef.bbci.co.uk/ace/standard/800/cpsprodpb/abc/live/pic.jpg", feed.items[0].image)
    }

    @Test
    fun atomFeed() {
        val feed = parse(
            """<?xml version="1.0" encoding="utf-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <title>Atom Blog</title>
              <link rel="self" href="https://blog.example/feed.xml"/>
              <link rel="alternate" href="https://blog.example/"/>
              <entry>
                <title type="html">Hello &lt;em&gt;world&lt;/em&gt;</title>
                <link rel="replies" href="https://blog.example/p/1#comments"/>
                <link rel="alternate" href="https://blog.example/p/1"/>
                <id>tag:blog.example,2026:1</id>
                <published>2026-12-24T10:25:20.331Z</published>
                <updated>2026-12-25T00:00:00Z</updated>
                <author><name>Ann Author</name><uri>https://blog.example/ann</uri></author>
                <summary>Short text</summary>
                <content type="html">&lt;p&gt;Body &lt;img src="https://blog.example/i.png"&gt;&lt;/p&gt;</content>
              </entry>
            </feed>""",
        )
        assertEquals("Atom Blog", feed.title)
        assertEquals("https://blog.example/", feed.site)
        val e = feed.items.single()
        assertEquals("https://blog.example/p/1", e.link)
        assertEquals("Ann Author", e.author)
        assertEquals(1798107920331L, e.published)
        assertEquals("Short text", e.summary)
        assertEquals("https://blog.example/i.png", e.image)
        assertNotNull(e.content)
    }

    @Test
    fun rdfFeedAndBrokenEntities() {
        val feed = parse(
            """<?xml version="1.0"?>
            <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#" xmlns="http://purl.org/rss/1.0/" xmlns:dc="http://purl.org/dc/elements/1.1/">
              <channel><title>RDF Source</title><link>https://rdf.example/</link></channel>
              <item><title>One&nbsp;two</title><link>https://rdf.example/1</link><dc:date>2026-12-24T03:06:33+00:00</dc:date><description>Fish &amp; chips</description></item>
            </rdf:RDF>""",
        )
        assertEquals("RDF Source", feed.title)
        val i = feed.items.single()
        assertEquals(1798081593000L, i.published)
        assertEquals("Fish & chips", i.summary)
    }

    @Test
    fun capsItemCountAndSkipsItemsWithoutLink() {
        val items = (1..100).joinToString("") { "<item><title>T$it</title><link>https://x.example/$it</link></item>" } +
            "<item><title>No link</title></item>"
        val feed = parse("<rss version=\"2.0\"><channel><title>Big</title>$items</channel></rss>")
        assertEquals(FeedParser.MAX_ITEMS, feed.items.size)
    }
}
