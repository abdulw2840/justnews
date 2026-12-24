package com.justnews.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.justnews.app.data.TextUtil
import com.justnews.app.ui.AppViewModel
import com.justnews.app.ui.common.listColors

private class Promise(val title: String, val body: String)

/** What the app does and does not do. Every line here is true of the code, and the host list is generated live. */
@Composable
fun PrivacyScreen(vm: AppViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val feeds by vm.feeds.collectAsStateWithLifecycle()
    val hosts = remember(feeds) { feeds.filter { it.enabled }.map { TextUtil.host(it.url) }.distinct().sorted() }
    val promises = listOf(
        Promise("No accounts, no analytics", "There is no sign-in, no ads, no analytics and no crash reporter. Nothing about you is collected, because nothing is sent anywhere except the requests below."),
        Promise("Talks only to your sources", "Just News connects to the websites you subscribe to and the story pages they link to. The only other address is GitHub, for the optional daily update check. It has no server of its own."),
        Promise("Quiet requests", "Requests carry no cookies and no referrer, use secure connections only, and look like an ordinary mobile browser."),
        Promise("Clean links", "Tracking parameters like utm_ and fbclid are cut from every story link. So far: ${settings.strippedTotal} removed."),
        Promise("Nothing runs from a page", "Stories are drawn natively. No page script, frame or tracker is ever executed while you read."),
        Promise("Stays on your phone", "Stories, saved items, settings and read history live in the app's private storage. Cloud backup is switched off."),
        Promise("Almost no permissions", "Network access, the scheduling permissions Android needs to refresh in the background, and permission to install its own updates when you tap Update. No location, contacts, storage, camera, microphone or notifications."),
    )

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp,
                bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 32.dp,
                start = 16.dp, end = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            item {
                Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    FilledTonalIconButton(onClick = { vm.pop() }, shapes = IconButtonDefaults.shapes()) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    Column(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(
                            Modifier.size(132.dp).clip(MaterialShapes.SoftBurst.toShape()).background(MaterialTheme.colorScheme.tertiaryContainer),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Shield, null, Modifier.size(60.dp), tint = MaterialTheme.colorScheme.onTertiaryContainer) }
                        Text("Private by design", style = MaterialTheme.typography.displaySmallEmphasized, textAlign = TextAlign.Center)
                        Text(
                            "Reading the news shouldn't mean being read. Here is exactly what Just News does.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            promises.forEachIndexed { i, p ->
                item(key = "p$i") {
                    SegmentedListItem(
                        colors = listColors(), shapes = ListItemDefaults.segmentedShapes(i, promises.size),
                        leadingContent = {
                            Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        },
                        supportingContent = { Text(p.body) },
                        verticalAlignment = Alignment.Top,
                    ) { Text(p.title, style = MaterialTheme.typography.titleMediumEmphasized) }
                }
            }
            item {
                Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Servers it contacts (${hosts.size})", style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.padding(horizontal = 8.dp))
                    Text(
                        "Generated from your active sources. Pictures come from the same publishers' servers, unless you turn pictures off. When a feed has no picture, the top of the story's own page is read to find one. Source logos come from each source's own website.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        hosts.forEach { h -> AssistChip(onClick = {}, label = { Text(h) }) }
                    }
                }
            }
        }
    }
}
