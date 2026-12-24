package com.justnews.app.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.justnews.app.BuildConfig
import com.justnews.app.ui.Intents
import com.justnews.app.ui.home.BrandMark
import com.justnews.app.ui.settings.formatSize
import com.justnews.app.update.UpdateInstaller
import com.justnews.app.update.Updates
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

object Links {
    const val TELEGRAM = "https://t.me/filexFM"
    const val REPO = "https://github.com/abdulw2840/justnews"
    const val ISSUES = "$REPO/issues/new"
}

/** Lets Settings open the update dialog. */
object UpdateUi {
    val open = MutableStateFlow(false)
}

/** Pops up once per new version (after "Later" it waits in Settings), and whenever Settings asks for it. */
@Composable
fun UpdatePrompt() {
    val context = LocalContext.current
    val release by Updates.available.collectAsState()
    val asked by UpdateUi.open.collectAsState()
    var closed by remember { mutableStateOf(false) }
    val r = release
    if (r == null) {
        LaunchedEffect(asked) { if (asked) UpdateUi.open.value = false }
        return
    }
    fun answered() {
        Updates.postpone(context, r.version)
        UpdateUi.open.value = false
        closed = true
    }
    val auto = !closed && Updates.choiceShown(context) && Updates.postponed(context) != r.version
    if (!asked && !auto) return
    UpdateDialog(r, onClose = ::answered)
}

@Composable
private fun UpdateDialog(r: Updates.Release, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by UpdateInstaller.state.collectAsState()
    val cs = MaterialTheme.colorScheme
    val lines = remember(r.notes) { Updates.noteLines(r.notes) }
    val busy = state is UpdateInstaller.State.Downloading || state is UpdateInstaller.State.Installing
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        icon = { Icon(Icons.Rounded.SystemUpdate, null) },
        title = { Text("Just News ${r.version} is out") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "You have ${BuildConfig.VERSION_NAME}." + if (r.apkSize > 0) " The download is ${formatSize(r.apkSize)}." else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
                if (lines.isNotEmpty()) {
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = 240.dp).clip(RoundedCornerShape(18.dp)).background(cs.surfaceContainerHighest)
                            .verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        lines.forEachIndexed { i, l ->
                            when (l.kind) {
                                Updates.NoteLine.Kind.HEADING -> Text(
                                    l.text, style = MaterialTheme.typography.titleSmallEmphasized, color = cs.primary,
                                    modifier = Modifier.padding(top = if (i == 0) 0.dp else 8.dp),
                                )
                                Updates.NoteLine.Kind.BULLET -> Row {
                                    Text("•", style = MaterialTheme.typography.bodySmall, color = cs.primary, modifier = Modifier.width(14.dp))
                                    Text(l.text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                }
                                Updates.NoteLine.Kind.TEXT -> Text(l.text, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                when (val s = state) {
                    is UpdateInstaller.State.Downloading -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearWavyProgressIndicator(
                            progress = { if (s.total > 0) (s.done.toFloat() / s.total).coerceIn(0f, 1f) else 0f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            if (s.total > 0) "Downloading ${formatSize(s.done)} of ${formatSize(s.total)}" else "Downloading ${formatSize(s.done)}",
                            style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant,
                        )
                    }
                    UpdateInstaller.State.Installing -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LoadingIndicator(Modifier.size(36.dp))
                        Text("Handing it to Android's installer…", style = MaterialTheme.typography.bodyMedium)
                    }
                    is UpdateInstaller.State.Failed -> Text(s.message, style = MaterialTheme.typography.bodyMedium, color = cs.error)
                    UpdateInstaller.State.Idle -> Unit
                }
                TextButton(onClick = { Intents.view(context, r.page) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                    Text("Open the release page")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    if (r.apkUrl != null) UpdateInstaller.start(context, r, scope) else {
                        Intents.view(context, r.page)
                        onClose()
                    }
                },
            ) { Text(if (state is UpdateInstaller.State.Failed) "Try again" else "Update now") }
        },
        dismissButton = {
            TextButton(onClick = { if (busy) UpdateInstaller.cancel() else onClose() }) { Text(if (busy) "Cancel" else "Later") }
        },
    )
}

/**
 * Asked once, after the first stories arrived: update reminders on or off, and where news about the app is
 * posted. No update check happens before this was answered.
 */
@Composable
fun UpdateChoiceCard(modifier: Modifier = Modifier, onAnswered: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Text("Stay up to date", style = MaterialTheme.typography.titleLargeEmphasized)
            }
            Text(
                "Just News can check GitHub once a day for a new version and install it for you. Only the version number is fetched.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = {
                    Updates.setAutoCheck(context, true)
                    Updates.markChoiceShown(context)
                    scope.launch { Updates.check(context) }
                    onAnswered()
                }) { Text("Turn on") }
                FilledTonalButton(onClick = {
                    Updates.setAutoCheck(context, false)
                    Updates.markChoiceShown(context)
                    onAnswered()
                }) { Text("No thanks") }
            }
            TextButton(onClick = { Intents.view(context, Links.TELEGRAM) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                Icon(Icons.AutoMirrored.Rounded.Send, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("News about the app: @filexFM on Telegram")
            }
        }
    }
}
