package com.justnews.app.data

import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.kxml2.io.KXmlParser

class ReaderOpmlTest {
    @Test
    fun fragmentBecomesBlocks() {
        val blocks = Reader.fromFragment(
            """<p>Hello <b>bold</b> and <a href="/more">a link</a>.</p>
               <h2>Heading</h2><ul><li>one</li><li>two</li></ul>
               <blockquote>Quoted words</blockquote>
               <p><img src="https://img.example/a.jpg" width="600"></p>
               <script>alert(1)</script><p>The post X appeared first on Y.</p>""",
            "https://site.example/post/",
        )
        assertTrue(blocks[0] is Block.Para)
        val para = blocks[0] as Block.Para
        assertEquals("Hello bold and a link.", para.spans.joinToString("") { it.text })
        assertTrue(para.spans.any { it.bold && it.text == "bold" })
        assertEquals("https://site.example/more", para.spans.first { it.link != null }.link)
        assertTrue(blocks.any { it is Block.Heading && it.level == 2 })
        assertEquals(2, blocks.count { it is Block.Bullet })
        assertTrue(blocks.any { it is Block.Quote })
        assertEquals("https://img.example/a.jpg", (blocks.first { it is Block.Picture } as Block.Picture).url)
        assertTrue("scripts and the WordPress footer must be dropped", blocks.none { b -> b is Block.Para && b.spans.joinToString("") { it.text }.let { it.contains("alert") || it.startsWith("The post") } })
    }

    @Test
    fun pageExtractionFindsTheStory() {
        val filler = "This is a long paragraph of real article text that should be kept by the extractor. ".repeat(4)
        val html = """<html><head><title>T | Site</title><meta property="og:image" content="/hero.jpg"><meta name="author" content="A. Writer"></head>
            <body><nav><a href="/">Home</a><a href="/x">Menu</a></nav>
            <article><h1>The headline</h1><p>$filler</p><div class="share-bar"><a href="#">Share</a></div><p>$filler</p><p>$filler</p></article>
            <footer><p>Footer text that is not the story</p></footer></body></html>"""
        val page = Reader.fromPage(html, "https://site.example/a/b")
        assertEquals("https://site.example/hero.jpg", page.image)
        assertEquals("A. Writer", page.byline)
        val text = page.blocks.filterIsInstance<Block.Para>().joinToString(" ") { p -> p.spans.joinToString("") { it.text } }
        assertTrue(text.contains("real article text"))
        assertTrue(!text.contains("Footer text"))
        assertTrue(!text.contains("Share"))
        assertTrue(page.html.isNotBlank())
    }

    @Test
    fun opmlRoundTrip() {
        val feeds = listOf(
            Feed(1, "https://a.example/feed", "A & B", "https://a.example", "Tech", true, false, 0, null, 0, 0),
            Feed(2, "https://c.example/rss", "C", null, "World", true, false, 0, null, 0, 0),
        )
        val xml = Opml.write(feeds)
        val p = KXmlParser()
        p.setInput(ByteArrayInputStream(xml.toByteArray()), null)
        val entries = Opml.parse(p)
        assertEquals(2, entries.size)
        assertEquals("A & B", entries[0].title)
        assertEquals("Tech", entries[0].category)
        assertEquals("https://c.example/rss", entries[1].url)
        assertEquals("World", entries[1].category)
    }
}
