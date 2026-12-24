package com.justnews.app.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.map
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.CircularProgressIndicator
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.components.CircleIconButton
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.justnews.app.MainActivity
import com.justnews.app.R
import com.justnews.app.data.RefreshWorker

/** Home-screen widget: the newest headlines as a scrollable stack of cards, with a refresh button. */
class HeadlinesWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = WidgetData.load(context)
        provideContent {
            // Glance keeps this session alive between updates, so the stories are reloaded here whenever
            // stored stories change or a refresh starts or ends, not only when the session begins.
            val data by androidx.compose.runtime.remember { Widgets.dataFlow(context) }.collectAsState(initial)
            GlanceTheme { Content(context, data) }
        }
    }
}

class HeadlinesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HeadlinesWidget()
}

/** The refresh button: shows the spinner at once, then refreshes in the background and redraws. */
class RefreshFromWidget : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        Widgets.setRefreshing(context, true)
        HeadlinesWidget().updateAll(context)
        val request = OneTimeWorkRequestBuilder<RefreshWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("widget-refresh", ExistingWorkPolicy.REPLACE, request)
    }
}

object Widgets {
    const val ACTION_OPEN_ARTICLE = "com.justnews.app.OPEN_ARTICLE"
    const val EXTRA_ARTICLE_ID = "article_id"
    private const val STUCK_AFTER = 3 * 60_000L

    private fun prefs(c: Context) = c.getSharedPreferences("widget", Context.MODE_PRIVATE)

    private val signal = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST)

    fun setRefreshing(c: Context, on: Boolean) {
        prefs(c).edit().putLong("refreshing_since", if (on) System.currentTimeMillis() else 0L).commit()
        signal.tryEmit(Unit)
    }

    /** Fresh widget data every time stories change or the refresh state flips. */
    fun dataFlow(context: Context): kotlinx.coroutines.flow.Flow<WidgetData> {
        val app = context.applicationContext as com.justnews.app.JustNewsApp
        return kotlinx.coroutines.flow.merge(signal, app.db.changes)
            .conflate()
            .map { WidgetData.load(context) }
    }

    fun isRefreshing(c: Context): Boolean {
        val since = prefs(c).getLong("refreshing_since", 0L)
        return since > 0 && System.currentTimeMillis() - since < STUCK_AFTER
    }

    /** Redraws every Just News widget on the home screen. Never throws. */
    suspend fun updateAll(context: Context) {
        signal.tryEmit(Unit)
        try {
            HeadlinesWidget().updateAll(context)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Throwable) {
        }
    }

    fun openArticleIntent(context: Context, id: Long): Intent =
        Intent(context, MainActivity::class.java)
            .setAction(ACTION_OPEN_ARTICLE)
            .setData(Uri.parse("justnews://article/$id"))
            .putExtra(EXTRA_ARTICLE_ID, id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
}

@Composable
private fun Content(context: Context, data: WidgetData) {
    val colors = GlanceTheme.colors
    Column(
        GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(26.dp).background(colors.widgetBackground).padding(10.dp),
    ) {
        Row(
            GlanceModifier.fillMaxWidth().padding(start = 4.dp, end = 2.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                GlanceModifier.size(34.dp).cornerRadius(17.dp).background(ColorProvider(Color(0xFF15142F)))
                    .clickable(actionStartActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))),
                contentAlignment = Alignment.Center,
            ) {
                Image(ImageProvider(R.drawable.ic_brand_glyph), "Just News", GlanceModifier.size(34.dp))
            }
            Spacer(GlanceModifier.width(10.dp))
            Column(
                GlanceModifier.defaultWeight()
                    .clickable(actionStartActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))),
            ) {
                Text("Just News", style = TextStyle(color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                Text(data.updated, style = TextStyle(color = colors.onSurfaceVariant, fontSize = 12.sp), maxLines = 1)
            }
            if (data.refreshing) {
                Box(GlanceModifier.size(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(GlanceModifier.size(26.dp), color = colors.primary)
                }
            } else {
                CircleIconButton(
                    imageProvider = ImageProvider(R.drawable.ic_widget_refresh),
                    contentDescription = "Refresh",
                    onClick = actionRunCallback<RefreshFromWidget>(),
                    backgroundColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                )
            }
        }
        if (data.stories.isEmpty()) {
            Box(
                GlanceModifier.fillMaxSize().cornerRadius(20.dp).background(colors.surface).padding(16.dp)
                    .clickable(actionStartActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))),
                contentAlignment = Alignment.Center,
            ) {
                Text("Open Just News to load today's stories", style = TextStyle(color = colors.onSurfaceVariant, fontSize = 14.sp))
            }
        } else {
            LazyColumn(GlanceModifier.fillMaxSize()) {
                // Glance only accepts non-negative ids below 2^62; story ids are 64-bit hashes.
                items(data.stories, itemId = { it.id and 0x3FFFFFFFFFFFFFFFL }) { s -> StoryCard(context, s) }
            }
        }
    }
}

@Composable
private fun StoryCard(context: Context, s: WidgetStory) {
    val colors = GlanceTheme.colors
    Column(GlanceModifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Row(
            GlanceModifier.fillMaxWidth().cornerRadius(20.dp).background(colors.surface).padding(10.dp)
                .clickable(actionStartActivity(Widgets.openArticleIntent(context, s.id))),
            verticalAlignment = Alignment.Top,
        ) {
            Logo(s)
            Spacer(GlanceModifier.width(10.dp))
            Column(GlanceModifier.defaultWeight()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.source, style = TextStyle(color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                    Text("  ·  ${s.ago}", style = TextStyle(color = colors.onSurfaceVariant, fontSize = 12.sp), maxLines = 1)
                }
                Spacer(GlanceModifier.height(2.dp))
                Text(s.title, style = TextStyle(color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium), maxLines = 3)
            }
            s.thumb?.let { bmp ->
                Spacer(GlanceModifier.width(10.dp))
                Image(ImageProvider(bmp), null, GlanceModifier.size(58.dp).cornerRadius(14.dp), contentScale = ContentScale.Crop)
            }
        }
    }
}

@Composable
private fun Logo(s: WidgetStory) {
    val colors = GlanceTheme.colors
    val logo: Bitmap? = s.logo
    if (logo != null) {
        Box(GlanceModifier.size(28.dp).cornerRadius(9.dp).background(ColorProvider(Color.White)), contentAlignment = Alignment.Center) {
            Image(ImageProvider(logo), s.source, GlanceModifier.size(24.dp), contentScale = ContentScale.Fit)
        }
    } else {
        Box(GlanceModifier.size(28.dp).cornerRadius(14.dp).background(colors.secondaryContainer), contentAlignment = Alignment.Center) {
            Text(s.initial, style = TextStyle(color = colors.onSecondaryContainer, fontSize = 13.sp, fontWeight = FontWeight.Bold))
        }
    }
}
