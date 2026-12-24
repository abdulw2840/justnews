package com.justnews.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow

/** What the refresh engine needs to know about a source. */
class FeedRef(val id: Long, val url: String, val title: String, val site: String?, val etag: String?, val modified: String?)

/** Everything the app stores lives in this one on-device SQLite file. */
class Db(context: Context) : SQLiteOpenHelper(context.applicationContext, "justnews.db", null, 4) {

    /** Ping whenever stored data changed; lists listen to it and re-read. */
    val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    fun notifyChanged() {
        changes.tryEmit(Unit)
    }

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE feeds(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                url TEXT NOT NULL UNIQUE,
                title TEXT NOT NULL,
                site TEXT,
                category TEXT NOT NULL,
                enabled INTEGER NOT NULL DEFAULT 1,
                builtin INTEGER NOT NULL DEFAULT 0,
                etag TEXT,
                modified TEXT,
                last_fetch INTEGER NOT NULL DEFAULT 0,
                last_error TEXT,
                position INTEGER NOT NULL DEFAULT 0,
                icon TEXT
            )""",
        )
        db.execSQL(
            """CREATE TABLE articles(
                id INTEGER PRIMARY KEY,
                feed_id INTEGER NOT NULL REFERENCES feeds(id) ON DELETE CASCADE,
                title TEXT NOT NULL,
                summary TEXT NOT NULL DEFAULT '',
                content TEXT,
                full INTEGER NOT NULL DEFAULT 0,
                image TEXT,
                link TEXT NOT NULL,
                author TEXT,
                published INTEGER NOT NULL,
                fetched INTEGER NOT NULL,
                read INTEGER NOT NULL DEFAULT 0,
                saved INTEGER NOT NULL DEFAULT 0,
                img_checked INTEGER NOT NULL DEFAULT 0
            )""",
        )
        db.execSQL("CREATE INDEX idx_articles_published ON articles(published DESC)")
        db.execSQL("CREATE INDEX idx_articles_feed ON articles(feed_id, published DESC)")
        db.beginTransaction()
        try {
            DefaultFeeds.all.forEachIndexed { i, p -> if (p.enabled) insertFeed(db, p.url, p.title, null, p.category, true, true, i) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Removes the bundled sources of [category]; stories the user saved stay readable. */
    private fun dropBuiltinCategory(db: SQLiteDatabase, category: String) {
        val args = arrayOf<Any?>(category)
        db.execSQL("DELETE FROM articles WHERE saved = 0 AND feed_id IN (SELECT id FROM feeds WHERE builtin = 1 AND category = ?)", args)
        db.execSQL("UPDATE feeds SET url = 'removed:' || id || ':' || url, enabled = 0, builtin = 0 WHERE builtin = 1 AND category = ? AND id IN (SELECT feed_id FROM articles)", args)
        db.execSQL("DELETE FROM feeds WHERE builtin = 1 AND category = ?", args)
    }

    /** Swaps the bundled sources of one country for another's ([to] null = none). */
    fun switchCountry(from: String?, to: String?) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            if (!from.isNullOrBlank() && from != to) dropBuiltinCategory(db, from)
            if (!to.isNullOrBlank()) {
                DefaultFeeds.all.forEachIndexed { i, p -> if (p.category == to) insertFeed(db, p.url, p.title, null, p.category, true, true, i) }
                db.execSQL("UPDATE feeds SET enabled = 1 WHERE builtin = 1 AND category = ?", arrayOf<Any?>(to))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        notifyChanged()
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            // 2: remember which stories were already searched for a picture; new Geopolitics category.
            db.execSQL("ALTER TABLE articles ADD COLUMN img_checked INTEGER NOT NULL DEFAULT 0")
            DefaultFeeds.all.forEachIndexed { i, p ->
                if (p.enabled && p.category == "Geopolitics") insertFeed(db, p.url, p.title, null, p.category, true, true, i)
            }
        }
        if (oldVersion < 3) {
            // 3: each source's logo (NULL = not looked up yet, '' = none found).
            db.execSQL("ALTER TABLE feeds ADD COLUMN icon TEXT")
        }
        if (oldVersion < 4) {
            // 4: country sources are opt-in; the bundled India sources are no longer on for everyone.
            dropBuiltinCategory(db, "India")
        }
    }

    private fun insertFeed(db: SQLiteDatabase, url: String, title: String, site: String?, category: String, enabled: Boolean, builtin: Boolean, position: Int): Long {
        val v = ContentValues().apply {
            put("url", url)
            put("title", title)
            put("site", site)
            put("category", category)
            put("enabled", if (enabled) 1 else 0)
            put("builtin", if (builtin) 1 else 0)
            put("position", position)
        }
        return db.insertWithOnConflict("feeds", null, v, SQLiteDatabase.CONFLICT_IGNORE)
    }

    // ---- sources --------------------------------------------------------------------------------------------

    fun feeds(): List<Feed> {
        val out = ArrayList<Feed>()
        readableDatabase.rawQuery(
            """SELECT f.id, f.url, f.title, f.site, f.category, f.enabled, f.builtin, f.last_fetch, f.last_error,
                (SELECT COUNT(*) FROM articles a WHERE a.feed_id = f.id),
                (SELECT COUNT(*) FROM articles a WHERE a.feed_id = f.id AND a.read = 0),
                f.icon
               FROM feeds f WHERE f.url NOT LIKE 'removed:%' ORDER BY f.position, f.title COLLATE NOCASE""",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                out += Feed(
                    id = c.getLong(0), url = c.getString(1), title = c.getString(2), site = c.getStringOrNull(3),
                    category = c.getString(4), enabled = c.getInt(5) == 1, builtin = c.getInt(6) == 1,
                    lastFetch = c.getLong(7), lastError = c.getStringOrNull(8), total = c.getInt(9), unread = c.getInt(10),
                    icon = c.getStringOrNull(11)?.takeIf { it.isNotEmpty() },
                )
            }
        }
        return out
    }

    fun enabledFeedRefs(): List<FeedRef> {
        val out = ArrayList<FeedRef>()
        readableDatabase.rawQuery("SELECT id, url, title, site, etag, modified FROM feeds WHERE enabled = 1", null).use { c ->
            while (c.moveToNext()) out += FeedRef(c.getLong(0), c.getString(1), c.getString(2), c.getStringOrNull(3), c.getStringOrNull(4), c.getStringOrNull(5))
        }
        return out
    }

    fun feedRef(id: Long): FeedRef? {
        readableDatabase.rawQuery("SELECT id, url, title, site, etag, modified FROM feeds WHERE id = ?", arrayOf(id.toString())).use { c ->
            return if (c.moveToFirst()) FeedRef(c.getLong(0), c.getString(1), c.getString(2), c.getStringOrNull(3), c.getStringOrNull(4), c.getStringOrNull(5)) else null
        }
    }

    /** Adds a source, or returns the id of the one that already has this address. */
    fun addFeed(url: String, title: String, site: String?, category: String, enabled: Boolean = true, builtin: Boolean = false): Long {
        val db = writableDatabase
        val maxPos = db.rawQuery("SELECT COALESCE(MAX(position), 0) FROM feeds", null).use { if (it.moveToFirst()) it.getInt(0) else 0 }
        val id = insertFeed(db, url, title, site, category, enabled, builtin, maxPos + 1)
        notifyChanged()
        if (id != -1L) return id
        db.rawQuery("SELECT id FROM feeds WHERE url = ?", arrayOf(url)).use { c ->
            if (c.moveToFirst()) {
                val existing = c.getLong(0)
                // Adding a source again switches it back on.
                db.execSQL("UPDATE feeds SET enabled = 1 WHERE id = ?", arrayOf<Any?>(existing))
                return existing
            }
        }
        return -1L
    }

    fun updateFeed(id: Long, title: String, category: String, enabled: Boolean) {
        writableDatabase.execSQL("UPDATE feeds SET title = ?, category = ?, enabled = ? WHERE id = ?", arrayOf<Any?>(title, category, if (enabled) 1 else 0, id))
        notifyChanged()
    }

    fun setFeedEnabled(id: Long, enabled: Boolean) {
        writableDatabase.execSQL("UPDATE feeds SET enabled = ? WHERE id = ?", arrayOf<Any?>(if (enabled) 1 else 0, id))
        notifyChanged()
    }

    fun setCategoryEnabled(category: String, enabled: Boolean) {
        writableDatabase.execSQL("UPDATE feeds SET enabled = ? WHERE category = ?", arrayOf<Any?>(if (enabled) 1 else 0, category))
        notifyChanged()
    }

    fun renameCategory(from: String, to: String) {
        writableDatabase.execSQL("UPDATE feeds SET category = ? WHERE category = ?", arrayOf<Any?>(to, from))
        notifyChanged()
    }

    /** Removes the source and its stories. Stories the user saved stay readable under a hidden placeholder. */
    fun deleteFeed(id: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val keep = db.rawQuery("SELECT COUNT(*) FROM articles WHERE feed_id = ? AND saved = 1", arrayOf(id.toString())).use { it.moveToFirst() && it.getInt(0) > 0 }
            if (keep) {
                db.execSQL("DELETE FROM articles WHERE feed_id = ? AND saved = 0", arrayOf<Any?>(id))
                db.execSQL("UPDATE feeds SET url = 'removed:' || id || ':' || url, enabled = 0, builtin = 0 WHERE id = ?", arrayOf<Any?>(id))
            } else {
                db.execSQL("DELETE FROM feeds WHERE id = ?", arrayOf<Any?>(id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        notifyChanged()
    }

    fun restoreDefaultFeeds(): Int {
        val db = writableDatabase
        var added = 0
        db.beginTransaction()
        try {
            DefaultFeeds.all.forEachIndexed { i, p -> if (p.enabled && insertFeed(db, p.url, p.title, null, p.category, true, true, i) != -1L) added++ }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        notifyChanged()
        return added
    }

    fun saveFeedResult(id: Long, title: String?, site: String?, etag: String?, modified: String?, now: Long) {
        val v = ContentValues().apply {
            put("last_fetch", now)
            putNull("last_error")
            put("etag", etag)
            put("modified", modified)
        }
        val db = writableDatabase
        db.update("feeds", v, "id = ?", arrayOf(id.toString()))
        if (!site.isNullOrBlank()) db.execSQL("UPDATE feeds SET site = ? WHERE id = ? AND site IS NULL", arrayOf<Any?>(site, id))
        if (!title.isNullOrBlank()) db.execSQL("UPDATE feeds SET title = ? WHERE id = ? AND title = ''", arrayOf<Any?>(title, id))
    }

    fun touchFeed(id: Long, now: Long) {
        writableDatabase.execSQL("UPDATE feeds SET last_fetch = ?, last_error = NULL WHERE id = ?", arrayOf<Any?>(now, id))
    }

    fun setFeedError(id: Long, message: String, now: Long) {
        writableDatabase.execSQL("UPDATE feeds SET last_fetch = ?, last_error = ? WHERE id = ?", arrayOf<Any?>(now, message, id))
    }

    // ---- stories --------------------------------------------------------------------------------------------

    /** Inserts new stories, ignoring ones we already hold (so read and saved marks survive). Returns how many were new. */
    fun insertArticles(feedId: Long, items: List<ParsedItem>, now: Long, cutoff: Long): Int {
        if (items.isEmpty()) return 0
        val db = writableDatabase
        var added = 0
        db.beginTransaction()
        try {
            val stmt = db.compileStatement(
                "INSERT OR IGNORE INTO articles(id, feed_id, title, summary, content, image, link, author, published, fetched) VALUES (?,?,?,?,?,?,?,?,?,?)",
            )
            items.forEachIndexed { index, it ->
                // Items without a date keep the order of the feed: first item is the newest.
                val published = it.published ?: (now - index * 1000L)
                if (published < cutoff) return@forEachIndexed
                stmt.clearBindings()
                stmt.bindLong(1, LinkCleaner.idFor(it.link))
                stmt.bindLong(2, feedId)
                stmt.bindString(3, it.title)
                stmt.bindString(4, it.summary)
                if (it.content != null) stmt.bindString(5, it.content) else stmt.bindNull(5)
                if (it.image != null) stmt.bindString(6, it.image) else stmt.bindNull(6)
                stmt.bindString(7, it.link)
                if (it.author != null) stmt.bindString(8, it.author) else stmt.bindNull(8)
                stmt.bindLong(9, published)
                stmt.bindLong(10, now)
                if (stmt.executeInsert() != -1L) added++
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return added
    }

    private val listColumns = "a.id, a.feed_id, f.title, f.category, a.title, a.summary, a.image, a.link, a.author, a.published, a.read, a.saved, f.icon"

    private fun readArticle(c: Cursor) = Article(
        id = c.getLong(0), feedId = c.getLong(1), feedTitle = c.getString(2), category = c.getString(3),
        title = c.getString(4), summary = c.getString(5), image = c.getStringOrNull(6), link = c.getString(7),
        author = c.getStringOrNull(8), published = c.getLong(9), read = c.getInt(10) == 1, saved = c.getInt(11) == 1,
        logo = c.getStringOrNull(12)?.takeIf { it.isNotEmpty() },
    )

    private fun like(s: String) = "%" + s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"

    private fun where(f: ArticleFilter, args: MutableList<String>, now: Long): String {
        val sb = StringBuilder(if (f.savedOnly) "a.saved = 1" else "f.enabled = 1")
        f.category?.let {
            sb.append(" AND f.category = ?")
            args += it
        }
        if (f.categories.isNotEmpty()) {
            sb.append(" AND f.category IN (").append(f.categories.joinToString(",") { "?" }).append(")")
            args += f.categories
        }
        if (f.feedIds.isNotEmpty()) sb.append(" AND a.feed_id IN (").append(f.feedIds.joinToString(",")).append(")")
        if (f.range != TimeRange.ANY) {
            sb.append(" AND a.published >= ?")
            args += (now - f.range.millis).toString()
        }
        if (f.unreadOnly) sb.append(" AND a.read = 0")
        if (f.imagesOnly) sb.append(" AND a.image IS NOT NULL")
        for (word in f.query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(6)) {
            sb.append(" AND (a.title LIKE ? ESCAPE '\\' OR a.summary LIKE ? ESCAPE '\\' OR f.title LIKE ? ESCAPE '\\')")
            val l = like(word)
            args += l
            args += l
            args += l
        }
        return sb.toString()
    }

    fun articles(f: ArticleFilter, limit: Int, now: Long = System.currentTimeMillis()): List<Article> {
        val args = ArrayList<String>()
        val w = where(f, args, now)
        val order = if (f.sort == SortOrder.NEWEST) "DESC" else "ASC"
        val sql = "SELECT $listColumns FROM articles a JOIN feeds f ON f.id = a.feed_id WHERE $w ORDER BY a.published $order, a.id LIMIT $limit"
        val out = ArrayList<Article>()
        readableDatabase.rawQuery(sql, args.toTypedArray()).use { c -> while (c.moveToNext()) out += readArticle(c) }
        return out
    }

    fun count(f: ArticleFilter, now: Long = System.currentTimeMillis()): Int {
        val args = ArrayList<String>()
        val w = where(f, args, now)
        readableDatabase.rawQuery("SELECT COUNT(*) FROM articles a JOIN feeds f ON f.id = a.feed_id WHERE $w", args.toTypedArray()).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    fun article(id: Long): Article? {
        readableDatabase.rawQuery("SELECT $listColumns FROM articles a JOIN feeds f ON f.id = a.feed_id WHERE a.id = ?", arrayOf(id.toString())).use { c ->
            return if (c.moveToFirst()) readArticle(c) else null
        }
    }

    /** Stored body of a story: the HTML and whether it is the full article (not only the feed's teaser). */
    fun content(id: Long): Pair<String?, Boolean> {
        readableDatabase.rawQuery("SELECT content, full FROM articles WHERE id = ?", arrayOf(id.toString())).use { c ->
            return if (c.moveToFirst()) c.getStringOrNull(0) to (c.getInt(1) == 1) else null to false
        }
    }

    fun saveFullContent(id: Long, html: String, image: String?) {
        val db = writableDatabase
        db.execSQL("UPDATE articles SET content = ?, full = 1 WHERE id = ?", arrayOf<Any?>(html, id))
        if (!image.isNullOrBlank()) db.execSQL("UPDATE articles SET image = ? WHERE id = ? AND image IS NULL", arrayOf<Any?>(image, id))
        notifyChanged()
    }

    /** Active sources whose logo was not looked up yet, with the address of their newest story. */
    fun feedsWithoutLogo(): List<Triple<Long, String?, String>> {
        val out = ArrayList<Triple<Long, String?, String>>()
        readableDatabase.rawQuery(
            """SELECT f.id, f.site, COALESCE((SELECT a.link FROM articles a WHERE a.feed_id = f.id ORDER BY a.published DESC LIMIT 1), f.url)
               FROM feeds f WHERE f.enabled = 1 AND f.icon IS NULL AND f.url NOT LIKE 'removed:%'""",
            null,
        ).use { c -> while (c.moveToNext()) out += Triple(c.getLong(0), c.getStringOrNull(1), c.getString(2)) }
        return out
    }

    fun setFeedIcon(id: Long, icon: String?) {
        writableDatabase.execSQL("UPDATE feeds SET icon = ? WHERE id = ?", arrayOf<Any?>(icon ?: "", id))
    }

    /** Newest stories of active sources that have no picture and were not searched yet. */
    fun storiesWithoutPicture(limit: Int): List<Pair<Long, String>> {
        val out = ArrayList<Pair<Long, String>>()
        readableDatabase.rawQuery(
            "SELECT a.id, a.link FROM articles a JOIN feeds f ON f.id = a.feed_id WHERE f.enabled = 1 AND a.image IS NULL AND a.img_checked = 0 ORDER BY a.published DESC LIMIT $limit",
            null,
        ).use { c -> while (c.moveToNext()) out += c.getLong(0) to c.getString(1) }
        return out
    }

    /** Stores a found picture (never replacing one the story already has) and marks the story as searched. */
    fun setFoundImage(id: Long, image: String?) {
        writableDatabase.execSQL("UPDATE articles SET image = COALESCE(image, ?), img_checked = 1 WHERE id = ?", arrayOf<Any?>(image, id))
    }

    fun setRead(ids: Collection<Long>, read: Boolean) {
        if (ids.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            ids.chunked(500).forEach { db.execSQL("UPDATE articles SET read = ? WHERE id IN (${it.joinToString(",")})", arrayOf<Any?>(if (read) 1 else 0)) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        notifyChanged()
    }

    fun markAllRead(f: ArticleFilter, now: Long = System.currentTimeMillis()): Int {
        val unread = f.copy(unreadOnly = true)
        val n = count(unread, now)
        if (n == 0) return 0
        val args = ArrayList<String>()
        val w = where(unread, args, now)
        writableDatabase.execSQL("UPDATE articles SET read = 1 WHERE id IN (SELECT a.id FROM articles a JOIN feeds f ON f.id = a.feed_id WHERE $w)", args.toTypedArray())
        notifyChanged()
        return n
    }

    fun setSaved(id: Long, saved: Boolean) {
        writableDatabase.execSQL("UPDATE articles SET saved = ? WHERE id = ?", arrayOf<Any?>(if (saved) 1 else 0, id))
        notifyChanged()
    }

    /** Drops stories older than the cutoff (except saved ones) and keeps the database from growing without bound. */
    fun prune(cutoff: Long, maxUnsaved: Int = 6000) {
        val db = writableDatabase
        if (cutoff > 0) db.execSQL("DELETE FROM articles WHERE saved = 0 AND published < ?", arrayOf<Any?>(cutoff))
        db.execSQL(
            "DELETE FROM articles WHERE saved = 0 AND id NOT IN (SELECT id FROM articles WHERE saved = 0 ORDER BY published DESC LIMIT $maxUnsaved)",
        )
        // Placeholders of removed sources that no longer hold a saved story.
        db.execSQL("DELETE FROM feeds WHERE url LIKE 'removed:%' AND id NOT IN (SELECT DISTINCT feed_id FROM articles)")
        notifyChanged()
    }

    fun clearStories(keepSaved: Boolean) {
        writableDatabase.execSQL(if (keepSaved) "DELETE FROM articles WHERE saved = 0" else "DELETE FROM articles")
        notifyChanged()
    }

    fun clearReadMarks() {
        writableDatabase.execSQL("UPDATE articles SET read = 0")
        notifyChanged()
    }

    fun totalStories(): Int = readableDatabase.rawQuery("SELECT COUNT(*) FROM articles", null).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    fun wipe() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.execSQL("DELETE FROM articles")
            db.execSQL("DELETE FROM feeds")
            DefaultFeeds.all.forEachIndexed { i, p -> if (p.enabled) insertFeed(db, p.url, p.title, null, p.category, true, true, i) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        notifyChanged()
    }
}

private fun Cursor.getStringOrNull(i: Int): String? = if (isNull(i)) null else getString(i)
