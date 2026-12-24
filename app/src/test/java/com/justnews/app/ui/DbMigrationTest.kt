package com.justnews.app.ui

import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.justnews.app.JustNewsApp
import com.justnews.app.data.Db
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** An install of database version 1 must open cleanly after the update, keep its stories and gain everything new. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DbMigrationTest {
    @Test
    fun upgradesVersionOneDatabase() {
        val app = ApplicationProvider.getApplicationContext<JustNewsApp>()
        val file = app.getDatabasePath("justnews.db").apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE feeds(id INTEGER PRIMARY KEY AUTOINCREMENT, url TEXT NOT NULL UNIQUE, title TEXT NOT NULL, site TEXT, category TEXT NOT NULL, enabled INTEGER NOT NULL DEFAULT 1, builtin INTEGER NOT NULL DEFAULT 0, etag TEXT, modified TEXT, last_fetch INTEGER NOT NULL DEFAULT 0, last_error TEXT, position INTEGER NOT NULL DEFAULT 0)")
            db.execSQL("CREATE TABLE articles(id INTEGER PRIMARY KEY, feed_id INTEGER NOT NULL REFERENCES feeds(id) ON DELETE CASCADE, title TEXT NOT NULL, summary TEXT NOT NULL DEFAULT '', content TEXT, full INTEGER NOT NULL DEFAULT 0, image TEXT, link TEXT NOT NULL, author TEXT, published INTEGER NOT NULL, fetched INTEGER NOT NULL, read INTEGER NOT NULL DEFAULT 0, saved INTEGER NOT NULL DEFAULT 0)")
            db.execSQL("INSERT INTO feeds(url, title, category) VALUES ('https://old.example/feed', 'Old Source', 'World')")
            db.execSQL("INSERT INTO articles(id, feed_id, title, link, published, fetched, saved) VALUES (42, 1, 'Kept story', 'https://old.example/1', 1000, 1000, 1)")
            db.version = 1
        }

        val db = Db(app)
        val feeds = db.feeds()
        assertTrue("old source kept", feeds.any { it.title == "Old Source" })
        assertEquals(8, feeds.count { it.category == "Geopolitics" && it.enabled })
        assertEquals(listOf(42L to "https://old.example/1"), db.storiesWithoutPicture(10))
        db.setFoundImage(42, "https://old.example/pic.jpg")
        assertTrue(db.storiesWithoutPicture(10).isEmpty())
        assertEquals("https://old.example/pic.jpg", db.article(42)?.image)
        // Version 3: logos.
        val old = feeds.first { it.title == "Old Source" }
        assertTrue(db.feedsWithoutLogo().any { it.first == old.id && it.third == "https://old.example/1" })
        db.setFeedIcon(old.id, "https://old.example/apple-touch-icon.png")
        assertEquals("https://old.example/apple-touch-icon.png", db.article(42)?.logo)
        assertTrue(db.feedsWithoutLogo().none { it.first == old.id })
        // The widget's category choice.
        assertEquals(1, db.articles(com.justnews.app.data.ArticleFilter(categories = setOf("World", "Tech")), 10).size)
        assertEquals(0, db.articles(com.justnews.app.data.ArticleFilter(categories = setOf("Tech")), 10).size)
        // Country news: nothing on by default, one country at a time.
        assertEquals(0, db.feeds().count { it.category == "India" })
        db.switchCountry(null, "Pakistan")
        assertEquals(4, db.feeds().count { it.category == "Pakistan" && it.enabled })
        db.switchCountry("Pakistan", "India")
        assertEquals(0, db.feeds().count { it.category == "Pakistan" })
        assertEquals(12, db.feeds().count { it.category == "India" && it.enabled })
        db.switchCountry("India", null)
        assertEquals(0, db.feeds().count { it.category == "India" })
        db.close()
    }
}
