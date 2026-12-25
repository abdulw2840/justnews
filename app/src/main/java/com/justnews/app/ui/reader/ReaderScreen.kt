package com.justnews.app.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.FloatingToolbarExitDirection
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.justnews.app.data.Block
import com.justnews.app.data.ReaderFont
import com.justnews.app.data.Span
import com.justnews.app.data.TextUtil
import com.justnews.app.ui.AppViewModel
import com.justnews.app.ui.Intents
import com.justnews.app.ui.common.ConnectedChoice
import com.justnews.app.ui.common.NewsImage
import com.justnews.app.ui.common.SourceAvatar
import com.justnews.app.ui.theme.ReaderSans
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private class ReadStyle(
    val body: TextStyle,
    val bold: Color,
    val link: Color,
    val codeBg: Color,
    val scale: Float,
)

private fun annotated(spans: List<Span>, st: ReadStyle): AnnotatedString = buildAnnotatedString {
    for (s in spans) {
        val style = SpanStyle(
            fontWeight = if (s.bold) FontWeight.Bold else null,
            fontStyle = if (s.italic) FontStyle.Italic else null,
            fontFamily = if (s.code) FontFamily.Monospace else null,
            background = if (s.code) st.codeBg else Color.Unspecified,
        )
        if (s.link != null) {
            withLink(LinkAnnotation.Url(s.link, TextLinkStyles(SpanStyle(color = st.link, textDecoration = TextDecoration.Underline)))) {
                withStyle(style) { append(s.text) }
            }
        } else {
            withStyle(style) { append(s.text) }
        }
    }
}

@Composable
fun ReaderScreen(vm: AppViewModel) {
    val ui by vm.reader.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val imagesAllowed by vm.imagesAllowed.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val a = ui.article
    var showStyle by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val toolbarScroll = FloatingToolbarDefaults.exitAlwaysScrollBehavior(exitDirection = FloatingToolbarExitDirection.Bottom)

    val progress by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val visible = info.visibleItemsInfo.size
            if (total <= visible || total == 0) 0f else (listState.firstVisibleItemIndex.toFloat() / (total - visible)).coerceIn(0f, 1f)
        }
    }

    val family = if (settings.readerFont == ReaderFont.SERIF) FontFamily.Serif else ReaderSans
    val scale = settings.readerScale
    val onSurface = MaterialTheme.colorScheme.onSurface
    val style = ReadStyle(
        body = MaterialTheme.typography.bodyLarge.copy(
            fontFamily = family,
            fontSize = (18f * scale).sp,
            lineHeight = (29f * scale).sp,
            color = onSurface,
        ),
        bold = onSurface,
        link = MaterialTheme.colorScheme.primary,
        codeBg = MaterialTheme.colorScheme.surfaceContainerHighest,
        scale = scale,
    )

    Surface(Modifier.fillMaxSize().nestedScroll(toolbarScroll), color = MaterialTheme.colorScheme.background) {
        if (a == null) return@Surface
        val tidied = remember(ui.blocks, ui.image, a.image, a.title) { com.justnews.app.data.Reader.tidy(ui.blocks, a.title, ui.image ?: a.image) }
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 16.dp,
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 120.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(key = "head") {
                    val heroUrl = tidied.first
                    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            com.justnews.app.ui.common.SourceLogo(a.feedTitle, a.logo, imagesAllowed, size = 32.dp)
                            Column {
                                Text(a.feedTitle, style = MaterialTheme.typography.labelLargeEmphasized, color = MaterialTheme.colorScheme.primary)
                                val by = ui.byline ?: a.author
                                val date = remember(a.published) { SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date(a.published)) }
                                Text(
                                    if (by.isNullOrBlank()) date else "$by  ·  $date",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Text(a.title, style = MaterialTheme.typography.headlineLargeEmphasized)
                        if (heroUrl != null && imagesAllowed) {
                            NewsImage(heroUrl, Modifier.fillMaxWidth().aspectRatio(1.6f).clip(RoundedCornerShape(28.dp)))
                        }
                    }
                }
                if (ui.loading) {
                    item(key = "loading") {
                        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            LoadingIndicator(Modifier.size(40.dp))
                            Text("Loading the full article…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                itemsIndexed(tidied.second, key = { i, _ -> "b$i" }) { _, block ->
                    Box(Modifier.padding(horizontal = 20.dp)) { BlockView(block, style, imagesAllowed) }
                }
                item(key = "foot") {
                    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (!ui.full && !ui.loading) {
                            if (ui.failed) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Rounded.Warning, null, tint = MaterialTheme.colorScheme.error)
                                    Text("The full article couldn't be loaded. The site may block readers.", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            FilledTonalButton(onClick = { vm.loadFullArticle() }) {
                                Icon(Icons.Rounded.Refresh, null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (ui.failed) "Try again" else "Load full article")
                            }
                        }
                        OutlinedButton(onClick = { Intents.view(context, a.link) }) {
                            Icon(Icons.Rounded.OpenInBrowser, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Read on ${TextUtil.host(a.link)}")
                        }
                    }
                }
            }

            // Reading progress as a wavy line under the status bar.
            if (progress > 0.01f) {
                LinearWavyProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()).padding(horizontal = 12.dp).height(8.dp),
                )
            }

            HorizontalFloatingToolbar(
                expanded = true,
                scrollBehavior = toolbarScroll,
                colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp),
            ) {
                IconButton(onClick = { vm.pop() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                IconToggleButton(
                    checked = a.saved,
                    onCheckedChange = { vm.toggleSaved(a) },
                    shapes = IconButtonDefaults.toggleableShapes(),
                    colors = IconButtonDefaults.iconToggleButtonColors(
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(if (a.saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, if (a.saved) "Remove from saved" else "Save for later")
                }
                IconButton(onClick = { Intents.share(context, a) }) { Icon(Icons.Rounded.Share, "Share") }
                IconButton(onClick = { Intents.view(context, a.link) }) { Icon(Icons.Rounded.OpenInBrowser, "Open in browser") }
                IconButton(onClick = { showStyle = true }) { Icon(Icons.Rounded.TextFields, "Reading style") }
            }
        }
    }

    if (showStyle) ReadingStyleSheet(vm = vm, onDismiss = { showStyle = false })
}

@Composable
private fun BlockView(block: Block, st: ReadStyle, images: Boolean) {
    when (block) {
        is Block.Para -> Text(annotated(block.spans, st), style = st.body)
        is Block.Heading -> {
            val base = if (block.level <= 2) MaterialTheme.typography.headlineSmallEmphasized else MaterialTheme.typography.titleLargeEmphasized
            Text(
                annotated(block.spans, st),
                style = base.copy(fontSize = base.fontSize * st.scale, lineHeight = base.lineHeight * st.scale),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        is Block.Quote -> Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(Modifier.width(4.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.primary))
            Spacer(Modifier.width(14.dp))
            Text(annotated(block.spans, st), style = st.body.copy(fontStyle = FontStyle.Italic))
        }
        is Block.Bullet -> Row(Modifier.fillMaxWidth()) {
            Text(block.marker, style = st.body, modifier = Modifier.width(28.dp), color = MaterialTheme.colorScheme.primary)
            Text(annotated(block.spans, st), style = st.body, modifier = Modifier.weight(1f))
        }
        is Block.Picture -> ReaderImage(block, images)
        is Block.Code -> Surface(shape = RoundedCornerShape(14.dp), color = st.codeBg) {
            Text(
                block.text,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(14.dp),
            )
        }
        Block.Rule -> androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 8.dp))
    }
}

@Composable
private fun ReaderImage(p: Block.Picture, allowed: Boolean) {
    var show by remember(p.url) { mutableStateOf(allowed) }
    var failed by remember(p.url) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (show && !failed) {
            NewsImage(p.url, Modifier.fillMaxWidth().aspectRatio(1.6f).clip(RoundedCornerShape(20.dp)), ContentScale.Crop, onFailed = { failed = true })
        } else if (!failed) {
            FilledTonalButton(onClick = { show = true }) { Text("Show picture") }
        }
        if (!p.caption.isNullOrBlank() && !failed) {
            Text(p.caption, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ReadingStyleSheet(vm: AppViewModel, onDismiss: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text("Reading style", style = MaterialTheme.typography.headlineSmallEmphasized)
            Text("Typeface", style = MaterialTheme.typography.labelLargeEmphasized, color = MaterialTheme.colorScheme.primary)
            ConnectedChoice(ReaderFont.entries, settings.readerFont, { it.label }) { f -> vm.update { it.copy(readerFont = f) } }
            Text("Text size", style = MaterialTheme.typography.labelLargeEmphasized, color = MaterialTheme.colorScheme.primary)
            Slider(
                value = settings.readerScale,
                onValueChange = { v -> vm.update { it.copy(readerScale = v) } },
                valueRange = 0.85f..1.6f,
                steps = 5,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Load full articles", style = MaterialTheme.typography.titleSmallEmphasized)
                    Text(
                        "Fetch the whole story from the publisher when you open it",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = settings.fullText, onCheckedChange = { c -> vm.update { it.copy(fullText = c) } })
            }
        }
    }
}
