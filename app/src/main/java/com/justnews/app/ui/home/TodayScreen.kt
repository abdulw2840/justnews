package com.justnews.app.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material3.AppBarWithSearch
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExpandedFullScreenSearchBar
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import com.justnews.app.R
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.justnews.app.data.Article
import com.justnews.app.data.LayoutMode
import com.justnews.app.data.TextUtil
import com.justnews.app.ui.AppViewModel
import com.justnews.app.ui.Tab
import com.justnews.app.ui.common.EmptyState
import com.justnews.app.ui.common.categoryIcon
import com.justnews.app.ui.common.SourceAvatar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TodayScreen(vm: AppViewModel, bottomPadding: Dp) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val articles by vm.articles.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val images by vm.imagesAllowed.collectAsStateWithLifecycle()
    val feeds by vm.feeds.collectAsStateWithLifecycle()
    val searchResults by vm.searchResults.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var menuFor by remember { mutableStateOf<Article?>(null) }
    var showFilter by remember { mutableStateOf(false) }
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    var showUpdateChoice by remember { mutableStateOf(!com.justnews.app.update.Updates.choiceShown(appContext)) }
    val listState = rememberLazyListState()
    val gridState = rememberLazyStaggeredGridState()

    val act = remember(images, settings.dimRead) {
        CardActions(images, settings.dimRead, open = { vm.open(it) }, menu = { menuFor = it }, save = { vm.toggleSaved(it) })
    }

    // Search: the canonical Material expressive pairing of a collapsed app bar and a full-screen expanded bar.
    val searchScroll = SearchBarDefaults.enterAlwaysSearchBarScrollBehavior()
    val searchState = rememberSearchBarState()
    val searchText = rememberTextFieldState()
    LaunchedEffect(searchText) { snapshotFlow { searchText.text.toString() }.collect { vm.searchQuery.value = it } }
    val inputField = @Composable {
        SearchBarDefaults.InputField(
            textFieldState = searchText,
            searchBarState = searchState,
            onSearch = {},
            placeholder = { Text("Search stories", maxLines = 1) },
            leadingIcon = {
                if (searchState.currentValue == SearchBarValue.Expanded) {
                    IconButton(onClick = { scope.launch { searchState.animateToCollapsed() } }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Close search") }
                } else {
                    Icon(Icons.Rounded.Search, null)
                }
            },
            trailingIcon = {
                if (searchText.text.isNotEmpty()) {
                    IconButton(onClick = { searchText.clearText() }) { Icon(Icons.Rounded.Close, "Clear") }
                }
            },
        )
    }

    // The pull indicator spins until the refresh is done, but never longer than a few seconds: the wavy bar
    // below the categories keeps showing the sources that are still loading.
    val pullState = rememberPullToRefreshState()
    var pulling by remember { mutableStateOf(false) }
    LaunchedEffect(pulling) {
        if (pulling) {
            withTimeoutOrNull(4_500) { vm.busy.first { !it } }
            pulling = false
        }
    }

    LaunchedEffect(filter.category, filter.feedIds) {
        listState.scrollToItem(0)
        gridState.scrollToItem(0)
    }

    Column(Modifier.fillMaxSize().nestedScroll(searchScroll.nestedScrollConnection)) {
        AppBarWithSearch(
            state = searchState,
            inputField = inputField,
            scrollBehavior = searchScroll,
            navigationIcon = { BrandMark(Modifier.padding(start = 8.dp)) },
            actions = {
                IconButton(onClick = { showFilter = true }) {
                    BadgedBox(badge = { if (filter.activeCount > 0) Badge { Text("${filter.activeCount}") } }) {
                        Icon(Icons.Rounded.Tune, "Filters")
                    }
                }
            },
        )
        CategoryRow(categories, filter.category) { vm.setCategory(it) }
        AnimatedVisibility(
            visible = progress.running,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            LinearWavyProgressIndicator(
                progress = { if (progress.total == 0) 0f else progress.done.toFloat() / progress.total },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
            )
        }
        PullToRefreshBox(
            isRefreshing = pulling,
            onRefresh = {
                pulling = true
                vm.refresh()
            },
            state = pullState,
            modifier = Modifier.weight(1f),
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    state = pullState,
                    isRefreshing = pulling,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            },
        ) {
            val list = articles
            val header: @Composable () -> Unit = {
                if (!settings.countryAsked && !list.isNullOrEmpty()) {
                    CountryChoiceCard(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)) { vm.chooseCountry(it) }
                }
                if (showUpdateChoice && !list.isNullOrEmpty()) {
                    com.justnews.app.ui.update.UpdateChoiceCard(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)) { showUpdateChoice = false }
                }
                FeedHeader(
                    category = filter.category,
                    count = list?.size ?: 0,
                    unread = list?.count { !it.read } ?: 0,
                    lastRefresh = settings.lastRefresh,
                    layout = settings.layout,
                    onLayout = { m -> vm.update { it.copy(layout = m) } },
                    onMarkRead = { vm.markAllRead() },
                )
            }
            val padding = PaddingValues(bottom = bottomPadding)
            when {
                list == null -> StateList(header, padding) { LoadingIndicator(Modifier.size(64.dp)) }
                list.isEmpty() -> StateList(header, padding) {
                    val filtering = filter.activeCount > 0 || filter.category != null
                    when {
                        progress.running || busy -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            LoadingIndicator(Modifier.size(64.dp))
                            Text("Gathering today's stories…", style = MaterialTheme.typography.titleMediumEmphasized)
                            if (progress.total > 0) {
                                Text(
                                    "${progress.done} of ${progress.total} sources",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        feeds.none { it.enabled } -> EmptyState(
                            Icons.Rounded.Search, "No active sources", "Switch some sources on to fill your feed.",
                            action = { Button(onClick = { vm.tab.value = Tab.SOURCES }) { Text("Open sources") } },
                        )
                        filtering -> EmptyState(
                            Icons.Rounded.Tune, "Nothing matches", "No stories fit the current filters.",
                            action = { Button(onClick = { vm.resetFilters() }) { Text("Reset filters") } },
                        )
                        else -> EmptyState(
                            Icons.Rounded.Refresh, "No stories yet", "Pull down to check your sources.",
                            action = { Button(onClick = { vm.refresh() }) { Text("Refresh now") } },
                        )
                    }
                }
                else -> FeedList(
                    articles = list,
                    layout = settings.layout,
                    act = act,
                    listState = listState,
                    gridState = gridState,
                    contentPadding = padding,
                    withTop = filter.category == null && !filter.unreadOnly && filter.feedIds.isEmpty() && filter.activeCount == 0,
                    header = header,
                )
            }
        }
    }

    ExpandedFullScreenSearchBar(state = searchState, inputField = inputField) {
        val query = searchText.text.toString()
        val searchAct = remember(act) {
            CardActions(
                act.images, act.dimRead,
                open = { a ->
                    scope.launch { searchState.animateToCollapsed() }
                    vm.open(a)
                },
                menu = act.menu,
                save = act.save,
            )
        }
        when {
            query.isBlank() -> EmptyState(Icons.Rounded.Search, "Search everything", "Find stories by title, summary or source name.")
            searchResults.isEmpty() -> EmptyState(Icons.Rounded.Search, "No matches", "Nothing found for \"$query\".")
            else -> LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(androidx.compose.material3.ListItemDefaults.SegmentedGap),
            ) {
                itemsIndexed(searchResults, key = { _, a -> a.id }) { i, a -> ArticleRow(a, i, searchResults.size, searchAct) }
            }
        }
    }

    if (showFilter) FilterSheet(vm = vm, onDismiss = { showFilter = false })
    menuFor?.let { ArticleActionsSheet(it, vm) { menuFor = null } }
}

/** Scrollable (so pull-to-refresh still works) page that shows the header and one centred state. */
@Composable
private fun StateList(header: @Composable () -> Unit, padding: PaddingValues, content: @Composable () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        item { header() }
        item {
            Box(Modifier.fillParentMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) { content() }
        }
    }
}

/** The app's mark: exactly the launcher icon, "J." on deep ink. */
@Composable
fun BrandMark(modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Box(
        modifier.size(size).clip(CircleShape).background(Brush.verticalGradient(listOf(Color(0xFF1E1C46), Color(0xFF0E0D22)))),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_brand_glyph),
            contentDescription = "Just News",
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun CategoryRow(categories: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "all") { CategoryButton(null, "All", selected == null) { onSelect(null) } }
        items(categories, key = { it }) { c -> CategoryButton(c, c, selected == c) { onSelect(c) } }
    }
}

@Composable
private fun CategoryButton(category: String?, label: String, checked: Boolean, onClick: () -> Unit) {
    ToggleButton(
        checked = checked,
        onCheckedChange = { onClick() },
        icon = { Icon(categoryIcon(category), null, Modifier.size(ToggleButtonDefaults.IconSize)) },
    ) {
        Text(label, maxLines = 1)
    }
}

@Composable
private fun FeedHeader(
    category: String?,
    count: Int,
    unread: Int,
    lastRefresh: Long,
    layout: LayoutMode,
    onLayout: (LayoutMode) -> Unit,
    onMarkRead: () -> Unit,
) {
    val date = remember { SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()) }
    val updated = if (lastRefresh == 0L) "Not updated yet" else TextUtil.ago(lastRefresh).let { if (it == "now") "Updated just now" else "Updated $it ago" }
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp)) {
        Text(date, style = MaterialTheme.typography.labelLargeEmphasized, color = MaterialTheme.colorScheme.primary)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                category ?: "Just News",
                style = MaterialTheme.typography.displaySmallEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        val stats = buildString {
            append(if (count == 1) "1 story" else "$count stories")
            if (unread > 0) append("  ·  $unread unread")
            append("  ·  ").append(updated)
        }
        Text(stats, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            LayoutSwitcher(layout, onLayout)
            Spacer(Modifier.weight(1f))
            FilledTonalIconButton(onClick = onMarkRead, enabled = unread > 0, shapes = IconButtonDefaults.shapes()) {
                Icon(Icons.Rounded.DoneAll, "Mark all as read")
            }
        }
    }
}

@Composable
private fun LayoutSwitcher(selected: LayoutMode, onSelect: (LayoutMode) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        val modes = LayoutMode.entries
        modes.forEachIndexed { i, mode ->
            val shapes = when (i) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = mode == selected,
                onCheckedChange = { onSelect(mode) },
                modifier = Modifier.semantics { role = Role.RadioButton },
                shapes = shapes,
            ) {
                Icon(layoutIcon(mode), mode.label, Modifier.size(ToggleButtonDefaults.IconSize))
            }
        }
    }
}

fun layoutIcon(mode: LayoutMode) = when (mode) {
    LayoutMode.MAGAZINE -> Icons.Rounded.ViewQuilt
    LayoutMode.CARDS -> Icons.Rounded.ViewAgenda
    LayoutMode.GRID -> Icons.Rounded.GridView
    LayoutMode.LIST -> Icons.AutoMirrored.Rounded.ViewList
}

/** Asked once: add news from your country, or skip. Can be changed any time in Settings. */
@Composable
private fun CountryChoiceCard(modifier: Modifier = Modifier, onChoose: (String?) -> Unit) {
    androidx.compose.material3.Card(
        modifier = modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("News from your country?", style = MaterialTheme.typography.titleLargeEmphasized)
            Text(
                "Pick a country to add its news sources. This is optional and stays on your phone. You can change it in Settings.",
                style = MaterialTheme.typography.bodyMedium,
            )
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                com.justnews.app.data.Countries.all.forEach { c ->
                    androidx.compose.material3.SuggestionChip(onClick = { onChoose(c) }, label = { Text(c) })
                }
            }
            androidx.compose.material3.TextButton(onClick = { onChoose(null) }, contentPadding = PaddingValues(0.dp)) { Text("Not now") }
        }
    }
}
