package com.justnews.app.widget

import android.content.Context
import android.graphics.Bitmap
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.request.bitmapConfig
import coil3.size.Scale
import coil3.toBitmap
import com.justnews.app.JustNewsApp
import com.justnews.app.data.ArticleFilter
import com.justnews.app.data.Categories
import com.justnews.app.data.ImagesMode
import com.justnews.app.data.TextUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class WidgetStory(
    val id: Long,
    val title: String,
    val source: String,
    val ago: String,
    val initial: String,
    val logo: Bitmap?,
)

/** What the widget shows, read from the stored stories and the widget choices in Settings. */
class WidgetData(
    val stories: List<WidgetStory>,
    val subtitle: String,
    val refreshing: Boolean,
    /** Lines per headline: 2 (short) or 3 (full). */
    val lines: Int,
    /** True when the user narrowed the widget down (categories or unread only). */
    val filtered: Boolean,
) {
    companion object {
        private const val LOGO_PX = 48

        suspend fun load(context: Context): WidgetData = withContext(Dispatchers.IO) {
            val app = context.applicationContext as JustNewsApp
            val s = app.settings.current()
            val count = s.widgetCount.coerceIn(4, 30)
            val categories = s.widgetCategories
            val list = app.db.articles(ArticleFilter(categories = categories, unreadOnly = s.widgetUnreadOnly), count * 2)
                .filterNot { a -> s.muted.any { w -> a.title.contains(w, true) || a.summary.contains(w, true) } }
                .take(count)
            val metered = context.getSystemService(android.net.ConnectivityManager::class.java)?.isActiveNetworkMetered ?: false
            val pictures = s.images == ImagesMode.ALWAYS || (s.images == ImagesMode.WIFI && !metered)
            val logos = pictures && s.widgetLogos
            // One decoded logo per source, shared by all its cards: the widget travels to the launcher in one small parcel.
            val logoCache = HashMap<String, Bitmap?>()
            val stories = list.map { a ->
                WidgetStory(
                    id = a.id,
                    title = a.title,
                    source = a.feedTitle,
                    ago = TextUtil.ago(a.published),
                    initial = a.feedTitle.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?",
                    logo = a.logo?.takeIf { logos }?.let { url -> logoCache.getOrPut(url) { logo(context, url) } },
                )
            }
            val updated = if (s.lastRefresh == 0L) "Not updated yet" else TextUtil.ago(s.lastRefresh).let { if (it == "now") "Updated just now" else "Updated $it ago" }
            val ordered = categories.sortedBy { c -> Categories.defaults.indexOf(c).let { if (it < 0) Int.MAX_VALUE else it } }
            val scope = when {
                ordered.isEmpty() -> null
                ordered.size <= 2 -> ordered.joinToString(", ")
                else -> ordered.take(2).joinToString(", ") + " +" + (ordered.size - 2)
            }
            WidgetData(
                stories = stories,
                subtitle = listOfNotNull(scope, updated).joinToString("  ·  "),
                refreshing = Widgets.isRefreshing(context),
                lines = if (s.widgetLines == 2) 2 else 3,
                filtered = categories.isNotEmpty() || s.widgetUnreadOnly,
            )
        }

        private suspend fun logo(context: Context, url: String): Bitmap? = try {
            val request = ImageRequest.Builder(context)
                .data(url)
                .size(LOGO_PX, LOGO_PX)
                .scale(Scale.FIT)
                .allowHardware(false)
                .bitmapConfig(Bitmap.Config.ARGB_8888)
                .build()
            ((SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap())
                // Tiny favicons look blurry: the letter badge is nicer.
                ?.takeIf { it.width >= 32 }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
}
