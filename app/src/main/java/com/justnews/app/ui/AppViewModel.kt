package com.justnews.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil3.SingletonImageLoader
import com.justnews.app.JustNewsApp
import com.justnews.app.data.Article
import com.justnews.app.data.ArticleFilter
import com.justnews.app.data.Block
import com.justnews.app.data.Categories
import com.justnews.app.data.DefaultFeeds
import com.justnews.app.data.Discovery
import com.justnews.app.data.Feed
import com.justnews.app.data.FoundFeed
import com.justnews.app.data.NetworkMonitor
import com.justnews.app.data.OpenMode
import com.justnews.app.data.Preset
import com.justnews.app.data.RefreshProgress
import com.justnews.app.data.RefreshResult
import com.justnews.app.data.Repository
import com.justnews.app.data.Scheduler
import com.justnews.app.data.Settings
import com.justnews.app.data.Span
import com.justnews.app.data.ImagesMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

enum class Tab(val label: String) { TODAY("Today"), SOURCES("Sources"), SAVED("Saved"), SETTINGS("Settings") }

sealed interface Route {
    data class Reader(val id: Long) : Route
    data object Privacy : Route
}

sealed interface UiEvent {
    data class Message(val text: String) : UiEvent
    data class OpenUrl(val url: String) : UiEvent
}

data class ReaderUi(
    val article: Article? = null,
    val blocks: List<Block> = emptyList(),
    val image: String? = null,
    val byline: String? = null,
    val loading: Boolean = false,
    val full: Boolean = false,
    val failed: Boolean = false,
)

private fun <T> Flow<T>.asLoading(scope: kotlinx.coroutines.CoroutineScope): StateFlow<T?> =
    map<T, T?> { it }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), null)

fun orderCategories(categories: Collection<String>): List<String> {
    val set = categories.toSet()
    return Categories.defaults.filter { it in set } + set.filter { it !in Categories.defaults }.sorted()
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val ja = app as JustNewsApp
    private val repo: Repository = ja.repo
    private val store = ja.settings

    // ---- settings -----------------------------------------------------------------------------------------
    private val initialSettings: Settings = runBlocking { store.current() }
    val settings: StateFlow<Settings> = store.flow.stateIn(viewModelScope, SharingStarted.Eagerly, initialSettings)

    fun update(transform: (Settings) -> Settings) {
        viewModelScope.launch { store.update(transform) }
    }

    // ---- navigation ---------------------------------------------------------------------------------------
    val tab = MutableStateFlow(Tab.TODAY)
    val stack = MutableStateFlow<List<Route>>(emptyList())
    val pendingAddUrl = MutableStateFlow<String?>(null)
    val addSourceOpen = MutableStateFlow(false)

    fun push(route: Route) {
        stack.update { it + route }
    }

    fun pop() {
        stack.update { if (it.isEmpty()) it else it.dropLast(1) }
    }

    fun requestAddSource(url: String) {
        pendingAddUrl.value = url
        addSourceOpen.value = true
        tab.value = Tab.SOURCES
        stack.value = emptyList()
    }

    // ---- events ------------------------------------------------------------------------------------------
    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    fun say(text: String) {
        _events.tryEmit(UiEvent.Message(text))
    }

    // ---- stories ------------------------------------------------------------------------------------------
    val filter = MutableStateFlow(ArticleFilter())

    val articles: StateFlow<List<Article>?> = combine(repo.articles(filter), settings.map { it.muted }.distinctUntilChanged()) { list, muted ->
        applyMuted(list, muted)
    }.asLoading(viewModelScope)

    val savedArticles: StateFlow<List<Article>?> = repo.articles(flowOf(ArticleFilter(savedOnly = true))).asLoading(viewModelScope)

    val feeds: StateFlow<List<Feed>> = repo.feeds().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Categories that have at least one active source, in a stable order. */
    val categories: StateFlow<List<String>> = feeds.map { list -> orderCategories(list.filter { it.enabled }.map { it.category }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Every category name, including empty ones, for the editors. */
    val allCategories: StateFlow<List<String>> = feeds.map { list -> orderCategories(Categories.defaults + list.map { it.category }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Categories.defaults)

    /** Bundled sources that are not subscribed yet. */
    val discoverable: StateFlow<List<Preset>> = feeds.map { list ->
        val have = list.mapTo(HashSet()) { it.url }
        DefaultFeeds.all.filter { it.url !in have }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun applyMuted(list: List<Article>, muted: Set<String>): List<Article> {
        if (muted.isEmpty()) return list
        return list.filterNot { a -> muted.any { w -> a.title.contains(w, ignoreCase = true) || a.summary.contains(w, ignoreCase = true) } }
    }

    fun setCategory(category: String?) {
        filter.update { it.copy(category = category, feedIds = emptySet()) }
    }

    fun editFilter(transform: (ArticleFilter) -> ArticleFilter) {
        filter.update(transform)
    }

    fun resetFilters() {
        filter.update { ArticleFilter(category = it.category) }
    }

    // ---- search ---------------------------------------------------------------------------------------------
    val searchQuery = MutableStateFlow("")
    val searchResults: StateFlow<List<Article>> = searchQuery.debounce(160).distinctUntilChanged().flatMapLatest { q ->
        if (q.isBlank()) flowOf(emptyList()) else repo.articles(flowOf(ArticleFilter(query = q)), limit = 80)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ---- images and connection --------------------------------------------------------------------------------
    val imagesAllowed: StateFlow<Boolean> = combine(settings.map { it.images }.distinctUntilChanged(), NetworkMonitor.metered(app)) { mode, metered ->
        when (mode) {
            ImagesMode.ALWAYS -> true
            ImagesMode.WIFI -> !metered
            ImagesMode.NEVER -> false
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    // ---- refreshing --------------------------------------------------------------------------------------------
    val progress: StateFlow<RefreshProgress> = repo.progress
    val busy = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            settings.map { it.refreshMinutes to it.wifiOnly }.distinctUntilChanged().collect { (minutes, wifi) ->
                runCatching { Scheduler.apply(getApplication<Application>(), minutes, wifi) }
            }
        }
    }

    fun refresh(userInitiated: Boolean = true) {
        if (busy.value) return
        busy.value = true
        viewModelScope.launch {
            try {
                val r = repo.refreshAll()
                if (userInitiated && r != null) _events.emit(UiEvent.Message(describe(r)))
            } finally {
                busy.value = false
            }
            findPictures()
        }
    }

    /** Fills in pictures for stories whose feed has none (in the background, after a refresh). */
    fun findPictures() {
        viewModelScope.launch {
            runCatching { repo.findMissingPictures() }
            runCatching { repo.findMissingLogos() }
        }
    }

    /** Changes a widget choice and redraws the widget straight away. */
    fun updateWidget(transform: (Settings) -> Settings) {
        viewModelScope.launch {
            store.update(transform)
            com.justnews.app.widget.Widgets.updateAll(getApplication<Application>())
        }
    }

    /** Asks the launcher to place the widget; explains the manual way when it can't. */
    fun pinWidget() {
        viewModelScope.launch {
            val ok = runCatching {
                androidx.glance.appwidget.GlanceAppWidgetManager(getApplication<Application>())
                    .requestPinGlanceAppWidget(com.justnews.app.widget.HeadlinesWidgetReceiver::class.java)
            }.getOrDefault(false)
            if (!ok) say("Your launcher can't add it from here. Long-press the home screen, open Widgets and find Just News.")
        }
    }

    /** Picks the country whose news sources are on (null = none). Also answers the first-start question. */
    fun chooseCountry(country: String?) {
        val old = settings.value.country
        update { it.copy(country = country.orEmpty(), countryAsked = true) }
        if (country.orEmpty() == old) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.db.switchCountry(old, country) }
            if (country != null) {
                say("Added news from $country")
                refresh(userInitiated = false)
            } else if (old.isNotBlank()) {
                say("Removed news from $old")
            }
        }
    }

    /** A tap on a story in the home-screen widget: open exactly that story in the reader. */
    fun openFromWidget(id: Long) {
        viewModelScope.launch {
            val a = repo.article(id) ?: run {
                say("That story is no longer stored")
                return@launch
            }
            repo.setRead(listOf(a.id), true)
            tab.value = Tab.TODAY
            stack.value = emptyList()
            loadReader(a)
            push(Route.Reader(a.id))
        }
    }

    /** Called whenever the app comes to the front. */
    fun onForeground() {
        val s = settings.value
        val stale = System.currentTimeMillis() - s.lastRefresh > 3 * 60_000L
        if (s.lastRefresh == 0L || (s.refreshOnOpen && stale)) refresh(userInitiated = false) else findPictures()
    }

    /** Called by the in-app timer: respects "Wi-Fi only". */
    fun timedRefresh() {
        val cm = getApplication<Application>().getSystemService(android.net.ConnectivityManager::class.java)
        val metered = cm?.isActiveNetworkMetered ?: false
        if (settings.value.wifiOnly && metered) return
        refresh(userInitiated = false)
    }

    private fun describe(r: RefreshResult): String = when {
        r.checked == 0 -> "No active sources. Turn some on under Sources."
        r.failed == r.checked -> "Couldn't reach any source. Check your connection."
        r.newArticles > 0 && r.failed > 0 -> "${r.newArticles} new stories  ·  ${r.failed} sources unavailable"
        r.newArticles > 0 -> if (r.newArticles == 1) "1 new story" else "${r.newArticles} new stories"
        r.failed > 0 -> "You're up to date  ·  ${r.failed} sources unavailable"
        else -> "You're all caught up"
    }

    // ---- actions on stories ----------------------------------------------------------------------------------
    fun open(a: Article) {
        viewModelScope.launch { repo.setRead(listOf(a.id), true) }
        if (settings.value.openIn == OpenMode.BROWSER) {
            _events.tryEmit(UiEvent.OpenUrl(a.link))
            return
        }
        loadReader(a)
        push(Route.Reader(a.id))
    }

    fun toggleSaved(a: Article) {
        viewModelScope.launch { repo.setSaved(a.id, !a.saved) }
        _reader.update {
            val cur = it.article
            if (cur != null && cur.id == a.id) it.copy(article = cur.copy(saved = !a.saved)) else it
        }
    }

    fun toggleRead(a: Article) {
        viewModelScope.launch { repo.setRead(listOf(a.id), !a.read) }
    }

    fun markAllRead() {
        viewModelScope.launch {
            val n = repo.markAllRead(filter.value)
            say(if (n > 0) (if (n == 1) "Marked 1 story as read" else "Marked $n stories as read") else "Nothing unread here")
        }
    }

    fun moreFromSource(a: Article) {
        tab.value = Tab.TODAY
        filter.value = ArticleFilter(category = null, feedIds = setOf(a.feedId))
    }

    fun hideSource(a: Article) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.db.setFeedEnabled(a.feedId, false)
        }
        say("${a.feedTitle} is switched off. Turn it back on under Sources.")
    }

    // ---- reader --------------------------------------------------------------------------------------------------
    private val _reader = MutableStateFlow(ReaderUi())
    val reader: StateFlow<ReaderUi> = _reader
    private var readerJob: Job? = null

    private fun loadReader(a: Article) {
        readerJob?.cancel()
        _reader.value = ReaderUi(article = a, loading = true)
        readerJob = viewModelScope.launch {
            val stored = repo.storedBody(a)
            val auto = settings.value.fullText
            if (stored != null) {
                _reader.value = ReaderUi(article = a, blocks = stored.blocks, full = stored.full, loading = !stored.full && auto)
            } else {
                val teaser = if (a.summary.isNotBlank()) listOf<Block>(Block.Para(listOf(Span(a.summary)))) else emptyList()
                _reader.value = ReaderUi(article = a, blocks = teaser, loading = auto)
            }
            if (_reader.value.full || !auto) {
                _reader.update { it.copy(loading = false) }
                return@launch
            }
            fetchFull(a)
        }
    }

    fun loadFullArticle() {
        val a = _reader.value.article ?: return
        readerJob?.cancel()
        _reader.update { it.copy(loading = true, failed = false) }
        readerJob = viewModelScope.launch { fetchFull(a) }
    }

    private suspend fun fetchFull(a: Article) {
        when (val r = repo.fetchFull(a)) {
            is Repository.Body.Ready -> _reader.update { it.copy(blocks = r.blocks, image = r.image, byline = r.byline, loading = false, full = true, failed = false) }
            Repository.Body.Failed -> _reader.update { it.copy(loading = false, failed = true) }
        }
    }

    // ---- sources ---------------------------------------------------------------------------------------------------
    suspend fun find(input: String): Result<FoundFeed> = Discovery.find(input)

    fun addFound(found: FoundFeed, title: String, category: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repo.addFeed(found, title, category)
            say("Added ${title.ifBlank { found.title }}")
            onDone()
        }
    }

    fun addPreset(p: Preset) {
        viewModelScope.launch {
            repo.addPreset(p)
            say("Added ${p.title}")
        }
    }

    fun setFeedEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { repo.db.setFeedEnabled(id, enabled) }
        if (enabled) viewModelScope.launch { repo.refreshFeedNow(id) }
    }

    fun setCategoryEnabled(category: String, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { repo.db.setCategoryEnabled(category, enabled) }
        if (enabled) refresh(userInitiated = false)
    }

    fun updateFeed(id: Long, title: String, category: String, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { repo.db.updateFeed(id, title, category, enabled) }
    }

    fun deleteFeed(feed: Feed) {
        viewModelScope.launch(Dispatchers.IO) { repo.db.deleteFeed(feed.id) }
        say("Removed ${feed.title}")
    }

    fun retryFeed(id: Long) {
        viewModelScope.launch {
            val n = repo.refreshFeedNow(id)
            say(if (n > 0) "$n new stories" else "Checked, nothing new")
        }
    }

    fun restoreDefaultSources() {
        viewModelScope.launch(Dispatchers.IO) {
            val n = repo.db.restoreDefaultFeeds()
            say(if (n > 0) "Restored $n bundled sources" else "All bundled sources are already there")
        }
    }

    fun importOpml(uri: Uri) {
        viewModelScope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) { getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() } }
                if (bytes == null) {
                    say("Couldn't open that file")
                    return@launch
                }
                val n = repo.importOpml(bytes)
                say(if (n > 0) "Imported $n sources" else "No new sources found in that file")
                if (n > 0) refresh(userInitiated = false)
            } catch (_: Exception) {
                say("That file isn't a valid source list")
            }
        }
    }

    fun exportOpml(uri: Uri) {
        viewModelScope.launch {
            try {
                val text = repo.exportOpml()
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                }
                say("Sources exported")
            } catch (_: Exception) {
                say("Couldn't write the file")
            }
        }
    }

    // ---- data & storage ---------------------------------------------------------------------------------------------
    suspend fun storageInfo(): Pair<Int, Long> = withContext(Dispatchers.IO) {
        val cache = SingletonImageLoader.get(getApplication<Application>()).diskCache?.size ?: 0L
        repo.db.totalStories() to cache
    }

    fun clearImageCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val loader = SingletonImageLoader.get(getApplication<Application>())
            loader.diskCache?.clear()
            loader.memoryCache?.clear()
            say("Picture cache cleared")
        }
    }

    fun clearStories() {
        viewModelScope.launch(Dispatchers.IO) {
            repo.db.clearStories(keepSaved = true)
            say("Stories cleared. Saved ones were kept.")
        }
    }

    fun clearReadMarks() {
        viewModelScope.launch(Dispatchers.IO) {
            repo.db.clearReadMarks()
            say("Everything is unread again")
        }
    }

    fun wipeEverything() {
        viewModelScope.launch(Dispatchers.IO) {
            repo.db.wipe()
            val loader = SingletonImageLoader.get(getApplication<Application>())
            loader.diskCache?.clear()
            loader.memoryCache?.clear()
            store.update { Settings() }
            say("All data deleted")
            withContext(Dispatchers.Main) { refresh(userInitiated = false) }
        }
    }
}
