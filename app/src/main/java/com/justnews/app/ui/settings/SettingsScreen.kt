package com.justnews.app.ui.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.automirrored.rounded.ShortText
import androidx.compose.material.icons.automirrored.rounded.AddToHomeScreen
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.automirrored.rounded.Send
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.justnews.app.BuildConfig
import com.justnews.app.data.ImagesMode
import com.justnews.app.data.LayoutMode
import com.justnews.app.data.OpenMode
import com.justnews.app.data.ReaderFont
import com.justnews.app.data.ThemeMode
import com.justnews.app.ui.AppViewModel
import com.justnews.app.ui.Intents
import com.justnews.app.ui.Route
import com.justnews.app.ui.common.ConnectedChoice
import com.justnews.app.ui.common.listColors
import com.justnews.app.ui.home.BrandMark
import com.justnews.app.ui.theme.SeedPalette


private val refreshOptions = listOf(
    0 to "Manual only", 15 to "Every 15 minutes", 30 to "Every 30 minutes", 60 to "Every hour", 120 to "Every 2 hours",
    240 to "Every 4 hours", 360 to "Every 6 hours", 720 to "Every 12 hours", 1440 to "Once a day",
)
private val retentionOptions = listOf(7 to "1 week", 14 to "2 weeks", 30 to "1 month", 90 to "3 months")

@Composable
fun SettingsScreen(vm: AppViewModel, bottomPadding: Dp) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    var storage by remember { mutableStateOf<Pair<Int, Long>?>(null) }
    LaunchedEffect(dialog) { if (dialog == null) storage = vm.storageInfo() }
    val dynamicAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Column(Modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection)) {
        LargeFlexibleTopAppBar(
            title = { Text("Settings", style = MaterialTheme.typography.displaySmallEmphasized) },
            scrollBehavior = scroll,
        )
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottomPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    BrandMark(size = 56.dp)
                    Column {
                        Text("Just News", style = MaterialTheme.typography.titleLargeEmphasized)
                        Text("Version ${BuildConfig.VERSION_NAME}  ·  private by design", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item {
                Group(
                    "Your country",
                    listOf(
                        { s -> ValueRow(s, Icons.Rounded.Language, "Country news", settings.country.ifBlank { "None" }) { dialog = SettingsDialog.Country } },
                    ),
                )
            }

            item {
                Group(
                    "Refresh",
                    listOf(
                        { s -> ValueRow(s, Icons.Rounded.Schedule, "Refresh interval", (refreshOptions.firstOrNull { it.first == settings.refreshMinutes }?.second ?: "Custom")) { dialog = SettingsDialog.Interval } },
                        { s -> SwitchRow(s, Icons.Rounded.Timer, "Refresh when opened", "Checks your sources each time you open the app", settings.refreshOnOpen) { c -> vm.update { it.copy(refreshOnOpen = c) } } },
                        { s -> SwitchRow(s, Icons.Rounded.Wifi, "Wi-Fi only", "Automatic refreshes skip mobile data. Pulling down always works", settings.wifiOnly) { c -> vm.update { it.copy(wifiOnly = c) } } },
                    ),
                )
            }

            item {
                Group(
                    "Appearance",
                    buildList<@Composable (ListItemShapes) -> Unit> {
                        add { s ->
                            ChoiceItem(s, Icons.Rounded.BrightnessMedium, "Theme") {
                                ConnectedChoice(ThemeMode.entries, settings.theme, { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } }) { m -> vm.update { it.copy(theme = m) } }
                            }
                        }
                        if (dynamicAvailable) {
                            add { s -> SwitchRow(s, Icons.Rounded.AutoAwesome, "Dynamic colour", "Use the colours of your wallpaper", settings.dynamicColor) { c -> vm.update { it.copy(dynamicColor = c) } } }
                        }
                        if (!dynamicAvailable || !settings.dynamicColor) {
                            add { s ->
                                ChoiceItem(s, Icons.Rounded.Palette, "Accent colour") {
                                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        SeedPalette.forEachIndexed { i, (name, color) ->
                                            Swatch(color, name, i == settings.seed) { vm.update { it.copy(seed = i) } }
                                        }
                                    }
                                }
                            }
                        }
                        add { s -> SwitchRow(s, Icons.Rounded.Contrast, "Pure black", "True black backgrounds in the dark theme", settings.amoled) { c -> vm.update { it.copy(amoled = c) } } }
                        add { s ->
                            ChoiceItem(s, Icons.Rounded.Layers, "Feed layout") {
                                ConnectedChoice(LayoutMode.entries, settings.layout, { it.label }) { m -> vm.update { it.copy(layout = m) } }
                            }
                        }
                        add { s -> SwitchRow(s, Icons.Rounded.DoneAll, "Dim stories you've read", "Read stories fade slightly in the feed", settings.dimRead) { c -> vm.update { it.copy(dimRead = c) } } }
                    },
                )
            }

            item {
                Group(
                    "Reading",
                    listOf(
                        { s ->
                            ChoiceItem(s, Icons.Rounded.OpenInBrowser, "Open stories in") {
                                ConnectedChoice(OpenMode.entries, settings.openIn, { it.label }) { m -> vm.update { it.copy(openIn = m) } }
                            }
                        },
                        { s -> SwitchRow(s, Icons.Rounded.AutoStories, "Load full articles", "Fetch the whole story from the publisher when you open it", settings.fullText) { c -> vm.update { it.copy(fullText = c) } } },
                        { s ->
                            ChoiceItem(s, Icons.Rounded.FormatSize, "Typeface") {
                                ConnectedChoice(ReaderFont.entries, settings.readerFont, { it.label }) { f -> vm.update { it.copy(readerFont = f) } }
                            }
                        },
                        { s ->
                            ChoiceItem(s, Icons.Rounded.FormatSize, "Text size") {
                                Slider(value = settings.readerScale, onValueChange = { v -> vm.update { it.copy(readerScale = v) } }, valueRange = 0.85f..1.6f, steps = 5)
                            }
                        },
                    ),
                )
            }

            item {
                Group(
                    "Pictures and storage",
                    listOf(
                        { s ->
                            ChoiceItem(s, Icons.Rounded.Image, "Load pictures") {
                                ConnectedChoice(ImagesMode.entries, settings.images, { it.label }) { m -> vm.update { it.copy(images = m) } }
                            }
                        },
                        { s ->
                            SwitchRow(
                                s, Icons.Rounded.AutoAwesome, "Find missing pictures",
                                "When a feed has no picture, read it from the top of the story's page. Uses a little extra data",
                                settings.findPictures,
                            ) { c -> vm.update { it.copy(findPictures = c) } }
                        },
                        { s -> ValueRow(s, Icons.Rounded.Storage, "Keep stories for", (retentionOptions.firstOrNull { it.first == settings.retentionDays }?.second ?: "Custom")) { dialog = SettingsDialog.Retention } },
                        { s ->
                            val st = storage
                            ValueRow(
                                s, Icons.Rounded.Layers, "Stored on this phone",
                                if (st == null) "…" else "${st.first} stories  ·  ${formatSize(st.second)} of pictures",
                            ) { dialog = SettingsDialog.Storage }
                        },
                    ),
                )
            }

            item { WidgetGroup(vm) }

            item {
                Group(
                    "Filters",
                    listOf(
                        { s ->
                            ValueRow(s, Icons.Rounded.VisibilityOff, "Hidden words", if (settings.muted.isEmpty()) "None" else "${settings.muted.size} words") { dialog = SettingsDialog.Muted }
                        },
                    ),
                )
            }

            item {
                Group(
                    "Privacy",
                    listOf(
                        { s -> NavRow(s, Icons.Rounded.Shield, "How Just News protects you", "No accounts, no trackers, nothing leaves your phone") { vm.push(Route.Privacy) } },
                    ),
                )
            }

            item { AboutSection(onLicences = { dialog = SettingsDialog.Licences }) }
        }
    }

    when (dialog) {
        SettingsDialog.Interval -> ChoiceDialog("Refresh interval", refreshOptions, settings.refreshMinutes, { dialog = null }) { v -> vm.update { it.copy(refreshMinutes = v) } }
        SettingsDialog.Retention -> ChoiceDialog("Keep stories for", retentionOptions, settings.retentionDays, { dialog = null }) { v -> vm.update { it.copy(retentionDays = v) } }
        SettingsDialog.Muted -> MutedDialog(vm) { dialog = null }
        SettingsDialog.Country -> ChoiceDialog(
            "Country news",
            listOf("" to "None") + com.justnews.app.data.Countries.all.map { it to it },
            settings.country,
            { dialog = null },
        ) { c -> vm.chooseCountry(c.ifBlank { null }) }
        SettingsDialog.Storage -> StorageDialog(vm, storage) { dialog = null }
        SettingsDialog.Licences -> LicencesDialog { dialog = null }
        null -> Unit
    }
}

private enum class SettingsDialog { Interval, Retention, Muted, Storage, Licences, Country }

fun formatSize(bytes: Long): String = when {
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0)
}

// ---- building blocks -------------------------------------------------------------------------------------------

@Composable
private fun Group(title: String, items: List<@Composable (ListItemShapes) -> Unit>) {
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        Text(
            title,
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 24.dp, top = 12.dp, bottom = 6.dp),
        )
        items.forEachIndexed { i, item ->
            Box(Modifier.padding(horizontal = 16.dp)) { item(ListItemDefaults.segmentedShapes(i, items.size)) }
        }
    }
}

@Composable
private fun LeadingIcon(icon: ImageVector) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

@Composable
private fun ValueRow(shapes: ListItemShapes, icon: ImageVector, title: String, value: String, onClick: () -> Unit) {
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        colors = listColors(),
        leadingContent = { LeadingIcon(icon) },
        supportingContent = { Text(value, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null) },
    ) { Text(title) }
}

@Composable
private fun NavRow(shapes: ListItemShapes, icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        colors = listColors(),
        leadingContent = { LeadingIcon(icon) },
        supportingContent = { Text(subtitle) },
        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null) },
    ) { Text(title) }
}

@Composable
private fun SwitchRow(shapes: ListItemShapes, icon: ImageVector, title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    SegmentedListItem(
        onClick = { onChange(!checked) },
        shapes = shapes,
        colors = listColors(),
        leadingContent = { LeadingIcon(icon) },
        supportingContent = { Text(subtitle) },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                thumbContent = if (checked) {
                    { Icon(Icons.Rounded.Check, null, Modifier.size(SwitchDefaults.IconSize)) }
                } else null,
            )
        },
    ) { Text(title) }
}

/** A row whose supporting area hosts a control (buttons, slider, swatches). */
@Composable
private fun ChoiceItem(shapes: ListItemShapes, icon: ImageVector, title: String, control: @Composable () -> Unit) {
    SegmentedListItem(
        shapes = shapes,
        colors = listColors(),
        leadingContent = { LeadingIcon(icon) },
        supportingContent = {
            Box(Modifier.padding(top = 8.dp)) { control() }
        },
    ) { Text(title) }
}

@Composable
private fun Swatch(color: Color, name: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp)
            .clip(MaterialShapes.Cookie9Sided.toShape())
            .background(color)
            .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, MaterialShapes.Cookie9Sided.toShape()) else Modifier)
            .clickable(onClickLabel = name, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Rounded.Check, name, tint = Color.White)
    }
}

@Composable
private fun <T> ChoiceDialog(title: String, options: List<Pair<T, String>>, selected: T, onDismiss: () -> Unit, onSelect: (T) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { (value, label) ->
                    Row(
                        Modifier.fillMaxWidth().selectable(selected = value == selected, role = Role.RadioButton, onClick = {
                            onSelect(value)
                            onDismiss()
                        }).padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = value == selected, onClick = null)
                        Spacer(Modifier.width(14.dp))
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun MutedDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var word by remember { mutableStateOf("") }
    val add = {
        val w = word.trim().lowercase()
        if (w.length >= 2) {
            vm.update { it.copy(muted = it.muted + w) }
            word = ""
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hidden words") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Stories whose title or summary contain these words are left out of every list.", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = word,
                    onValueChange = { word = it },
                    singleLine = true,
                    placeholder = { Text("A word or name") },
                    trailingIcon = { IconButton(onClick = { add() }, enabled = word.trim().length >= 2) { Icon(Icons.Rounded.Add, "Add") } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { add() }),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    settings.muted.sorted().forEach { w ->
                        InputChip(selected = false, onClick = { vm.update { it.copy(muted = it.muted - w) } }, label = { Text(w) }, trailingIcon = { Icon(Icons.Rounded.Close, "Remove $w", Modifier.size(18.dp)) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
private fun StorageDialog(vm: AppViewModel, info: Pair<Int, Long>?, onDismiss: () -> Unit) {
    var confirmWipe by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Stored on this phone") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (info == null) "Counting…" else "${info.first} stories and ${formatSize(info.second)} of pictures, all in the app's private storage.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                FilledTonalButton(onClick = { vm.clearImageCache() }, modifier = Modifier.fillMaxWidth()) { Text("Clear picture cache") }
                FilledTonalButton(onClick = { vm.clearStories() }, modifier = Modifier.fillMaxWidth()) { Text("Clear stories (keeps saved)") }
                FilledTonalButton(onClick = { vm.clearReadMarks() }, modifier = Modifier.fillMaxWidth()) { Text("Mark everything unread") }
                OutlinedButton(
                    onClick = { confirmWipe = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Icon(Icons.Rounded.DeleteForever, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Delete all data")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            title = { Text("Delete all data?") },
            text = { Text("Stories, saved items, your own sources and all settings are erased, and the bundled sources come back. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.wipeEverything()
                    confirmWipe = false
                    onDismiss()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun LicencesDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Open source licences") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Just News is free software under the GNU General Public License v3.", style = MaterialTheme.typography.bodyMedium)
                listOf(
                    "Jetpack Compose and Material 3 Expressive" to "Apache 2.0, Google",
                    "Google Sans Flex (typeface)" to "SIL Open Font License 1.1, Google",
                    "Bodoni Moda (icon lettering)" to "SIL Open Font License 1.1, Owen Earl",
                    "Jetpack Glance (home-screen widget)" to "Apache 2.0, Google",
                    "OkHttp and Okio" to "Apache 2.0, Square",
                    "Coil" to "Apache 2.0, Coil contributors",
                    "Jsoup" to "MIT, Jonathan Hedley",
                    "Material Kolor" to "MIT, Jordon de Hoog",
                    "AndroidX WorkManager and DataStore" to "Apache 2.0, Google",
                ).forEach { (name, licence) ->
                    Column {
                        Text(name, style = MaterialTheme.typography.titleSmall)
                        Text(licence, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

/** What the home-screen widget shows. Every change redraws the widget at once. */
@Composable
private fun WidgetGroup(vm: AppViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    Group(
        "Home-screen widget",
        listOf(
            { s ->
                ChoiceItem(s, Icons.Rounded.Widgets, "Categories") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(
                            selected = settings.widgetCategories.isEmpty(),
                            onClick = { vm.updateWidget { it.copy(widgetCategories = emptySet()) } },
                            label = { Text("All") },
                        )
                        // Categories picked earlier stay listed even if their sources are off now, so they can be unpicked.
                        (categories + settings.widgetCategories.filter { it !in categories }).forEach { c ->
                            val on = c in settings.widgetCategories
                            FilterChip(
                                selected = on,
                                onClick = { vm.updateWidget { st -> st.copy(widgetCategories = if (on) st.widgetCategories - c else st.widgetCategories + c) } },
                                label = { Text(c) },
                            )
                        }
                    }
                }
            },
            { s ->
                SwitchRow(s, Icons.Rounded.MarkEmailUnread, "Only unread stories", "Stories you've read leave the widget", settings.widgetUnreadOnly) { c ->
                    vm.updateWidget { it.copy(widgetUnreadOnly = c) }
                }
            },
            { s ->
                ChoiceItem(s, Icons.Rounded.FormatListNumbered, "Number of headlines") {
                    ConnectedChoice(listOf(8, 12, 20), settings.widgetCount, { "$it" }) { n -> vm.updateWidget { it.copy(widgetCount = n) } }
                }
            },
            { s ->
                ChoiceItem(s, Icons.AutoMirrored.Rounded.ShortText, "Headline length") {
                    ConnectedChoice(listOf(2, 3), settings.widgetLines, { if (it == 2) "Short" else "Full" }) { n -> vm.updateWidget { it.copy(widgetLines = n) } }
                }
            },
            { s ->
                SwitchRow(s, Icons.Rounded.Image, "Source logos", "Each source's logo; off shows its initial instead", settings.widgetLogos) { c ->
                    vm.updateWidget { it.copy(widgetLogos = c) }
                }
            },
            { s -> NavRow(s, Icons.AutoMirrored.Rounded.AddToHomeScreen, "Add the widget", "Place it on your home screen") { vm.pinWidget() } },
        ),
    )
}

/** Version, update check and reminders, the channel, problem reports and the source. */
@Composable
private fun AboutSection(onLicences: () -> Unit) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val release by com.justnews.app.update.Updates.available.collectAsStateWithLifecycle()
    var auto by remember { mutableStateOf(com.justnews.app.update.Updates.autoCheck(context)) }
    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var lastCheck by remember { mutableStateOf(com.justnews.app.update.Updates.lastCheck(context)) }
    val r = release
    val status = when {
        checking -> "Checking GitHub…"
        result != null -> result!!
        r != null -> "Version ${r.version} is available"
        lastCheck > 0 -> "Up to date  ·  checked " + android.text.format.DateUtils.getRelativeTimeSpanString(lastCheck, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS)
        else -> "Not checked yet"
    }
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        Text(
            "About",
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 24.dp, top = 12.dp, bottom = 6.dp),
        )
        androidx.compose.material3.Card(
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
            colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    BrandMark(size = 56.dp)
                    Column {
                        Text("Just News", style = MaterialTheme.typography.titleLargeEmphasized)
                        Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(status, style = MaterialTheme.typography.bodyMedium, color = if (r != null && !checking) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (r != null) {
                        androidx.compose.material3.Button(onClick = { com.justnews.app.ui.update.UpdateUi.open.value = true }) {
                            Icon(Icons.Rounded.SystemUpdate, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Update to ${r.version}")
                        }
                    }
                    FilledTonalButton(enabled = !checking, onClick = {
                        scope.launch {
                            checking = true
                            result = null
                            com.justnews.app.update.Updates.markChoiceShown(context)
                            val res = com.justnews.app.update.Updates.check(context)
                            checking = false
                            lastCheck = com.justnews.app.update.Updates.lastCheck(context)
                            result = when (res) {
                                is com.justnews.app.update.Updates.Result.Newer -> "Version ${res.release.version} is available"
                                is com.justnews.app.update.Updates.Result.UpToDate -> "You have the newest version"
                                is com.justnews.app.update.Updates.Result.Failed -> "Couldn't check: ${res.reason}"
                            }
                            if (res is com.justnews.app.update.Updates.Result.Newer) com.justnews.app.ui.update.UpdateUi.open.value = true
                        }
                    }) {
                        if (checking) androidx.compose.material3.LoadingIndicator(Modifier.size(20.dp)) else Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Check now")
                    }
                }
            }
        }
        val rows = listOf<@Composable (ListItemShapes) -> Unit>(
            { s ->
                SwitchRow(s, Icons.Rounded.Schedule, "Update reminders", "Checks GitHub once a day while the app is open. Only the version number is fetched", auto) { c ->
                    auto = c
                    com.justnews.app.update.Updates.setAutoCheck(context, c)
                    com.justnews.app.update.Updates.markChoiceShown(context)
                }
            },
            { s -> NavRow(s, Icons.AutoMirrored.Rounded.Send, "Telegram channel", "News and updates: @filexFM") { Intents.view(context, com.justnews.app.ui.update.Links.TELEGRAM) } },
            { s ->
                NavRow(s, Icons.Rounded.BugReport, "Report a problem", "Opens a new issue on GitHub") {
                    val body = "**What happened?**\n\n\n**What did you expect?**\n\n\n---\nJust News ${BuildConfig.VERSION_NAME} · Android ${android.os.Build.VERSION.RELEASE}"
                    Intents.view(context, com.justnews.app.ui.update.Links.ISSUES + "?body=" + java.net.URLEncoder.encode(body, "UTF-8"))
                }
            },
            { s -> NavRow(s, Icons.Rounded.Code, "Source code", "Open source under GPL-3.0") { Intents.view(context, com.justnews.app.ui.update.Links.REPO) } },
            { s -> NavRow(s, Icons.Rounded.Info, "Open source licences", "Libraries and fonts used", onLicences) },
        )
        rows.forEachIndexed { i, item ->
            // The card above is the first segment of this group.
            Box(Modifier.padding(horizontal = 16.dp)) { item(ListItemDefaults.segmentedShapes(i + 1, rows.size + 1)) }
        }
    }
}
