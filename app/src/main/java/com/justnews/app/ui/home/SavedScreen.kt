package com.justnews.app.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.justnews.app.data.Article
import com.justnews.app.ui.AppViewModel
import com.justnews.app.ui.common.EmptyState

@Composable
fun SavedScreen(vm: AppViewModel, bottomPadding: Dp) {
    val saved by vm.savedArticles.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val images by vm.imagesAllowed.collectAsStateWithLifecycle()
    var menuFor by remember { mutableStateOf<Article?>(null) }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val act = remember(images, settings.dimRead) {
        CardActions(images, settings.dimRead, open = { vm.open(it) }, menu = { menuFor = it }, save = { vm.toggleSaved(it) })
    }
    val list = saved

    Column(Modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection)) {
        LargeFlexibleTopAppBar(
            title = { Text("Saved", style = MaterialTheme.typography.displaySmallEmphasized) },
            subtitle = { Text(if (list == null) "" else if (list.size == 1) "1 story" else "${list.size} stories") },
            scrollBehavior = scroll,
        )
        when {
            list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
            list.isEmpty() -> EmptyState(
                Icons.Rounded.BookmarkBorder,
                "Nothing saved yet",
                "Tap the bookmark on any story to keep it here. Saved stories stay on your phone, even after their source is removed.",
            )
            else -> FeedList(
                articles = list,
                layout = settings.layout,
                act = act,
                listState = rememberLazyListState(),
                gridState = rememberLazyStaggeredGridState(),
                contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
                withTop = false,
                header = {},
            )
        }
    }
    menuFor?.let { ArticleActionsSheet(it, vm) { menuFor = null } }
}
