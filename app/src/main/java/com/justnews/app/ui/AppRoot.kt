package com.justnews.app.ui

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.FloatingToolbarExitDirection
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.justnews.app.ui.home.SavedScreen
import com.justnews.app.ui.home.TodayScreen
import com.justnews.app.ui.reader.ReaderScreen
import com.justnews.app.ui.settings.PrivacyScreen
import com.justnews.app.ui.settings.SettingsScreen
import com.justnews.app.ui.sources.SourcesScreen
import com.justnews.app.ui.theme.JustNewsTheme
import com.justnews.app.ui.theme.isDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AppRoot(vm: AppViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    JustNewsTheme(settings) {
        val dark = isDark(settings)
        val activity = LocalActivity.current as? ComponentActivity
        DisposableEffect(dark) {
            activity?.enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark },
                navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark },
            )
            onDispose {}
        }

        val snackbar = remember { SnackbarHostState() }
        val context = LocalContext.current
        LaunchedEffect(Unit) {
            vm.events.collect { e ->
                when (e) {
                    is UiEvent.Message -> launch {
                        snackbar.currentSnackbarData?.dismiss()
                        snackbar.showSnackbar(e.text, duration = SnackbarDuration.Short)
                    }
                    is UiEvent.OpenUrl -> Intents.view(context, e.url)
                }
            }
        }

        // Refresh when the app comes to the front, then on the chosen interval while it stays there.
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(settings.refreshMinutes) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.onForeground()
                val minutes = settings.refreshMinutes
                if (minutes > 0) {
                    while (true) {
                        delay(minutes * 60_000L)
                        vm.timedRefresh()
                    }
                }
            }
        }

        val stack by vm.stack.collectAsStateWithLifecycle()
        val tab by vm.tab.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) { com.justnews.app.update.Updates.checkIfDue(context.applicationContext) }

        Box(Modifier.fillMaxSize()) {
            Shell(vm, snackbar)
            Overlay(vm, stack.lastOrNull())
        }
        com.justnews.app.ui.update.UpdatePrompt()
        BackHandler(enabled = stack.isEmpty() && tab != Tab.TODAY) { vm.tab.value = Tab.TODAY }
        BackHandler(enabled = stack.isNotEmpty()) { vm.pop() }
    }
}

@Composable
private fun Overlay(vm: AppViewModel, route: Route?) {
    val slide = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val fade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    AnimatedContent(
        targetState = route,
        transitionSpec = {
            when {
                initialState == null -> (slideInHorizontally(slide) { it / 3 } + fadeIn(fade)) togetherWith ExitTransition.None
                targetState == null -> EnterTransition.None togetherWith (slideOutHorizontally(slide) { it / 3 } + fadeOut(fade))
                else -> fadeIn(fade) togetherWith fadeOut(fade)
            }
        },
        contentKey = { it?.let { r -> r::class } },
        label = "route",
    ) { r ->
        when (r) {
            is Route.Reader -> ReaderScreen(vm)
            Route.Privacy -> PrivacyScreen(vm)
            null -> Box(Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun Shell(vm: AppViewModel, snackbar: SnackbarHostState) {
    val tab by vm.tab.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val toolbarScroll = FloatingToolbarDefaults.exitAlwaysScrollBehavior(exitDirection = FloatingToolbarExitDirection.Bottom)
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = navBottom + 112.dp
    val holder = rememberSaveableStateHolder()
    val fadeSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(toolbarScroll),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = 76.dp)) },
    ) { _ ->
        Box(Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn(fadeSpec) togetherWith fadeOut(fadeSpec) },
                label = "tab",
                modifier = Modifier.fillMaxSize(),
            ) { t ->
                holder.SaveableStateProvider(t.name) {
                    when (t) {
                        Tab.TODAY -> TodayScreen(vm, bottomPadding)
                        Tab.SOURCES -> SourcesScreen(vm, bottomPadding)
                        Tab.SAVED -> SavedScreen(vm, bottomPadding)
                        Tab.SETTINGS -> SettingsScreen(vm, bottomPadding)
                    }
                }
            }

            HorizontalFloatingToolbar(
                expanded = true,
                scrollBehavior = toolbarScroll,
                colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = navBottom + FloatingToolbarDefaults.ScreenOffset),
            ) {
                Tab.entries.forEach { t ->
                    IconToggleButton(
                        checked = tab == t,
                        onCheckedChange = { vm.tab.value = t },
                        shapes = IconButtonDefaults.toggleableShapes(),
                        colors = IconButtonDefaults.iconToggleButtonColors(
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            checkedContainerColor = MaterialTheme.colorScheme.primary,
                            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) { Icon(tabIcon(t), t.label) }
                }
                AnimatedVisibility(
                    visible = tab == Tab.TODAY || tab == Tab.SOURCES,
                    enter = fadeIn() + expandHorizontally(),
                    exit = fadeOut() + shrinkHorizontally(),
                ) {
                    FilledIconButton(
                        onClick = { if (tab == Tab.TODAY) vm.refresh() else vm.addSourceOpen.value = true },
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary,
                        ),
                    ) {
                        if (tab == Tab.TODAY && busy) {
                            LoadingIndicator(Modifier.size(28.dp), color = MaterialTheme.colorScheme.onTertiary)
                        } else {
                            Icon(if (tab == Tab.TODAY) Icons.Rounded.Refresh else Icons.Rounded.Add, if (tab == Tab.TODAY) "Refresh" else "Add source")
                        }
                    }
                }
            }
        }
    }
}

private fun tabIcon(t: Tab) = when (t) {
    Tab.TODAY -> Icons.Rounded.Newspaper
    Tab.SOURCES -> Icons.Rounded.RssFeed
    Tab.SAVED -> Icons.Rounded.Bookmarks
    Tab.SETTINGS -> Icons.Rounded.Settings
}
