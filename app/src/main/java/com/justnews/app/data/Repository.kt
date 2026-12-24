package com.justnews.app.data

import android.content.Context
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Everything the screens need from the data side: reading lists, changing them, and the refresh engine.
 * Refreshing downloads all sources in parallel, only transfers what changed (ETag / Last-Modified), and
 * publishes stories source by source, so the first headlines show up within a second.
 */
class Repository(
    private val context: Context,
    val db: Db,
    val settings: SettingsStore,
) {
    private val _progress = MutableStateFlow(RefreshProgress())
    val progress: StateFlow<RefreshProgress> = _progress.asStateFlow()
    private val refreshLock = Mutex()
    private val pictureLock = Mutex()
    private val logoLock = Mutex()

    /** Throttled change signal: at most one re-read every 250 ms, even while 70 sources are being stored. */
    private fun changeTicks(): Flow<Unit> = flow {
        emit(Unit)
        db.changes.collect {
            emit(Unit)
            delay(250)
        }
    }

    fun articles(filter: Flow<ArticleFilter>, limit: Int = 800): Flow<List<Article>> =
        filter.flatMapLatest { f -> changeTicks().map { db.articles(f, limit) } }.flowOn(Dispatchers.IO)

    fun feeds(): Flow<List<Feed>> = changeTicks().map { db.feeds() }.flowOn(Dispatchers.IO)

    fun count(filter: Flow<ArticleFilter>): Flow<Int> =
        filter.flatMapLatest { f -> changeTicks().map { db.count(f) } }.flowOn(Dispatchers.IO)

    // ---- refresh ------------------------------------------------------------------------------------------

    suspend fun refreshAll(): RefreshResult? {
        if (!refreshLock.tryLock()) return null
        try {
            val feeds = withContext(Dispatchers.IO) { db.enabledFeedRefs() }
            val s = settings.current()
            val now = System.currentTimeMillis()
            val cutoff = if (s.retentionDays > 0) now - s.retentionDays * DAY else 0L
            _progress.value = RefreshProgress(running = true, done = 0, total = feeds.size, startedAt = now)
            val done = AtomicInteger()
            val added = AtomicInteger()
            val failed = AtomicInteger()
            val stripped = AtomicInteger()
            val gate = Semaphore(MAX_PARALLEL)
            coroutineScope {
                feeds.map { feed ->
                    launch(Dispatchers.IO) {
                        gate.withPermit {
                            val r = refreshOne(feed, cutoff)
                            added.addAndGet(r.added)
                            stripped.addAndGet(r.stripped)
                            if (r.failed) failed.incrementAndGet()
                        }
                        val d = done.incrementAndGet()
                        _progress.value = _progress.value.copy(done = d)
                    }
                }.joinAll()
            }
            withContext(Dispatchers.IO) { db.prune(cutoff) }
            settings.update { it.copy(lastRefresh = System.currentTimeMillis(), strippedTotal = it.strippedTotal + stripped.get()) }
            com.justnews.app.widget.Widgets.updateAll(context)
            return RefreshResult(added.get(), failed.get(), feeds.size)
        } finally {
            _progress.value = RefreshProgress()
            refreshLock.unlock()
        }
    }

    private class One(val added: Int, val stripped: Int, val failed: Boolean)

    /** Downloads one source and stores its new stories. Never throws (except cancellation). */
    private suspend fun refreshOne(feed: FeedRef, cutoff: Long): One {
        val now = System.currentTimeMillis()
        return try {
            val res = Net.get(feed.url, feed.etag, feed.modified)
            when {
                res.code == 304 -> {
                    db.touchFeed(feed.id, now)
                    One(0, 0, false)
                }
                res.code in 200..299 && res.bytes != null -> {
                    if (!FeedReader.looksLikeFeed(res.bytes)) throw FeedReader.NotAFeed()
                    val parsed = FeedReader.parse(res.bytes)
                    val added = db.insertArticles(feed.id, parsed.items, now, cutoff)
                    db.saveFeedResult(feed.id, parsed.title, parsed.site, res.etag, res.modified, now)
                    if (added > 0) db.notifyChanged()
                    // Tracking parameters removed from links of stories that were really added.
                    val stripped = if (added > 0) parsed.items.sumOf { it.strippedParams } else 0
                    One(added, stripped, false)
                }
                else -> {
                    db.setFeedError(feed.id, "Server answered ${res.code}", now)
                    One(0, 0, true)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            db.setFeedError(feed.id, shortError(e), now)
            One(0, 0, true)
        }
    }

    suspend fun refreshFeedNow(id: Long): Int = withContext(Dispatchers.IO) {
        val ref = db.feedRef(id) ?: return@withContext 0
        val s = settings.current()
        val cutoff = if (s.retentionDays > 0) System.currentTimeMillis() - s.retentionDays * DAY else 0L
        val r = refreshOne(ref, cutoff)
        db.notifyChanged()
        r.added
    }

    private fun shortError(e: Exception): String = when (e) {
        is java.net.UnknownHostException -> "Can't reach the server"
        is java.net.SocketTimeoutException -> "Took too long to answer"
        is javax.net.ssl.SSLException -> "Secure connection failed"
        is java.net.UnknownServiceException -> "Needs a secure (https) address"
        is FeedReader.NotAFeed -> "This address is not a feed"
        is org.xmlpull.v1.XmlPullParserException -> "The feed could not be read"
        is java.io.IOException -> "Connection problem"
        else -> "Something went wrong"
    }

    // ---- pictures for stories whose feed has none ---------------------------------------------------------

    /**
     * Reads the top of each picture-less story's page and keeps the preview picture it declares. Runs only when
     * the user wants pictures on this connection. Returns how many pictures were found.
     */
    suspend fun findMissingPictures(): Int {
        val s = settings.current()
        if (!s.findPictures || s.images == ImagesMode.NEVER) return 0
        if (s.images == ImagesMode.WIFI && isMetered()) return 0
        if (!pictureLock.tryLock()) return 0
        try {
            val todo = withContext(Dispatchers.IO) { db.storiesWithoutPicture(MAX_PICTURE_LOOKUPS) }
            if (todo.isEmpty()) return 0
            val found = AtomicInteger()
            val gate = Semaphore(6)
            coroutineScope {
                todo.map { (id, link) ->
                    launch(Dispatchers.IO) {
                        gate.withPermit {
                            try {
                                val image = Net.pageTop(link)?.let { ImageFinder.find(it, link) }
                                db.setFoundImage(id, image)
                                if (image != null) {
                                    found.incrementAndGet()
                                    db.notifyChanged()
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: java.net.UnknownHostException) {
                                // Offline: try again next time.
                            } catch (e: java.net.ConnectException) {
                                // Offline: try again next time.
                            } catch (_: Exception) {
                                db.setFoundImage(id, null)
                            }
                        }
                    }
                }.joinAll()
            }
            if (found.get() > 0) com.justnews.app.widget.Widgets.updateAll(context)
            return found.get()
        } finally {
            pictureLock.unlock()
        }
    }

    /** Finds each active source's logo once: from its home page, else the usual touch icon or favicon. */
    suspend fun findMissingLogos(): Int {
        val s = settings.current()
        if (s.images == ImagesMode.NEVER) return 0
        if (s.images == ImagesMode.WIFI && isMetered()) return 0
        if (!logoLock.tryLock()) return 0
        try {
            val todo = withContext(Dispatchers.IO) { db.feedsWithoutLogo() }
            if (todo.isEmpty()) return 0
            val found = AtomicInteger()
            val gate = Semaphore(6)
            coroutineScope {
                todo.map { (id, site, storyLink) ->
                    launch(Dispatchers.IO) {
                        gate.withPermit {
                            try {
                                val logo = logoFor(site, storyLink)
                                db.setFeedIcon(id, logo)
                                if (logo != null) found.incrementAndGet()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: java.net.UnknownHostException) {
                                // Offline: try again next time.
                            } catch (_: Exception) {
                                db.setFeedIcon(id, null)
                            }
                        }
                    }
                }.joinAll()
            }
            if (found.get() > 0) db.notifyChanged()
            return found.get()
        } finally {
            logoLock.unlock()
        }
    }

    private suspend fun logoFor(site: String?, storyLink: String): String? {
        val origins = listOfNotNull(site, storyLink).mapNotNull { originOf(it) }
            .filterNot { LogoFinder.isFeedHost(TextUtil.host(it)) }
            .distinct()
        for (origin in origins) {
            val home = try {
                Net.pageTop("$origin/", maxBytes = 512 * 1024, wholeHead = true)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            for (candidate in LogoFinder.candidates(home, "$origin/", origin).take(6)) {
                val file = Net.small(candidate) ?: continue
                if (LogoFinder.isPicture(file.first, file.second)) return candidate
            }
        }
        return null
    }

    private fun originOf(url: String): String? = try {
        val host = java.net.URI(url.trim().replaceFirst("http://", "https://")).host
        if (host.isNullOrBlank()) null else "https://$host"
    } catch (_: Exception) {
        null
    }

    private fun isMetered(): Boolean {
        val cm = context.getSystemService(android.net.ConnectivityManager::class.java)
        return cm?.isActiveNetworkMetered ?: false
    }

    // ---- reading ----------------------------------------------------------------------------------------

    sealed interface Body {
        data class Ready(val blocks: List<Block>, val full: Boolean, val image: String?, val byline: String?) : Body
        data object Failed : Body
    }

    /** The text of a story: stored copy first, otherwise the feed's own content, optionally the full web page. */
    suspend fun storedBody(article: Article): Body.Ready? = withContext(Dispatchers.Default) {
        val (html, full) = withContext(Dispatchers.IO) { db.content(article.id) }
        if (html.isNullOrBlank()) return@withContext null
        val blocks = Reader.fromFragment(html, article.link)
        if (blocks.isEmpty()) null else Body.Ready(blocks, full, null, null)
    }

    /** Downloads the article page, keeps only its story, stores it for offline reading. */
    suspend fun fetchFull(article: Article): Body = withContext(Dispatchers.IO) {
        try {
            val res = Net.get(article.link, accept = "text/html,application/xhtml+xml;q=0.9,*/*;q=0.5", maxBytes = Net.MAX_PAGE_BYTES)
            val bytes = res.bytes
            if (res.code !in 200..299 || bytes == null) return@withContext Body.Failed
            val page = withContext(Dispatchers.Default) { Reader.fromPage(String(bytes, charsetOf(res.contentType, bytes)), res.finalUrl) }
            if (page.blocks.sumOf { blockLength(it) } < 300) return@withContext Body.Failed
            db.saveFullContent(article.id, page.html, page.image)
            Body.Ready(page.blocks, true, page.image, page.byline)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Body.Failed
        }
    }

    private fun blockLength(b: Block): Int = when (b) {
        is Block.Para -> b.spans.sumOf { it.text.length }
        is Block.Heading -> 0
        is Block.Quote -> b.spans.sumOf { it.text.length }
        is Block.Bullet -> b.spans.sumOf { it.text.length }
        else -> 0
    }

    private fun charsetOf(contentType: String?, bytes: ByteArray): java.nio.charset.Charset {
        val fromHeader = contentType?.substringAfter("charset=", "")?.substringBefore(';')?.trim()?.trim('"')
        if (!fromHeader.isNullOrBlank()) runCatching { return java.nio.charset.Charset.forName(fromHeader) }
        val head = String(bytes, 0, minOf(bytes.size, 2048), Charsets.ISO_8859_1)
        val meta = Regex("(?i)charset\\s*=\\s*[\"']?([A-Za-z0-9_\\-]+)").find(head)?.groupValues?.get(1)
        if (meta != null) runCatching { return java.nio.charset.Charset.forName(meta) }
        return Charsets.UTF_8
    }

    // ---- actions ------------------------------------------------------------------------------------------

    suspend fun setRead(ids: Collection<Long>, read: Boolean) = withContext(Dispatchers.IO) { db.setRead(ids, read) }
    suspend fun setSaved(id: Long, saved: Boolean) = withContext(Dispatchers.IO) { db.setSaved(id, saved) }
    suspend fun markAllRead(filter: ArticleFilter): Int = withContext(Dispatchers.IO) { db.markAllRead(filter) }
    suspend fun article(id: Long): Article? = withContext(Dispatchers.IO) { db.article(id) }

    suspend fun addFeed(found: FoundFeed, title: String, category: String): Long = withContext(Dispatchers.IO) {
        val id = db.addFeed(found.url, title.ifBlank { found.title }, found.site, category)
        if (id != -1L) {
            // The preview already downloaded the stories: store them right away, no second request.
            val s = settings.current()
            val now = System.currentTimeMillis()
            val cutoff = if (s.retentionDays > 0) now - s.retentionDays * DAY else 0L
            db.insertArticles(id, found.items, now, cutoff)
            db.notifyChanged()
        }
        id
    }

    suspend fun addPreset(p: Preset): Long = withContext(Dispatchers.IO) {
        val id = db.addFeed(p.url, p.title, null, p.category, enabled = true, builtin = true)
        if (id != -1L) refreshFeedNow(id)
        id
    }

    suspend fun importOpml(bytes: ByteArray): Int = withContext(Dispatchers.IO) {
        val parser = android.util.Xml.newPullParser()
        parser.setInput(java.io.ByteArrayInputStream(bytes), null)
        val entries = Opml.parse(parser)
        var n = 0
        for (e in entries) {
            val url = Discovery.normalize(e.url) ?: continue
            if (db.addFeed(url, e.title, null, e.category ?: "Imported") != -1L) n++
        }
        n
    }

    suspend fun exportOpml(): String = withContext(Dispatchers.IO) { Opml.write(db.feeds()) }

    companion object {
        const val DAY = 24L * 3600 * 1000
        const val MAX_PARALLEL = 14
        const val MAX_PICTURE_LOOKUPS = 200
    }
}
