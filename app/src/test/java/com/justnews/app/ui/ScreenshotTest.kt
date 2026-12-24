package com.justnews.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import android.widget.FrameLayout
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.compose
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.test.FakeImageLoaderEngine
import com.justnews.app.JustNewsApp
import com.justnews.app.data.LayoutMode
import com.justnews.app.data.LinkCleaner
import com.justnews.app.data.ParsedItem
import com.justnews.app.data.Settings
import com.justnews.app.data.ThemeMode
import com.justnews.app.update.Updates
import com.justnews.app.widget.HeadlinesWidget
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Demo sources and stories: all invented, so no real outlet is shown next to a made-up headline. */
private class DemoSource(val title: String, val category: String, val color: Int)

private val demoSources = listOf(
    DemoSource("The Morning Ledger", "World", 0xFF1F4FA8.toInt()),
    DemoSource("Meridian Post", "Geopolitics", 0xFF7A2E8E.toInt()),
    DemoSource("Circuit Weekly", "Tech", 0xFF0E8A6E.toInt()),
    DemoSource("Orbit Review", "Science", 0xFF283593.toInt()),
    DemoSource("Harbour Business", "Business", 0xFFB4512A.toInt()),
    DemoSource("Field & Goal", "Sports", 0xFF2E7D32.toInt()),
    DemoSource("The Long Read Co.", "Culture", 0xFF8D3B48.toInt()),
    DemoSource("Kitchen Table Health", "Health", 0xFF00838F.toInt()),
    DemoSource("Pixel Arcade", "Gaming", 0xFF6A1B9A.toInt()),
)

private class Seed(val source: Int, val title: String, val summary: String, val image: Int?, val minutesAgo: Int, val read: Boolean = false, val saved: Boolean = false)

private val seeds = listOf(
    Seed(0, "Night trains return to Europe as demand for slow travel soars", "Operators are adding sleeper routes for the first time in decades, and many sell out weeks ahead.", 0, 6),
    Seed(1, "Island nations push for a binding ocean treaty at this week's summit", "Delegates say a deal on shipping lanes and fishing limits is closer than at any point in years.", 1, 18),
    Seed(2, "The quiet revolution in phone batteries is finally here", "New chemistry promises two-day phones without making them any thicker.", 2, 29),
    Seed(3, "A bright comet will be visible to the naked eye next week", "Astronomers expect it to be easiest to spot just after sunset, low in the west.", 3, 37),
    Seed(4, "Small shops win back customers with in-store repair counters", "Fixing instead of replacing has become a reason to visit the high street again.", 4, 52),
    Seed(5, "Underdogs book a place in the final after a late comeback", "Two goals in the last ten minutes turned the semi-final on its head.", 5, 64, saved = true),
    Seed(6, "Why old libraries are becoming the busiest places in town", "Quiet rooms, free heat and good wifi: a new generation is discovering them.", 6, 80),
    Seed(7, "Ten minutes of morning daylight improves sleep, study finds", "Researchers followed four thousand adults through a full winter.", 7, 95),
    Seed(8, "A cozy fishing game becomes the surprise hit of the winter", "", 0, 110),
    Seed(0, "City trials car-free Sundays and finds shops busier than ever", "Footfall rose by a fifth on the days the centre closed to traffic.", 1, 130, read = true),
    Seed(2, "Open-source maps now cover more roads than any paid service", "Volunteers added a million kilometres in a single year.", 2, 150),
    Seed(3, "Deep-sea robots map a coral reef nobody knew existed", "The reef stretches for more than forty kilometres along a hidden ridge.", 3, 170),
    Seed(1, "Trade corridor talks resume with new guarantees on ports", "Both sides agreed to an independent monitor for the first time.", null, 190),
    Seed(4, "Four-day week pilots end with most firms choosing to stay", "Productivity held steady while staff turnover fell sharply.", 4, 220),
    Seed(5, "The marathon that runs through five countries in one day", "Runners cross four borders before lunch.", 5, 250),
    Seed(6, "The return of the handwritten letter", "Stationery sales are up for a third straight year.", null, 280, saved = true),
    Seed(7, "A simple test spots vitamin deficiency from a single drop", "", 6, 320),
    Seed(8, "Retro handhelds are back, and they're better than you remember", "Modern screens and batteries in the shells we grew up with.", 7, 360),
    Seed(2, "How your phone's camera learned to see in the dark", "Dozens of frames, merged in a fraction of a second.", 0, 420),
    Seed(0, "Rail strike called off after overnight agreement", "Services will run normally from tomorrow morning.", null, 480),
    Seed(3, "Bees can count, and other things we learned this year", "A look back at the most surprising findings.", 1, 560),
    Seed(4, "Coffee prices ease as harvests recover", "Roasters expect shelf prices to follow within months.", 2, 640),
    Seed(6, "Inside the workshop that still makes pianos by hand", "Each one takes almost a year to finish.", 3, 760),
    Seed(5, "Cycling's new climbers are rewriting the record books", "", 4, 900),
    Seed(1, "What a warmer Arctic means for the world's shipping routes", "A northern passage could cut journeys by ten days.", 5, 1100),
    Seed(7, "The best stretches for people who sit all day", "Five moves, five minutes, no equipment.", 6, 1300),
)

private val articleHtml = """
<p>Operators across the continent are adding sleeper routes for the first time in decades, and many of the new services sell out weeks ahead. Travellers say the appeal is simple: <b>board after dinner, wake up in another country</b>.</p>
<p>"People want the journey to be part of the trip again," said one route planner. "A night train gives you a hotel and a ticket in one."</p>
<h2>Where the new lines run</h2>
<ul><li>Coast to the mountains, three nights a week</li><li>Capital to capital, daily from spring</li><li>A seasonal line to the northern lakes</li></ul>
<blockquote>The fastest growth is among people who have never taken a sleeper before.</blockquote>
<p>Carriages are being refitted with private cabins, quieter couplings and proper breakfasts. Operators say the next challenge is keeping prices close to a budget flight.</p>
<p>More routes are expected to be announced in the new year, with booking opening in February.</p>
""".trimIndent()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private lateinit var app: JustNewsApp
    private lateinit var vm: AppViewModel
    private var firstArticleId = 0L
    private val outDir = File("build/screenshots").apply { mkdirs() }

    private val palettes = listOf(
        intArrayOf(0xFF3B5BDB.toInt(), 0xFF9775FA.toInt()), intArrayOf(0xFF0CA678.toInt(), 0xFF74C0FC.toInt()),
        intArrayOf(0xFFF76707.toInt(), 0xFFFCC419.toInt()), intArrayOf(0xFFE64980.toInt(), 0xFFFF8787.toInt()),
        intArrayOf(0xFF1C7ED6.toInt(), 0xFF3BC9DB.toInt()), intArrayOf(0xFF5F3DC4.toInt(), 0xFFF06595.toInt()),
        intArrayOf(0xFF2B8A3E.toInt(), 0xFFC0EB75.toInt()), intArrayOf(0xFF364FC7.toInt(), 0xFF22B8CF.toInt()),
    )

    /** A small landscape illustration: sky gradient, a sun and two hills. */
    private fun illustration(i: Int): Bitmap {
        val (a, b) = palettes[i % palettes.size].let { it[0] to it[1] }
        val bmp = Bitmap.createBitmap(800, 500, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, 0f, 0f, 500f, b, a, Shader.TileMode.CLAMP) }
        c.drawRect(0f, 0f, 800f, 500f, p)
        p.shader = null
        p.color = 0x66FFFFFF
        c.drawCircle(560f + (i % 3) * 60f, 170f, 90f, p)
        p.color = (a and 0x00FFFFFF) or 0xCC000000.toInt()
        c.drawPath(Path().apply { moveTo(0f, 380f); quadTo(220f, 250f, 460f, 360f); quadTo(640f, 430f, 800f, 330f); lineTo(800f, 500f); lineTo(0f, 500f); close() }, p)
        p.color = 0x55000000
        c.drawPath(Path().apply { moveTo(0f, 440f); quadTo(300f, 360f, 560f, 450f); quadTo(700f, 490f, 800f, 430f); lineTo(800f, 500f); lineTo(0f, 500f); close() }, p)
        return bmp
    }

    /** A made-up masthead logo: the source's initial on its colour. */
    private fun logo(s: DemoSource): Bitmap {
        val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = s.color }
        c.drawRoundRect(0f, 0f, 128f, 128f, 28f, 28f, p)
        p.color = 0xFFFFFFFF.toInt()
        p.textSize = 82f
        p.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        p.textAlign = Paint.Align.CENTER
        c.drawText(s.title.removePrefix("The ").take(1), 64f, 93f, p)
        return bmp
    }

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        val engine = FakeImageLoaderEngine.Builder().apply {
            for (i in palettes.indices) intercept({ it.toString().endsWith("/pic/$i") }, illustration(i).asImage())
            demoSources.forEachIndexed { i, s -> intercept({ it.toString().endsWith("/logo/$i") }, logo(s).asImage()) }
            default(illustration(0).asImage())
        }.build()
        SingletonImageLoader.setUnsafe(ImageLoader.Builder(app).components { add(engine) }.build())

        val now = System.currentTimeMillis()
        runBlocking { app.settings.update { Settings(lastRefresh = now - 4 * 60_000L, refreshOnOpen = false, refreshMinutes = 0, fullText = false, findPictures = false, countryAsked = true) } }
        Updates.markChoiceShown(app)
        Updates.setAutoCheck(app, false)

        val ids = demoSources.mapIndexed { i, s ->
            val id = app.db.addFeed("https://demo${i}.example/feed", s.title, "https://demo$i.example/", s.category)
            app.db.setFeedIcon(id, "https://demo$i.example/logo/$i")
            id
        }
        seeds.forEachIndexed { i, s ->
            val link = "https://demo${s.source}.example/story/$i"
            val item = ParsedItem(
                guid = null, title = s.title, link = link, summary = s.summary,
                content = if (i == 0) articleHtml else null, author = if (i % 3 == 0) "Staff writer" else null,
                published = now - s.minutesAgo * 60_000L, image = s.image?.let { "https://demo${s.source}.example/pic/$it" }, strippedParams = 0,
            )
            app.db.insertArticles(ids[s.source], listOf(item), now, 0)
            val id = LinkCleaner.idFor(link)
            if (i == 0) firstArticleId = id
            if (s.read) app.db.setRead(listOf(id), true)
            if (s.saved) app.db.setSaved(id, true)
        }
        app.db.feeds().forEachIndexed { i, f -> app.db.saveFeedResult(f.id, null, null, null, null, now - (i + 1) * 60_000L) }
        vm = AppViewModel(app)
    }

    private fun ready(): Boolean = when (vm.tab.value) {
        Tab.TODAY -> vm.articles.value != null
        Tab.SOURCES -> vm.feeds.value.isNotEmpty()
        Tab.SAVED -> vm.savedArticles.value != null
        Tab.SETTINGS -> true
    }

    private fun settle() {
        rule.waitForIdle()
        repeat(8) {
            Thread.sleep(100)
            rule.waitForIdle()
        }
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()
    }

    private fun save(name: String) {
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun shot(name: String, prepare: () -> Unit = {}) {
        prepare()
        rule.setContent { AppRoot(vm) }
        rule.waitUntil(20_000) { ready() }
        settle()
        save(name)
    }

    private fun look(mode: LayoutMode, theme: ThemeMode = ThemeMode.LIGHT) = runBlocking {
        app.settings.update { it.copy(layout = mode, theme = theme) }
    }

    @Test fun today_magazine_light() = shot("01-today-magazine-light") { look(LayoutMode.MAGAZINE) }
    @Test fun today_magazine_dark() = shot("02-today-magazine-dark") { look(LayoutMode.MAGAZINE, ThemeMode.DARK) }
    @Test fun today_cards() = shot("03-today-cards") { look(LayoutMode.CARDS) }
    @Test fun today_mosaic() = shot("04-today-mosaic") { look(LayoutMode.GRID) }
    @Test fun today_list() = shot("05-today-list") { look(LayoutMode.LIST) }
    @Test fun sources() = shot("06-sources") { look(LayoutMode.MAGAZINE); vm.tab.value = Tab.SOURCES }
    @Test fun saved() = shot("07-saved") { look(LayoutMode.MAGAZINE); vm.tab.value = Tab.SAVED }
    @Test fun settings() = shot("08-settings") { look(LayoutMode.MAGAZINE); vm.tab.value = Tab.SETTINGS }
    @Test fun privacy() = shot("09-privacy") { look(LayoutMode.MAGAZINE); vm.push(Route.Privacy) }
    @Test fun reader() = shot("10-reader") {
        look(LayoutMode.MAGAZINE)
        vm.open(runBlocking { app.repo.article(firstArticleId) }!!)
    }
    @Test fun reader_dark() = shot("11-reader-dark") {
        look(LayoutMode.MAGAZINE, ThemeMode.DARK)
        vm.open(runBlocking { app.repo.article(firstArticleId) }!!)
    }

    @Test
    fun updateChoiceCard() {
        app.getSharedPreferences("updates", 0).edit().clear().apply()
        shot("12-update-choice") { look(LayoutMode.MAGAZINE) }
    }

    @Test
    fun aboutSection() {
        look(LayoutMode.MAGAZINE)
        vm.tab.value = Tab.SETTINGS
        rule.setContent { AppRoot(vm) }
        settle()
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("Check now"))
        rule.waitForIdle()
        rule.onNodeWithText("Check now").assertExists()
        save("15-about")
    }

    @Test
    fun filterSheetOpens() {
        look(LayoutMode.MAGAZINE)
        rule.setContent { AppRoot(vm) }
        rule.waitUntil(20_000) { vm.articles.value != null }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Filters").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Hide stories containing").assertExists()
    }

    @Test
    fun categoryChangeAndDiscoverRender() {
        look(LayoutMode.MAGAZINE)
        rule.setContent { AppRoot(vm) }
        rule.waitUntil(20_000) { vm.articles.value != null }
        rule.waitForIdle()
        rule.onNodeWithText("Geopolitics").performClick()
        rule.waitForIdle()
        vm.tab.value = Tab.SOURCES
        rule.waitForIdle()
        rule.onNodeWithText("Discover", substring = true).performClick()
        rule.waitForIdle()
    }

    private fun collectionItems(rv: android.widget.RemoteViews): android.widget.RemoteViews.RemoteCollectionItems? {
        val field = android.widget.RemoteViews::class.java.getDeclaredField("mActions").apply { isAccessible = true }
        for (action in (field.get(rv) as? List<*>).orEmpty()) {
            if (action == null) continue
            val f = action.javaClass.declaredFields.firstOrNull { it.type == android.widget.RemoteViews.RemoteCollectionItems::class.java } ?: continue
            f.isAccessible = true
            return f.get(action) as? android.widget.RemoteViews.RemoteCollectionItems
        }
        return null
    }

    private fun findList(v: View): android.widget.AbsListView? {
        if (v is android.widget.AbsListView) return v
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) findList(v.getChildAt(i))?.let { return it }
        return null
    }

    /**
     * The real home-screen widget, built by Glance and drawn the way a launcher would. Android 13's widget
     * framework is used because newer ones only attach list rows inside a real launcher.
     */
    @Test
    @Config(sdk = [33])
    fun widget() {
        val density = app.resources.displayMetrics.density
        for ((name, w, h) in listOf(Triple("13-widget", 340, 380), Triple("14-widget-small", 300, 230))) {
            val views = runBlocking { HeadlinesWidget().compose(app, size = DpSize(w.dp, h.dp)) }
            val pw = (w * density).toInt()
            val ph = (h * density).toInt()
            val parent = FrameLayout(app)
            val child = views.apply(app, parent)
            parent.addView(child, FrameLayout.LayoutParams(pw, ph))
            // A launcher attaches the list rows from the widget's collection items; the test does the same.
            val items = collectionItems(views)
            findList(parent)?.let { list ->
                if (list.adapter == null && items != null) {
                    list.adapter = object : android.widget.BaseAdapter() {
                        override fun getCount() = items.itemCount
                        override fun getItem(position: Int): Any = position
                        override fun getItemId(position: Int) = items.getItemId(position)
                        override fun getView(position: Int, convertView: View?, parentView: android.view.ViewGroup): View =
                            items.getItemView(position).apply(app, parentView)
                    }
                }
            }
            repeat(3) {
                parent.measure(View.MeasureSpec.makeMeasureSpec(pw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(ph, View.MeasureSpec.EXACTLY))
                parent.layout(0, 0, pw, ph)
                shadowOf(android.os.Looper.getMainLooper()).idle()
            }
            val tree = StringBuilder()
            fun dump(v: View, depth: Int) {
                tree.append("  ".repeat(depth)).append(v.javaClass.simpleName).append(' ').append(v.width).append('x').append(v.height)
                if (v is android.widget.AdapterView<*>) tree.append(" adapter=").append(v.adapter?.javaClass?.name).append(" count=").append(v.adapter?.count)
                if (v is android.widget.TextView) tree.append(" \"").append(v.text).append('"')
                tree.append('\n')
                if (v is android.view.ViewGroup) for (i in 0 until v.childCount) dump(v.getChildAt(i), depth + 1)
            }
            dump(parent, 0)
            File(outDir, "$name-tree.txt").writeText(tree.toString())
            val bmp = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888)
            parent.draw(Canvas(bmp))
            File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
