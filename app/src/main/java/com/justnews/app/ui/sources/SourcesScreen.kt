package com.justnews.app.ui.sources

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.justnews.app.data.Feed
import com.justnews.app.data.Preset
import com.justnews.app.data.TextUtil
import com.justnews.app.ui.AppViewModel
import com.justnews.app.ui.common.listColors
import com.justnews.app.ui.common.ConnectedChoice
import com.justnews.app.ui.common.EmptyState
import com.justnews.app.ui.common.SourceAvatar
import com.justnews.app.ui.common.categoryIcon
import com.justnews.app.ui.orderCategories
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

private enum class SourcesMode { MINE, DISCOVER }

private fun statusLine(f: Feed): String = when {
    f.lastError != null && f.enabled -> f.lastError
    !f.enabled -> "Switched off"
    f.lastFetch == 0L -> "Not checked yet"
    else -> {
        val n = if (f.total == 1) "1 story" else "${f.total} stories"
        val ago = TextUtil.ago(f.lastFetch).let { if (it == "now") "just now" else "$it ago" }
        "$n  ·  checked $ago"
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SourcesScreen(vm: AppViewModel, bottomPadding: Dp) {
    val feeds by vm.feeds.collectAsStateWithLifecycle()
    val discoverable by vm.discoverable.collectAsStateWithLifecycle()
    val addOpen by vm.addSourceOpen.collectAsStateWithLifecycle()
    val pending by vm.pendingAddUrl.collectAsStateWithLifecycle()
    var mode by rememberSaveable { mutableStateOf(SourcesMode.MINE) }
    var editing by remember { mutableStateOf<Feed?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val listState = rememberLazyListState()

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.importOpml(uri) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/x-opml")) { uri -> if (uri != null) vm.exportOpml(uri) }

    val pullState = rememberPullToRefreshState()
    var pulling by remember { mutableStateOf(false) }
    LaunchedEffect(pulling) {
        if (pulling) {
            withTimeoutOrNull(4_500) { vm.busy.first { !it } }
            pulling = false
        }
    }

    val active = feeds.count { it.enabled }
    val grouped = remember(feeds) {
        val byCat = feeds.groupBy { it.category }
        orderCategories(byCat.keys).map { it to byCat.getValue(it) }
    }
    val discoverGrouped = remember(discoverable) {
        val byCat = discoverable.groupBy { it.category }
        orderCategories(byCat.keys).map { it to byCat.getValue(it) }
    }

    Column(Modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection)) {
        LargeFlexibleTopAppBar(
            title = { Text("Sources", style = MaterialTheme.typography.displaySmallEmphasized) },
            subtitle = { Text("$active of ${feeds.size} active") },
            scrollBehavior = scroll,
            actions = {
                Box {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Rounded.MoreVert, "More") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Import from OPML") },
                            leadingIcon = { Icon(Icons.Rounded.FileDownload, null) },
                            onClick = {
                                menuOpen = false
                                importLauncher.launch(arrayOf("*/*"))
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Export as OPML") },
                            leadingIcon = { Icon(Icons.Rounded.FileUpload, null) },
                            onClick = {
                                menuOpen = false
                                exportLauncher.launch("just-news-sources.opml")
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Restore bundled sources") },
                            leadingIcon = { Icon(Icons.Rounded.Restore, null) },
                            onClick = {
                                menuOpen = false
                                vm.restoreDefaultSources()
                            },
                        )
                    }
                }
            },
        )
        PullToRefreshBox(
            isRefreshing = pulling,
            onRefresh = {
                pulling = true
                vm.refresh()
            },
            state = pullState,
            modifier = Modifier.weight(1f),
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(state = pullState, isRefreshing = pulling, modifier = Modifier.align(Alignment.TopCenter))
            },
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                item(key = "mode") {
                    Column(Modifier.padding(bottom = 8.dp)) {
                        ConnectedChoice(
                            options = SourcesMode.entries,
                            selected = mode,
                            label = { if (it == SourcesMode.MINE) "Subscribed  ${feeds.size}" else "Discover  ${discoverable.size}" },
                            onSelect = { mode = it },
                        )
                    }
                }
                val groups = if (mode == SourcesMode.MINE) grouped.map { (c, l) -> c to l.map { Row2.Mine(it) } } else discoverGrouped.map { (c, l) -> c to l.map { Row2.Catalog(it) } }
                if (groups.isEmpty()) {
                    item(key = "empty") {
                        if (mode == SourcesMode.MINE) {
                            EmptyState(Icons.Rounded.Restore, "No sources", "Add a source with the + button, or restore the bundled ones.", action = {
                                Button(onClick = { vm.restoreDefaultSources() }) { Text("Restore bundled sources") }
                            })
                        } else {
                            EmptyState(Icons.Rounded.Check, "You have them all", "Every bundled source is already in your list.")
                        }
                    }
                }
                groups.forEach { (category, rows) ->
                    stickyHeader(key = "h-$mode-$category") {
                        CategoryHeader(category, rows, vm, mode == SourcesMode.MINE)
                    }
                    itemsIndexed(rows, key = { _, r -> "$mode-${r.key}" }) { i, row ->
                        when (row) {
                            is Row2.Mine -> FeedRow(row.feed, i, rows.size, vm) { editing = row.feed }
                            is Row2.Catalog -> CatalogRow(row.preset, i, rows.size) { vm.addPreset(row.preset) }
                        }
                    }
                }
            }
        }
    }

    if (addOpen) {
        AddSourceSheet(vm = vm, initialUrl = pending, onDismiss = {
            vm.addSourceOpen.value = false
            vm.pendingAddUrl.value = null
        })
    }
    editing?.let { f -> EditSourceSheet(feed = f, vm = vm, onDismiss = { editing = null }) }
}

private sealed interface Row2 {
    val key: String

    data class Mine(val feed: Feed) : Row2 {
        override val key get() = "f${feed.id}"
    }

    data class Catalog(val preset: Preset) : Row2 {
        override val key get() = "p${preset.url}"
    }
}

@Composable
private fun CategoryHeader(category: String, rows: List<Row2>, vm: AppViewModel, mine: Boolean) {
    val feeds = rows.filterIsInstance<Row2.Mine>().map { it.feed }
    val allOn = feeds.isNotEmpty() && feeds.all { it.enabled }
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                Icon(categoryIcon(category), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Spacer(Modifier.width(10.dp))
            Text(category, style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.weight(1f))
            if (mine) {
                val on = feeds.count { it.enabled }
                Text("$on of ${feeds.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { vm.setCategoryEnabled(category, !allOn) }) { Text(if (allOn) "Turn off" else "Turn on") }
            } else {
                Text("${rows.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
            }
        }
    }
}

@Composable
private fun FeedRow(f: Feed, index: Int, count: Int, vm: AppViewModel, onClick: () -> Unit) {
    val error = f.enabled && f.lastError != null
    SegmentedListItem(
        onClick = onClick,
        colors = listColors(), shapes = ListItemDefaults.segmentedShapes(index, count),
        leadingContent = { com.justnews.app.ui.common.SourceLogo(f.title, f.icon, true, size = 40.dp) },
        supportingContent = {
            Text(
                statusLine(f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (error) MaterialTheme.colorScheme.error else Color.Unspecified,
            )
        },
        trailingContent = {
            Switch(
                checked = f.enabled,
                onCheckedChange = { vm.setFeedEnabled(f.id, it) },
                thumbContent = if (f.enabled) {
                    { Icon(Icons.Rounded.Check, null, Modifier.size(SwitchDefaults.IconSize)) }
                } else null,
            )
        },
    ) {
        Text(f.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CatalogRow(p: Preset, index: Int, count: Int, onAdd: () -> Unit) {
    SegmentedListItem(
        onClick = onAdd,
        colors = listColors(), shapes = ListItemDefaults.segmentedShapes(index, count),
        leadingContent = { SourceAvatar(p.title, size = 40.dp) },
        supportingContent = { Text(TextUtil.host(p.url), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingContent = { FilledTonalButton(onClick = onAdd) { Text("Add") } },
    ) {
        Text(p.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
