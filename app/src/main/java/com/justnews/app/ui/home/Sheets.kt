package com.justnews.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkRemove
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.justnews.app.data.Article
import com.justnews.app.data.SortOrder
import com.justnews.app.data.TimeRange
import com.justnews.app.ui.AppViewModel
import com.justnews.app.ui.Intents
import com.justnews.app.ui.common.listColors
import com.justnews.app.ui.common.ConnectedChoice
import com.justnews.app.ui.common.SourceAvatar

private fun shortLabel(r: TimeRange) = when (r) {
    TimeRange.ANY -> "Any"
    TimeRange.HOUR -> "1 h"
    TimeRange.SIX -> "6 h"
    TimeRange.DAY -> "24 h"
    TimeRange.WEEK -> "7 d"
}

@Composable
fun FilterSheet(vm: AppViewModel, onDismiss: () -> Unit) {
    val filter by vm.filter.collectAsStateWithLifecycle()
    val feeds by vm.feeds.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val scope = feeds.filter { it.enabled && (filter.category == null || it.category == filter.category) }
    var word by remember { mutableStateOf("") }
    val addWord = {
        val w = word.trim().lowercase()
        if (w.length >= 2) {
            vm.update { it.copy(muted = it.muted + w) }
            word = ""
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Filters", style = MaterialTheme.typography.headlineSmallEmphasized, modifier = Modifier.weight(1f))
                TextButton(onClick = { vm.resetFilters() }, enabled = filter.activeCount > 0) { Text("Reset") }
            }

            Section("Time") {
                ConnectedChoice(TimeRange.entries, filter.range, ::shortLabel) { r -> vm.editFilter { it.copy(range = r) } }
            }

            Section("Show only") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToggleButton(
                        checked = filter.unreadOnly,
                        onCheckedChange = { c -> vm.editFilter { it.copy(unreadOnly = c) } },
                        modifier = Modifier.weight(1f),
                    ) { Text("Unread") }
                    ToggleButton(
                        checked = filter.imagesOnly,
                        onCheckedChange = { c -> vm.editFilter { it.copy(imagesOnly = c) } },
                        modifier = Modifier.weight(1f),
                    ) { Text("With pictures") }
                }
            }

            Section("Order") {
                ConnectedChoice(SortOrder.entries, filter.sort, { it.label }) { s -> vm.editFilter { it.copy(sort = s) } }
            }

            Section(if (filter.category == null) "Sources" else "Sources in ${filter.category}") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    scope.forEach { f ->
                        val on = f.id in filter.feedIds
                        FilterChip(
                            selected = on,
                            onClick = { vm.editFilter { it.copy(feedIds = if (on) it.feedIds - f.id else it.feedIds + f.id) } },
                            label = { Text(f.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = if (on) {
                                { Icon(Icons.Rounded.Done, null, Modifier.size(18.dp)) }
                            } else null,
                        )
                    }
                }
                if (scope.isEmpty()) Text("No active sources here.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Section("Hide stories containing") {
                OutlinedTextField(
                    value = word,
                    onValueChange = { word = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("A word or name") },
                    trailingIcon = { IconButton(onClick = { addWord() }, enabled = word.trim().length >= 2) { Icon(Icons.Rounded.Add, "Add word") } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { addWord() }),
                )
                if (settings.muted.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        settings.muted.sorted().forEach { w ->
                            InputChip(
                                selected = false,
                                onClick = { vm.update { it.copy(muted = it.muted - w) } },
                                label = { Text(w) },
                                trailingIcon = { Icon(Icons.Rounded.Close, "Remove $w", Modifier.size(18.dp)) },
                            )
                        }
                    }
                }
            }

            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Done") }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.labelLargeEmphasized, color = MaterialTheme.colorScheme.primary)
        content()
    }
}

private class SheetAction(val label: String, val icon: ImageVector, val run: () -> Unit)

/** Long-press menu of a story. */
@Composable
fun ArticleActionsSheet(a: Article, vm: AppViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val actions = listOf(
        SheetAction(if (a.saved) "Remove from saved" else "Save for later", if (a.saved) Icons.Rounded.BookmarkRemove else Icons.Rounded.BookmarkAdd) { vm.toggleSaved(a) },
        SheetAction(if (a.read) "Mark as unread" else "Mark as read", if (a.read) Icons.Rounded.MarkEmailUnread else Icons.Rounded.Done) { vm.toggleRead(a) },
        SheetAction("Share link", Icons.Rounded.Share) { Intents.share(context, a) },
        SheetAction("Open in browser", Icons.Rounded.OpenInBrowser) { Intents.view(context, a.link) },
        SheetAction("More from ${a.feedTitle}", Icons.Rounded.FilterList) { vm.moreFromSource(a) },
        SheetAction("Switch off ${a.feedTitle}", Icons.Rounded.VisibilityOff) { vm.hideSource(a) },
    )
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            Row(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                com.justnews.app.ui.common.SourceLogo(a.feedTitle, a.logo, true, size = 40.dp)
                Spacer(Modifier.size(12.dp))
                Column {
                    Text(a.feedTitle, style = MaterialTheme.typography.labelLargeEmphasized, color = MaterialTheme.colorScheme.primary)
                    Text(a.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            actions.forEachIndexed { i, action ->
                SegmentedListItem(
                    onClick = {
                        action.run()
                        onDismiss()
                    },
                    colors = listColors(), shapes = ListItemDefaults.segmentedShapes(i, actions.size),
                    leadingContent = { Icon(action.icon, null) },
                ) { Text(action.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}
