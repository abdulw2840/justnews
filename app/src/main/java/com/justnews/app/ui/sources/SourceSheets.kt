package com.justnews.app.ui.sources

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.justnews.app.data.Feed
import com.justnews.app.data.FoundFeed
import com.justnews.app.data.TextUtil
import com.justnews.app.ui.AppViewModel
import com.justnews.app.ui.Intents
import com.justnews.app.ui.common.SourceAvatar
import com.justnews.app.ui.common.categoryIcon
import com.justnews.app.ui.orderCategories
import kotlinx.coroutines.launch

private sealed interface AddState {
    data object Idle : AddState
    data object Searching : AddState
    data class Found(val feed: FoundFeed) : AddState
    data class Failed(val message: String) : AddState
}

private const val NEW_CATEGORY = "\u0000new"

/** Picks one category from the existing ones or types a new one. [value] is the final category name. */
@Composable
private fun CategoryPicker(all: List<String>, value: String, onChange: (String) -> Unit) {
    var custom by remember { mutableStateOf(value.isNotBlank() && value !in all) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            all.forEach { c ->
                FilterChip(
                    selected = !custom && c == value,
                    onClick = {
                        custom = false
                        onChange(c)
                    },
                    label = { Text(c) },
                    leadingIcon = { Icon(categoryIcon(c), null, Modifier.size(18.dp)) },
                )
            }
            FilterChip(
                selected = custom,
                onClick = {
                    custom = true
                    if (value in all) onChange("")
                },
                label = { Text("New category") },
                leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)) },
            )
        }
        if (custom) {
            OutlinedTextField(
                value = value,
                onValueChange = { onChange(it.take(24)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Category name") },
            )
        }
    }
}

@Composable
fun AddSourceSheet(vm: AppViewModel, initialUrl: String?, onDismiss: () -> Unit) {
    val allCategories by vm.allCategories.collectAsStateWithLifecycle()
    val categories = remember(allCategories) { orderCategories(allCategories + "Custom") }
    var input by remember { mutableStateOf(initialUrl.orEmpty()) }
    var state by remember { mutableStateOf<AddState>(AddState.Idle) }
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Custom") }
    val scope = rememberCoroutineScope()

    fun search() {
        if (input.isBlank() || state is AddState.Searching) return
        state = AddState.Searching
        scope.launch {
            val result = vm.find(input)
            state = result.fold(
                onSuccess = { found ->
                    title = found.title
                    AddState.Found(found)
                },
                onFailure = { AddState.Failed(it.message ?: "Couldn't read that address.") },
            )
        }
    }
    LaunchedEffect(Unit) { if (!initialUrl.isNullOrBlank()) search() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Add a source", style = MaterialTheme.typography.headlineSmallEmphasized)
            Text(
                "Paste a feed address, or just the address of a website and Just News will look for its feed.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = input,
                onValueChange = {
                    input = it
                    if (state !is AddState.Searching) state = AddState.Idle
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Website or feed address") },
                placeholder = { Text("example.com/feed") },
                leadingIcon = { Icon(Icons.Rounded.Language, null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { search() }),
            )

            when (val s = state) {
                AddState.Idle -> Button(onClick = { search() }, enabled = input.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Search, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Find feed")
                }
                AddState.Searching -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
                is AddState.Failed -> {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Warning, null, tint = MaterialTheme.colorScheme.error)
                        Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                    Button(onClick = { search() }, enabled = input.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Try again") }
                }
                is AddState.Found -> {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                SourceAvatar(title.ifBlank { s.feed.title }, size = 44.dp)
                                Column {
                                    Text(TextUtil.host(s.feed.url), style = MaterialTheme.typography.labelLargeEmphasized, color = MaterialTheme.colorScheme.primary)
                                    Text("${s.feed.items.size} recent stories", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            s.feed.items.take(3).forEach {
                                Text("•  ${it.title}", style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(60) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Name") },
                    )
                    Text("Category", style = MaterialTheme.typography.labelLargeEmphasized, color = MaterialTheme.colorScheme.primary)
                    CategoryPicker(categories, category) { category = it }
                    Button(
                        onClick = { vm.addFound(s.feed, title.trim(), category.trim().ifBlank { "Custom" }) { onDismiss() } },
                        enabled = title.isNotBlank() && category.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Check, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Add source")
                    }
                }
            }
        }
    }
}

@Composable
fun EditSourceSheet(feed: Feed, vm: AppViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val allCategories by vm.allCategories.collectAsStateWithLifecycle()
    var title by remember(feed.id) { mutableStateOf(feed.title) }
    var category by remember(feed.id) { mutableStateOf(feed.category) }
    var enabled by remember(feed.id) { mutableStateOf(feed.enabled) }
    var confirmDelete by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                SourceAvatar(title.ifBlank { feed.title }, size = 52.dp)
                Column(Modifier.weight(1f)) {
                    Text("Edit source", style = MaterialTheme.typography.headlineSmallEmphasized)
                    Text(TextUtil.host(feed.url), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Switch(checked = enabled, onCheckedChange = { enabled = it })
            }
            if (feed.lastError != null && feed.enabled) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Warning, null, tint = MaterialTheme.colorScheme.error)
                    Text(feed.lastError, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                    FilledTonalButton(onClick = {
                        vm.retryFeed(feed.id)
                        onDismiss()
                    }) {
                        Icon(Icons.Rounded.Refresh, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Retry")
                    }
                }
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(60) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Name") },
            )
            Text("Category", style = MaterialTheme.typography.labelLargeEmphasized, color = MaterialTheme.colorScheme.primary)
            CategoryPicker(allCategories, category) { category = it }

            Button(
                onClick = {
                    vm.updateFeed(feed.id, title.trim().ifBlank { feed.title }, category.trim().ifBlank { feed.category }, enabled)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save") }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!feed.site.isNullOrBlank()) {
                    OutlinedButton(onClick = { Intents.view(context, feed.site) }, modifier = Modifier.weight(1f)) { Text("Visit site") }
                }
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Icon(Icons.Rounded.Delete, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Remove")
                }
            }
        }
    }

    if (confirmDelete) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Remove ${feed.title}?") },
            text = { Text("Its stories are removed too. Stories you saved stay in Saved.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    vm.deleteFeed(feed)
                    confirmDelete = false
                    onDismiss()
                }) { Text("Remove") }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
