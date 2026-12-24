package com.justnews.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UtilsTest {
    @Test
    fun parsesRfc822AndIsoDates() {
        assertEquals(1798108690000L, DateParser.parse("Thu, 24 Dec 2026 10:38:10 +0000"))
        assertEquals(1798108690000L, DateParser.parse("Thu, 24 Dec 2026 10:38:10 GMT"))
        assertEquals(1798108690000L, DateParser.parse("24 Dec 2026 10:38:10 UT"))
        assertEquals(1797600706000L, DateParser.parse("Fri, 18 Dec 2026 19:01:46 +0530"))
        assertEquals(1798144200000L, DateParser.parse("Thu, 24 Dec 2026 15:30:00 EST"))
        assertEquals(1798107920331L, DateParser.parse("2026-12-24T10:25:20.331Z"))
        assertEquals(1798081593000L, DateParser.parse("2026-12-24T03:06:33+00:00"))
        assertEquals(1797600706000L, DateParser.parse("2026-12-18T19:01:46+0530"))
        assertEquals(1798070400000L, DateParser.parse("2026-12-24"))
        assertEquals(1798108690000L, DateParser.parse("2026-12-24 10:38:10"))
        assertNull(DateParser.parse("yesterday-ish"))
        assertNull(DateParser.parse(null))
    }

    @Test
    fun stripsTrackingButKeepsRealParameters() {
        val c = LinkCleaner.clean("http://news.example/a?id=5&utm_source=x&utm_medium=y&fbclid=z&page=2#top")
        assertEquals("https://news.example/a?id=5&page=2#top", c.url)
        assertEquals(3, c.removed)
        assertEquals("https://news.example/a", LinkCleaner.clean("https://news.example/a?utm_campaign=1").url)
        assertEquals("https://n.example/x?v=1", LinkCleaner.clean("https://n.example/x?v=1").url)
        assertEquals("https://n.example/x", LinkCleaner.clean("//n.example/x").url)
    }

    @Test
    fun idsAreStableAndDistinct() {
        assertEquals(LinkCleaner.idFor("https://a.example/1"), LinkCleaner.idFor("https://a.example/1"))
        assertNotEquals(LinkCleaner.idFor("https://a.example/1"), LinkCleaner.idFor("https://a.example/2"))
    }

    @Test
    fun textHelpers() {
        assertEquals("Fish & chips are great", TextUtil.stripHtml("<p>Fish &amp; chips&nbsp;<b>are</b> great</p>"))
        assertEquals("Real news", TextUtil.summary("Real news The post Real news appeared first on Example Blog."))
        assertTrue(TextUtil.truncate("word ".repeat(100), 50).endsWith("…"))
        assertEquals("example.com", TextUtil.host("https://www.example.com/a/b?c=d"))
        val now = 10_000_000_000L
        assertEquals("now", TextUtil.ago(now - 20_000, now))
        assertEquals("5m", TextUtil.ago(now - 5 * 60_000, now))
        assertEquals("3h", TextUtil.ago(now - 3 * 3_600_000, now))
        assertEquals("2d", TextUtil.ago(now - 2 * 86_400_000, now))
    }
}
