package com.justnews.app.data

import com.justnews.app.update.Updates
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesLogoTest {
    @Test
    fun readsGitHubRelease() {
        val json = JSONObject(
            """{"tag_name":"v1.0.30","html_url":"https://github.com/abdulw2840/justnews/releases/tag/v1.0.30","body":"- Faster refresh","published_at":"2026-12-24T10:00:00Z",
               "assets":[{"name":"notes.txt","browser_download_url":"https://github.com/x/notes.txt","size":10},
                         {"name":"justnews-v1.0.30.apk","browser_download_url":"https://github.com/abdulw2840/justnews/releases/download/v1.0.30/justnews-v1.0.30.apk","size":3000000}]}""",
        )
        val r = Updates.parse(json)!!
        assertEquals("1.0.30", r.version)
        assertEquals(3_000_000L, r.apkSize)
        assertTrue(r.apkUrl!!.endsWith("justnews-v1.0.30.apk"))
        assertNull(Updates.parse(JSONObject("""{"tag_name":"latest"}""")))
    }

    @Test
    fun comparesVersions() {
        assertTrue(Updates.isNewer("1.0.30", "1.0.29"))
        assertTrue(Updates.isNewer("1.1.0", "1.0.99"))
        assertFalse(Updates.isNewer("1.0.29", "1.0.29"))
        assertFalse(Updates.isNewer("1.0.9", "1.0.12"))
    }

    @Test
    fun notesBecomeLines() {
        val lines = Updates.noteLines("## New\n- **Widget** with [headlines](https://x)\nPlain line")
        assertEquals(Updates.NoteLine("New", Updates.NoteLine.Kind.HEADING), lines[0])
        assertEquals(Updates.NoteLine("Widget with headlines", Updates.NoteLine.Kind.BULLET), lines[1])
    }

    @Test
    fun picksTheBestLogo() {
        val html = """<head><link rel="icon" href="/favicon-16.png" sizes="16x16"><link rel="icon" href="/logo.svg">
            <link rel="apple-touch-icon" href="/touch-180.png" sizes="180x180"><link rel="icon" href="/fav-96.png" sizes="96x96"></head>"""
        val c = LogoFinder.candidates(html, "https://news.example/", "https://news.example")
        assertEquals("https://news.example/touch-180.png", c[0])
        assertEquals("https://news.example/fav-96.png", c[1])
        assertTrue(c.none { it.endsWith(".svg") })
        assertEquals("https://news.example/favicon.ico", c.last())
        assertTrue(LogoFinder.isFeedHost("feeds.bbci.co.uk"))
        assertFalse(LogoFinder.isFeedHost("www.bbc.co.uk"))
        assertTrue(LogoFinder.isPicture(byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte()) + ByteArray(80), null))
        assertFalse(LogoFinder.isPicture("<html>not an image</html>".toByteArray() + ByteArray(80), "text/html"))
    }
}
