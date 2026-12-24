package com.justnews.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.core.app.ApplicationProvider
import com.justnews.app.JustNewsApp
import com.justnews.app.data.LayoutMode
import com.justnews.app.data.LinkCleaner
import com.justnews.app.data.ParsedItem
import com.justnews.app.data.Settings
import com.justnews.app.data.ThemeMode
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private class Seed(val feed: String, val title: String, val summary: String, val image: Int?, val minutesAgo: Int, val read: Boolean = false, val saved: Boolean = false)

private val seeds = listOf(
    Seed("BBC World", "Two-day ceasefire holds as talks resume in Geneva", "Negotiators from both sides met on Wednesday evening, with officials describing the mood as cautious but constructive.", 0, 8),
    Seed("The Guardian", "Coastal towns count the cost after the worst storm surge in decades", "Thousands of homes were left without power as the surge pushed further inland than forecasters expected.", 1, 22),
    Seed("Al Jazeera", "Holiday travellers face delays as storms sweep across the country", "Airlines cancelled hundreds of flights and rail operators warned of disruption through the weekend.", null, 35),
    Seed("The Verge", "The best budget phones of the year, tested for a month each", "We lived with a dozen sub-\$400 handsets. These are the ones we would actually buy.", 2, 41),
    Seed("Ars Technica", "A deep dive into how modern file systems survive power loss", "Journaling, copy-on-write and a little bit of luck: the machinery that keeps your data intact.", 3, 55),
    Seed("TechCrunch", "Startup funding rebounds as investors return to infrastructure bets", "", null, 63),
    Seed("NASA", "New images from the deep field reveal galaxies older than expected", "The telescope's latest survey pushes the earliest known structures back by another hundred million years.", 4, 75, read = true),
    Seed("The Hindu", "Monsoon session: key bills listed for the final week", "The government has listed seven bills for passage before the session ends on Friday.", 5, 90),
    Seed("NDTV", "Markets close higher as banking stocks lead the rally", "The benchmark index ended the day up one percent, its third straight session of gains.", 0, 105),
    Seed("CNBC", "What a cooling labour market means for interest rates next year", "", null, 120),
    Seed("BBC Sport", "Late winner keeps title race alive after a thrilling derby", "A stoppage-time header settled a match that had swung both ways.", 1, 140, saved = true),
    Seed("ESPN", "Five questions heading into the playoffs", "", null, 160),
    Seed("Variety", "Festival unveils its lineup with a record number of debut directors", "Seventeen first features will compete for the top prize this spring.", 2, 190),
    Seed("Pitchfork", "The 40 best albums of the year so far", "From sprawling debuts to quiet comebacks, the records we kept returning to.", 3, 220),
    Seed("BBC Health", "Study links daily walks to lower risk of heart disease", "Researchers followed more than ninety thousand adults for a decade.", 4, 260),
    Seed("IGN", "The most anticipated games of next year, ranked", "A look at the releases that have our attention.", 5, 300),
    Seed("EFF", "Why your browser's privacy settings still leak more than you think", "A walkthrough of fingerprinting, and the small changes that make you harder to track.", 0, 340),
    Seed("Krebs on Security", "Inside a phishing kit that targets two-factor codes in real time", "The operators sell it as a service, complete with a support channel.", 1, 380),
    Seed("Aeon", "The quiet philosophy of boredom", "Why doing nothing might be the most productive thing we can do.", 2, 430, read = true),
    Seed("Atlas Obscura", "The hidden library carved into a sea cliff", "Reachable only at low tide, it holds a collection no one fully catalogued.", 3, 480),
    Seed("Android Developers", "What's new in the latest Jetpack Compose release", "Expressive components, shape morphing and a faster text engine.", null, 520),
    Seed("Kotlin Blog", "Kotlin 2.4 is out: what changes for your projects", "A tour of the new language features and tooling improvements.", 4, 560),
    Seed("Quanta", "A new proof settles a century-old question about prime gaps", "The result uses an unexpected bridge between two areas of mathematics.", 5, 600),
    Seed("New Scientist", "Ancient DNA rewrites the story of the first farmers", "Genomes from a dozen sites show a far more tangled history than textbooks tell.", 0, 640),
    Seed("NPR News", "How a small town rebuilt its main street after the flood", "Residents, volunteers and a few unlikely donors made it happen.", 1, 700),
    Seed("Polygon", "A cozy farming game that quietly became the sleeper hit of the winter", "", 2, 760),
    Seed("Hacker News", "Show HN: a tiny database written in a weekend", "", null, 820),
    Seed("ESPNcricinfo", "Spinners dominate day two as the hosts build a commanding lead", "Four wickets in the final session turned the match.", 3, 900),
    Seed("Mint", "Why more first-time investors are choosing index funds", "A shift in habits is reshaping the retail market.", 4, 980),
    Seed("Dezeen", "A house built around a single tree wins the architecture prize", "The jury praised its restraint and its respect for the site.", 5, 1100),
    Seed("MIT Technology Review", "The race to make batteries from sand", "A handful of startups say silicon can replace graphite, and soon.", 0, 1300),
)

private val articleHtml = """
<p>Negotiators from both sides met on Wednesday evening in a lakeside hotel, with officials describing the mood as <b>cautious but constructive</b>. The truce, which began at midnight, has so far held along most of the line.</p>
<p>"Nobody is pretending this is easy," said one diplomat who asked not to be named. "But it is the first time in months that both delegations are in the same room."</p>
<h2>What is on the table</h2>
<ul><li>An extension of the ceasefire by a further week</li><li>Exchange of prisoners and the return of the missing</li><li>Humanitarian corridors for the worst-hit towns</li></ul>
<blockquote>We will judge this by what happens on the ground, not by what is said in the room.</blockquote>
<p>Aid agencies said convoys had begun to move again, though supplies remained thin. Local officials reported the quietest night in weeks and urged residents to stay cautious while the talks continue.</p>
<p>Analysts warned that the pause could be fragile. The next round of talks is expected within days, with a third party mediating on the most contested points. <a href="https://example.org/background">Read the background</a>.</p>
""".trimIndent()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private lateinit var app: JustNewsApp
    private lateinit var vm: AppViewModel
    private var firstArticleId: Long = 0L

    private val outDir = File("build/screenshots").apply { mkdirs() }

    private fun picture(index: Int): String {
        val colors = listOf(
            intArrayOf(0xFF3B5BDB.toInt(), 0xFF9775FA.toInt()), intArrayOf(0xFF0CA678.toInt(), 0xFF74C0FC.toInt()),
            intArrayOf(0xFFF76707.toInt(), 0xFFFCC419.toInt()), intArrayOf(0xFFE64980.toInt(), 0xFFFF8787.toInt()),
            intArrayOf(0xFF1C7ED6.toInt(), 0xFF3BC9DB.toInt()), intArrayOf(0xFF5F3DC4.toInt(), 0xFFF06595.toInt()),
        )[index % 6]
        val f = File(app.cacheDir, "seed-$index.png")
        if (!f.exists()) {
            val bmp = Bitmap.createBitmap(800, 500, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val p = Paint().apply { shader = LinearGradient(0f, 0f, 800f, 500f, colors[0], colors[1], Shader.TileMode.CLAMP) }
            c.drawRect(0f, 0f, 800f, 500f, p)
            p.shader = null
            p.color = 0x33FFFFFF
            c.drawCircle(620f, 140f, 160f, p)
            c.drawCircle(160f, 420f, 110f, p)
            f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return "file://${f.absolutePath}"
    }

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        val now = System.currentTimeMillis()
        runBlocking {
            app.settings.update { Settings(lastRefresh = now, refreshOnOpen = false, refreshMinutes = 0, fullText = false, findPictures = false) }
        }
        val feeds = app.db.feeds()
        seeds.forEachIndexed { i, s ->
            val feed = feeds.firstOrNull { it.title == s.feed } ?: return@forEachIndexed
            val link = "https://${feed.title.lowercase().replace(Regex("[^a-z]"), "")}.example/story/$i"
            val item = ParsedItem(
                guid = null, title = s.title, link = link, summary = s.summary,
                content = if (i == 0) articleHtml else null, author = if (i % 3 == 0) "Staff Writer" else null,
                published = now - s.minutesAgo * 60_000L, image = s.image?.let { picture(it) }, strippedParams = 0,
            )
            app.db.insertArticles(feed.id, listOf(item), now, 0)
            val id = LinkCleaner.idFor(link)
            if (i == 0) firstArticleId = id
            if (s.read) app.db.setRead(listOf(id), true)
            if (s.saved) app.db.setSaved(id, true)
        }
        feeds.filter { it.enabled }.forEachIndexed { i, f ->
            if (i % 9 == 4) app.db.setFeedError(f.id, "Took too long to answer", now) else app.db.saveFeedResult(f.id, null, null, null, null, now - (i + 1) * 60_000L)
        }
        vm = AppViewModel(app)
    }

    private fun ready(): Boolean = when (vm.tab.value) {
        Tab.TODAY -> vm.articles.value != null
        Tab.SOURCES -> vm.feeds.value.isNotEmpty()
        Tab.SAVED -> vm.savedArticles.value != null
        Tab.SETTINGS -> true
    }

    private fun shot(name: String, prepare: () -> Unit = {}) {
        prepare()
        rule.setContent { AppRoot(vm) }
        rule.waitUntil(20_000) { ready() }
        rule.waitForIdle()
        // Pictures decode on background threads: give them real time to arrive, then let animations settle.
        repeat(24) {
            Thread.sleep(250)
            rule.waitForIdle()
        }
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun layout(mode: LayoutMode, theme: ThemeMode = ThemeMode.LIGHT) = runBlocking {
        app.settings.update { it.copy(layout = mode, theme = theme) }
    }

    @Test fun today_magazine_light() = shot("01-today-magazine-light") { layout(LayoutMode.MAGAZINE) }
    @Test fun today_magazine_dark() = shot("02-today-magazine-dark") { layout(LayoutMode.MAGAZINE, ThemeMode.DARK) }
    @Test fun today_cards() = shot("03-today-cards") { layout(LayoutMode.CARDS) }
    @Test fun today_mosaic() = shot("04-today-mosaic") { layout(LayoutMode.GRID) }
    @Test fun today_list() = shot("05-today-list") { layout(LayoutMode.LIST) }
    @Test fun sources() = shot("06-sources") { layout(LayoutMode.MAGAZINE); vm.tab.value = Tab.SOURCES }
    @Test fun saved() = shot("07-saved") { layout(LayoutMode.MAGAZINE); vm.tab.value = Tab.SAVED }
    @Test fun settings() = shot("08-settings") { layout(LayoutMode.MAGAZINE); vm.tab.value = Tab.SETTINGS }
    @Test fun privacy() = shot("09-privacy") { layout(LayoutMode.MAGAZINE); vm.push(Route.Privacy) }
    @Test fun reader() = shot("10-reader") {
        layout(LayoutMode.MAGAZINE)
        val article = runBlocking { app.repo.article(firstArticleId) }!!
        vm.open(article)
    }

    @Test
    fun filterSheetOpens() {
        layout(LayoutMode.MAGAZINE)
        rule.setContent { AppRoot(vm) }
        rule.waitUntil(20_000) { vm.articles.value != null }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Filters").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Hide stories containing").assertExists()
    }

    @Test
    fun categoryChangeAndDiscoverRender() {
        layout(LayoutMode.MAGAZINE)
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
}
