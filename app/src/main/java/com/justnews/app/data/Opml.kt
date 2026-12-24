package com.justnews.app.data

import org.xmlpull.v1.XmlPullParser

/** Import and export of source lists (OPML 2.0), so people can move between readers without lock-in. */
object Opml {
    data class Entry(val title: String, val url: String, val category: String?)

    fun parse(p: XmlPullParser): List<Entry> {
        val out = ArrayList<Entry>()
        val folders = ArrayList<String?>() // one slot per open <outline>: its name if it is a folder, else null
        while (true) {
            val ev = p.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            when (ev) {
                XmlPullParser.START_TAG -> if (p.name.equals("outline", true)) {
                    val xml = p.getAttributeValue(null, "xmlUrl") ?: p.getAttributeValue(null, "xmlurl")
                    val text = (p.getAttributeValue(null, "title") ?: p.getAttributeValue(null, "text")).orEmpty().trim()
                    if (xml != null && xml.isNotBlank()) {
                        val cat = folders.lastOrNull { it != null }
                        out += Entry(text.ifBlank { TextUtil.host(xml) }, xml.trim(), cat)
                        folders += null
                    } else {
                        folders += text.ifBlank { null }
                    }
                }
                XmlPullParser.END_TAG -> if (p.name.equals("outline", true) && folders.isNotEmpty()) {
                    folders.removeAt(folders.lastIndex)
                }
            }
        }
        return out
    }

    fun write(feeds: List<Feed>): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<opml version=\"2.0\">\n  <head><title>Just News sources</title></head>\n  <body>\n")
        for ((cat, list) in feeds.groupBy { it.category }) {
            sb.append("    <outline text=\"").append(esc(cat)).append("\" title=\"").append(esc(cat)).append("\">\n")
            for (f in list) {
                sb.append("      <outline type=\"rss\" text=\"").append(esc(f.title)).append("\" title=\"").append(esc(f.title))
                    .append("\" xmlUrl=\"").append(esc(f.url)).append('"')
                if (!f.site.isNullOrBlank()) sb.append(" htmlUrl=\"").append(esc(f.site)).append('"')
                sb.append("/>\n")
            }
            sb.append("    </outline>\n")
        }
        sb.append("  </body>\n</opml>\n")
        return sb.toString()
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}
