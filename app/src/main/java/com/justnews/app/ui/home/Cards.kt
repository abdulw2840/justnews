package com.justnews.app.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.carousel.CarouselItemScope
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.carousel.HorizontalUncontainedCarousel
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.justnews.app.data.Article
import com.justnews.app.data.TextUtil
import com.justnews.app.ui.common.listColors
import com.justnews.app.ui.common.CategoryTag
import com.justnews.app.ui.common.NewsImage
import com.justnews.app.ui.common.SourceAvatar
import com.justnews.app.ui.common.SourceLogo
import com.justnews.app.ui.common.decorShape
import com.justnews.app.ui.common.hashOf
import com.justnews.app.ui.common.toneFor

@Immutable
class CardActions(
    val images: Boolean,
    val dimRead: Boolean,
    val open: (Article) -> Unit,
    val menu: (Article) -> Unit,
    val save: (Article) -> Unit,
) {
    fun hasImage(a: Article) = images && a.image != null
}

private val CardShape = RoundedCornerShape(28.dp)
private val HeroShape = RoundedCornerShape(32.dp)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.storyClick(a: Article, act: CardActions): Modifier {
    val haptic = LocalHapticFeedback.current
    return combinedClickable(
        onClick = { act.open(a) },
        onLongClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            act.menu(a)
        },
    )
}

@Composable
private fun SaveToggle(a: Article, act: CardActions, modifier: Modifier = Modifier, onImage: Boolean = false) {
    val icon = if (a.saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder
    val description = if (a.saved) "Remove from saved" else "Save for later"
    if (onImage) {
        FilledTonalIconToggleButton(checked = a.saved, onCheckedChange = { act.save(a) }, modifier = modifier, shapes = IconButtonDefaults.toggleableShapes()) {
            Icon(icon, description)
        }
    } else {
        IconToggleButton(checked = a.saved, onCheckedChange = { act.save(a) }, modifier = modifier, shapes = IconButtonDefaults.toggleableShapes()) {
            Icon(icon, description)
        }
    }
}

@Composable
private fun SourceLine(a: Article, color: Color, modifier: Modifier = Modifier, images: Boolean = true) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SourceLogo(a.feedTitle, a.logo, images, size = 22.dp)
        Text(
            a.feedTitle,
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Text(
            TextUtil.ago(a.published),
            style = MaterialTheme.typography.labelMedium,
            color = color.copy(alpha = 0.75f),
            maxLines = 1,
        )
    }
}

/** Large soft shape in a corner of text-only cards: the card's own bit of artwork. */
@Composable
private fun Decor(hash: Int, color: Color, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(decorShape(hash)).background(color))
}

private fun readAlpha(a: Article, act: CardActions) = if (a.read && act.dimRead) 0.62f else 1f

// ---- Hero: full-width, tall -------------------------------------------------------------------------------

@Composable
fun HeroCard(a: Article, act: CardActions, modifier: Modifier = Modifier) {
    var failed by remember(a.id) { mutableStateOf(false) }
    val hasImage = act.hasImage(a) && !failed
    if (hasImage) {
        Box(
            modifier.fillMaxWidth().heightIn(max = 460.dp).aspectRatio(0.92f).clip(HeroShape).storyClick(a, act),
        ) {
            NewsImage(a.image!!, Modifier.fillMaxSize(), onFailed = { failed = true })
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0.30f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f)),
                ),
            )
            Row(Modifier.align(Alignment.TopStart).padding(16.dp)) { CategoryTag(a.category) }
            SaveToggle(a, act, Modifier.align(Alignment.TopEnd).padding(8.dp), onImage = true)
            Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 20.dp, vertical = 20.dp).alpha(readAlpha(a, act))) {
                SourceLine(a, Color.White, images = act.images)
                Spacer(Modifier.height(10.dp))
                Text(
                    a.title,
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = Color.White,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    } else {
        val h = hashOf(a.feedTitle)
        val (container, content) = toneFor(h / 7)
        Box(modifier.fillMaxWidth().heightIn(min = 260.dp).clip(HeroShape).background(container).storyClick(a, act)) {
            Decor(h, content.copy(alpha = 0.10f), 240.dp, Modifier.align(Alignment.TopEnd).offset(x = 70.dp, y = (-60).dp))
            Column(Modifier.padding(24.dp).alpha(readAlpha(a, act)), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryTag(a.category, container = content.copy(alpha = 0.14f), content = content)
                    Spacer(Modifier.weight(1f))
                    SaveToggle(a, act)
                }
                SourceLine(a, content, images = act.images)
                Text(a.title, style = MaterialTheme.typography.headlineMediumEmphasized, color = content, maxLines = 5, overflow = TextOverflow.Ellipsis)
                if (a.summary.isNotBlank()) {
                    Text(a.summary, style = MaterialTheme.typography.bodyLarge, color = content.copy(alpha = 0.85f), maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

// ---- Story card: image on top, used in pairs, the Cards layout and the mosaic --------------------------------

@Composable
fun StoryCard(
    a: Article,
    act: CardActions,
    modifier: Modifier = Modifier,
    imageAspect: Float = 1.6f,
    showSummary: Boolean = true,
    titleLines: Int = 4,
    summaryLines: Int = 3,
) {
    var failed by remember(a.id) { mutableStateOf(false) }
    val hasImage = act.hasImage(a) && !failed
    val h = hashOf(a.feedTitle)
    if (hasImage) {
        Card(
            modifier = modifier.clip(CardShape).storyClick(a, act),
            shape = CardShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            Box {
                NewsImage(a.image!!, Modifier.fillMaxWidth().aspectRatio(imageAspect), onFailed = { failed = true })
                CategoryTag(a.category, Modifier.align(Alignment.BottomStart).padding(10.dp))
            }
            Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp).alpha(readAlpha(a, act))) {
                SourceLine(a, MaterialTheme.colorScheme.onSurfaceVariant, images = act.images)
                Spacer(Modifier.height(8.dp))
                Text(a.title, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = titleLines, overflow = TextOverflow.Ellipsis)
                if (showSummary && a.summary.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(a.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = summaryLines, overflow = TextOverflow.Ellipsis)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { SaveToggle(a, act) }
            }
        }
    } else {
        val (container, content) = toneFor(h / 7)
        Card(
            modifier = modifier.clip(CardShape).storyClick(a, act),
            shape = CardShape,
            colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
        ) {
            Box {
                Decor(h, content.copy(alpha = 0.10f), 130.dp, Modifier.align(Alignment.TopEnd).offset(x = 40.dp, y = (-36).dp))
                Column(Modifier.padding(start = 18.dp, end = 8.dp, top = 18.dp, bottom = 4.dp).alpha(readAlpha(a, act))) {
                    SourceLine(a, content, images = act.images)
                    Spacer(Modifier.height(10.dp))
                    Text(a.title, style = MaterialTheme.typography.titleLargeEmphasized, maxLines = titleLines + 1, overflow = TextOverflow.Ellipsis)
                    if (showSummary && a.summary.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(a.summary, style = MaterialTheme.typography.bodyMedium, color = content.copy(alpha = 0.85f), maxLines = summaryLines, overflow = TextOverflow.Ellipsis)
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        CategoryTag(a.category, container = content.copy(alpha = 0.14f), content = content)
                        Spacer(Modifier.weight(1f))
                        SaveToggle(a, act)
                    }
                }
            }
        }
    }
}

// ---- Wide card: text left, picture in an expressive shape on the right ------------------------------------

@Composable
fun WideCard(a: Article, act: CardActions, modifier: Modifier = Modifier) {
    var failed by remember(a.id) { mutableStateOf(false) }
    val hasImage = act.hasImage(a) && !failed
    val h = hashOf(a.feedTitle)
    Card(
        modifier = modifier.fillMaxWidth().clip(CardShape).storyClick(a, act),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Row(Modifier.padding(start = 18.dp, top = 16.dp, bottom = 12.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).alpha(readAlpha(a, act))) {
                SourceLine(a, MaterialTheme.colorScheme.onSurfaceVariant, images = act.images)
                Spacer(Modifier.height(8.dp))
                Text(a.title, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 4, overflow = TextOverflow.Ellipsis)
                if (a.summary.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(a.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    CategoryTag(a.category)
                    Spacer(Modifier.width(4.dp))
                    SaveToggle(a, act)
                }
            }
            Spacer(Modifier.width(12.dp))
            if (hasImage) {
                NewsImage(a.image!!, Modifier.size(124.dp).clip(MaterialShapes.Cookie9Sided.toShape()), onFailed = { failed = true })
            } else {
                Box(Modifier.size(96.dp).clip(decorShape(h)).background(toneFor(h / 7).first), contentAlignment = Alignment.Center) {
                    SourceLogo(a.feedTitle, a.logo, act.images, size = 44.dp)
                }
            }
        }
    }
}

// ---- Compact rows: segmented list ------------------------------------------------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ArticleRow(a: Article, index: Int, count: Int, act: CardActions, modifier: Modifier = Modifier) {
    var failed by remember(a.id) { mutableStateOf(false) }
    val hasImage = act.hasImage(a) && !failed
    val haptic = LocalHapticFeedback.current
    SegmentedListItem(
        onClick = { act.open(a) },
        onLongClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            act.menu(a)
        },
        colors = listColors(), shapes = ListItemDefaults.segmentedShapes(index, count),
        modifier = modifier.alpha(readAlpha(a, act)),
        leadingContent = {
            if (hasImage) {
                NewsImage(a.image!!, Modifier.size(72.dp).clip(RoundedCornerShape(18.dp)), onFailed = { failed = true })
            } else {
                SourceLogo(a.feedTitle, a.logo, act.images, size = 48.dp)
            }
        },
        overlineContent = { Text("${a.feedTitle}  ·  ${TextUtil.ago(a.published)}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = if (a.summary.isNotBlank()) {
            { Text(a.summary, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        } else null,
        trailingContent = { SaveToggle(a, act) },
    ) {
        Text(a.title, maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmallEmphasized)
    }
}

/** A run of compact rows with the expressive connected-corner shapes. */
@Composable
fun RowsBlock(items: List<Article>, act: CardActions, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        items.forEachIndexed { i, a -> ArticleRow(a, i, items.size, act) }
    }
}

// ---- Top stories carousel ----------------------------------------------------------------------------------------

@Composable
fun TopStories(items: List<Article>, act: CardActions, modifier: Modifier = Modifier, contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp)) {
    val state = rememberCarouselState { items.size }
    HorizontalUncontainedCarousel(
        state = state,
        itemWidth = 300.dp,
        itemSpacing = 10.dp,
        contentPadding = contentPadding,
        modifier = modifier.fillMaxWidth().height(320.dp),
    ) { i ->
        val a = items[i]
        CarouselStory(a, act, Modifier.fillMaxHeight().maskClip(CardShape))
    }
}

@Composable
private fun CarouselItemScope.CarouselStory(a: Article, act: CardActions, modifier: Modifier) {
    var failed by remember(a.id) { mutableStateOf(false) }
    val hasImage = act.hasImage(a) && !failed
    Box(modifier.storyClick(a, act)) {
        if (hasImage) {
            NewsImage(a.image!!, Modifier.fillMaxSize(), onFailed = { failed = true })
        } else {
            Box(Modifier.fillMaxSize().background(toneFor(hashOf(a.feedTitle) / 7).first))
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.82f))))
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp).alpha(readAlpha(a, act))) {
            SourceLine(a, Color.White, images = act.images)
            Spacer(Modifier.height(8.dp))
            Text(a.title, style = MaterialTheme.typography.titleMediumEmphasized, color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}
