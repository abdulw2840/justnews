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
    val thumb: Bitmap?,
)

class WidgetData(val stories: List<WidgetStory>, val updated: String, val refreshing: Boolean) {
    companion object {
        /** Widgets travel to the launcher in one parcel of about 1 MB, so pictures are kept small. */
        private const val MAX_STORIES = 12
        private const val THUMB_PX = 104
        private const val LOGO_PX = 48

        suspend fun load(context: Context): WidgetData = withContext(Dispatchers.IO) {
            val app = context.applicationContext as JustNewsApp
            val settings = app.settings.current()
            val muted = settings.muted
            val list = app.db.articles(ArticleFilter(), MAX_STORIES * 2)
                .filterNot { a -> muted.any { w -> a.title.contains(w, true) || a.summary.contains(w, true) } }
                .take(MAX_STORIES)
            val metered = context.getSystemService(android.net.ConnectivityManager::class.java)?.isActiveNetworkMetered ?: false
            val pictures = settings.images == ImagesMode.ALWAYS || (settings.images == ImagesMode.WIFI && !metered)
            val stories = list.map { a ->
                WidgetStory(
                    id = a.id,
                    title = a.title,
                    source = a.feedTitle,
                    ago = TextUtil.ago(a.published),
                    initial = a.feedTitle.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?",
                    logo = if (pictures && a.logo != null) bitmap(context, a.logo, LOGO_PX, crop = false)?.takeIf { it.width >= 32 } else null,
                    thumb = if (pictures && a.image != null) bitmap(context, a.image, THUMB_PX, crop = true) else null,
                )
            }
            val updated = if (settings.lastRefresh == 0L) "Not updated yet" else TextUtil.ago(settings.lastRefresh).let { if (it == "now") "Updated just now" else "Updated $it ago" }
            WidgetData(stories, updated, Widgets.isRefreshing(context))
        }

        private suspend fun bitmap(context: Context, url: String, px: Int, crop: Boolean): Bitmap? = try {
            val request = ImageRequest.Builder(context)
                .data(url)
                .size(px, px)
                .scale(if (crop) Scale.FILL else Scale.FIT)
                .allowHardware(false)
                .bitmapConfig(if (crop) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888)
                .build()
            val result = SingletonImageLoader.get(context).execute(request)
            val bmp = (result as? SuccessResult)?.image?.toBitmap()
            if (bmp == null || !crop) bmp else centerSquare(bmp, px)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

        private fun centerSquare(src: Bitmap, px: Int): Bitmap {
            val side = minOf(src.width, src.height)
            val square = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
            return if (side == px) square else Bitmap.createScaledBitmap(square, px, px, true)
        }
    }
}
