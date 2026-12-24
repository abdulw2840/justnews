package com.justnews.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageFinderTest {
    @Test
    fun readsOpenGraphPicture() {
        val html = """<html><head><meta content="/img/story.jpg" property="og:image"><title>x</title></head><body></body></html>"""
        assertEquals("https://news.example/img/story.jpg", ImageFinder.find(html, "https://news.example/a/b"))
    }

    @Test
    fun fallsBackToTwitterCardAndUpgradesToHttps() {
        val html = """<head><meta name="twitter:image" content="http://cdn.example/p.png"></head>"""
        assertEquals("https://cdn.example/p.png", ImageFinder.find(html, "https://site.example/"))
    }

    @Test
    fun skipsLogosAndPlaceholders() {
        val logo = """<head><meta property="og:image" content="https://site.example/static/logo-share.png"></head>"""
        assertNull(ImageFinder.find(logo, "https://site.example/"))
        val both = """<head><meta property="og:image" content="https://site.example/default-og-image.jpg"><meta name="twitter:image" content="https://site.example/photos/real.jpg"></head>"""
        assertEquals("https://site.example/photos/real.jpg", ImageFinder.find(both, "https://site.example/"))
    }

    @Test
    fun knowsWhenTheHeadIsComplete() {
        assertFalse(ImageFinder.headComplete("<html><head><meta property=\"og:ima"))
        assertTrue(ImageFinder.headComplete("<meta property=\"og:image\" content=\"x.jpg\">"))
        assertTrue(ImageFinder.headComplete("<title>t</title></head><body>"))
    }
}
