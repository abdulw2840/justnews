package com.justnews.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items as gridItems
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import com.justnews.app.data.Article
import com.justnews.app.data.LayoutMode
import com.justnews.app.ui.common.SectionLabel
import java.util.Calendar

private val sidePad = Modifier.padding(horizontal = 16.dp)

/** Stories grouped into time buckets for the list layout. */
private class DayGroup(val title: String, val items: List<Article>)

private fun groupByDay(articles: List<Article>, now: Long = System.currentTimeMillis()): List<DayGroup> {
    val cal = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    val today = cal.timeInMillis
    val yesterday = today - 24 * 3600_000L
    val week = today - 6 * 24 * 3600_000L
    fun bucket(t: Long) = when {
        t >= now - 3600_000L -> "Last hour"
        t >= today -> "Earlier today"
        t >= yesterday -> "Yesterday"
        t >= week -> "This week"
        else -> "Older"
    }
    val out = ArrayList<DayGroup>()
    var title: String? = null
    var current = ArrayList<Article>()
    for (a in articles) {
        val b = bucket(a.published)
        if (b != title) {
            if (title != null) out += DayGroup(title, current)
            title = b
            current = ArrayList()
        }
        current += a
    }
    if (title != null) out += DayGroup(title, current)
    return out
}

@Composable
fun FeedList(
    articles: List<Article>,
    layout: LayoutMode,
    act: CardActions,
    listState: LazyListState,
    gridState: LazyStaggeredGridState,
    contentPadding: PaddingValues,
    withTop: Boolean,
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (layout) {
        LayoutMode.MAGAZINE -> {
            val blocks = remember(articles, act.images, withTop) { Magazine.build(articles, withTop) { act.hasImage(it) } }
            LazyColumn(state = listState, contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(14.dp), modifier = modifier.fillMaxSize()) {
                item(key = "header", contentType = "header") { header() }
                items(blocks, key = { it.key }, contentType = { it::class }) { block ->
                    when (block) {
                        is MagBlock.Top -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionLabel("Top stories", Modifier.padding(horizontal = 16.dp))
                            TopStories(block.items, act)
                        }
                        is MagBlock.Hero -> HeroCard(block.a, act, sidePad)
                        is MagBlock.Duo -> Row(sidePad.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            StoryCard(block.a, act, Modifier.weight(1f).fillMaxHeight(), imageAspect = 1.15f, showSummary = false, titleLines = 4)
                            if (block.b != null) {
                                StoryCard(block.b, act, Modifier.weight(1f).fillMaxHeight(), imageAspect = 1.15f, showSummary = false, titleLines = 4)
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                        is MagBlock.Wide -> WideCard(block.a, act, sidePad)
                        is MagBlock.Rows -> RowsBlock(block.items, act, sidePad)
                    }
                }
                item(key = "footer", contentType = "footer") { Footer(articles.size) }
            }
        }
        LayoutMode.CARDS -> LazyColumn(state = listState, contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(14.dp), modifier = modifier.fillMaxSize()) {
            item(key = "header", contentType = "header") { header() }
            items(articles, key = { it.id }, contentType = { "card" }) { a -> StoryCard(a, act, sidePad, imageAspect = 1.75f) }
            item(key = "footer", contentType = "footer") { Footer(articles.size) }
        }
        LayoutMode.GRID -> LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(2),
            state = gridState,
            contentPadding = PaddingValues(
                start = 16.dp + contentPadding.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
                end = 16.dp + contentPadding.calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding(),
            ),
            verticalItemSpacing = 12.dp,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = modifier.fillMaxSize(),
        ) {
            item(key = "header", span = StaggeredGridItemSpan.FullLine, contentType = "header") {
                // The grid pads its sides; the header spans the full width again.
                Box(
                    Modifier.layout { measurable, constraints ->
                        val extra = 32.dp.roundToPx()
                        val placeable = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + extra, maxWidth = constraints.maxWidth + extra))
                        layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
                    },
                ) { header() }
            }
            gridItems(articles, key = { it.id }, contentType = { "tile" }) { a ->
                val aspect = when ((a.id and 3).toInt()) {
                    0 -> 1.0f
                    1 -> 1.3f
                    2 -> 0.85f
                    else -> 1.55f
                }
                StoryCard(a, act, Modifier.fillMaxWidth(), imageAspect = aspect, showSummary = false, titleLines = 5)
            }
            item(key = "footer", span = StaggeredGridItemSpan.FullLine, contentType = "footer") { Footer(articles.size) }
        }
        LayoutMode.LIST -> {
            val groups = remember(articles) { groupByDay(articles) }
            LazyColumn(state = listState, contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap), modifier = modifier.fillMaxSize()) {
                item(key = "header", contentType = "header") { header() }
                groups.forEach { g ->
                    item(key = "g-${g.title}", contentType = "label") {
                        SectionLabel(g.title, Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp))
                    }
                    itemsIndexed(g.items, key = { _, a -> a.id }, contentType = { _, _ -> "row" }) { i, a ->
                        ArticleRow(a, i, g.items.size, act, sidePad)
                    }
                }
                item(key = "footer", contentType = "footer") { Footer(articles.size) }
            }
        }
    }
}

@Composable
private fun Footer(count: Int) {
    Box(Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
        Text(
            if (count == 1) "1 story" else "$count stories",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
