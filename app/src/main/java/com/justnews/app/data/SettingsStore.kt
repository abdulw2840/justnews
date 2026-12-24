package com.justnews.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class LayoutMode(val label: String) { MAGAZINE("Magazine"), CARDS("Cards"), GRID("Mosaic"), LIST("List") }
enum class ImagesMode(val label: String) { ALWAYS("Always"), WIFI("Wi-Fi only"), NEVER("Never") }
enum class OpenMode(val label: String) { READER("Reader"), BROWSER("Browser") }
enum class ReaderFont(val label: String) { SANS("Sans"), SERIF("Serif") }

data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val seed: Int = 0,
    val amoled: Boolean = false,
    val layout: LayoutMode = LayoutMode.MAGAZINE,
    /** 0 means manual only. */
    val refreshMinutes: Int = 60,
    val refreshOnOpen: Boolean = true,
    val wifiOnly: Boolean = false,
    val images: ImagesMode = ImagesMode.ALWAYS,
    /** Look up the picture of stories whose feed has none. */
    val findPictures: Boolean = true,
    /** The country whose news sources are on ("" = none). */
    val country: String = "",
    /** The first-start country question was answered or skipped. */
    val countryAsked: Boolean = false,
    /** Widget: categories shown (empty = all), only unread, number of headlines, logos, lines per headline. */
    val widgetCategories: Set<String> = emptySet(),
    val widgetUnreadOnly: Boolean = false,
    val widgetCount: Int = 12,
    val widgetLogos: Boolean = true,
    val widgetLines: Int = 3,
    val retentionDays: Int = 14,
    val openIn: OpenMode = OpenMode.READER,
    val fullText: Boolean = true,
    val readerFont: ReaderFont = ReaderFont.SANS,
    val readerScale: Float = 1f,
    val dimRead: Boolean = true,
    val muted: Set<String> = emptySet(),
    val lastRefresh: Long = 0L,
    val strippedTotal: Long = 0L,
)

private val Context.dataStore by preferencesDataStore("settings")

class SettingsStore(private val context: Context) {
    private object K {
        val theme = stringPreferencesKey("theme")
        val dynamic = booleanPreferencesKey("dynamic")
        val seed = intPreferencesKey("seed")
        val amoled = booleanPreferencesKey("amoled")
        val layout = stringPreferencesKey("layout")
        val refresh = intPreferencesKey("refresh_minutes")
        val onOpen = booleanPreferencesKey("refresh_on_open")
        val wifi = booleanPreferencesKey("wifi_only")
        val images = stringPreferencesKey("images")
        val findPictures = booleanPreferencesKey("find_pictures")
        val country = stringPreferencesKey("country")
        val countryAsked = booleanPreferencesKey("country_asked")
        val widgetCategories = stringSetPreferencesKey("widget_categories")
        val widgetUnread = booleanPreferencesKey("widget_unread")
        val widgetCount = intPreferencesKey("widget_count")
        val widgetLogos = booleanPreferencesKey("widget_logos")
        val widgetLines = intPreferencesKey("widget_lines")
        val retention = intPreferencesKey("retention_days")
        val openIn = stringPreferencesKey("open_in")
        val fullText = booleanPreferencesKey("full_text")
        val font = stringPreferencesKey("reader_font")
        val scale = floatPreferencesKey("reader_scale")
        val dim = booleanPreferencesKey("dim_read")
        val muted = stringSetPreferencesKey("muted")
        val last = longPreferencesKey("last_refresh")
        val stripped = longPreferencesKey("stripped_total")
    }

    val flow: Flow<Settings> = context.dataStore.data.map { it.toSettings() }

    suspend fun current(): Settings = flow.first()

    suspend fun update(transform: (Settings) -> Settings) {
        context.dataStore.edit { prefs ->
            val next = transform(prefs.toSettings())
            prefs[K.theme] = next.theme.name
            prefs[K.dynamic] = next.dynamicColor
            prefs[K.seed] = next.seed
            prefs[K.amoled] = next.amoled
            prefs[K.layout] = next.layout.name
            prefs[K.refresh] = next.refreshMinutes
            prefs[K.onOpen] = next.refreshOnOpen
            prefs[K.wifi] = next.wifiOnly
            prefs[K.images] = next.images.name
            prefs[K.findPictures] = next.findPictures
            prefs[K.country] = next.country
            prefs[K.countryAsked] = next.countryAsked
            prefs[K.widgetCategories] = next.widgetCategories
            prefs[K.widgetUnread] = next.widgetUnreadOnly
            prefs[K.widgetCount] = next.widgetCount
            prefs[K.widgetLogos] = next.widgetLogos
            prefs[K.widgetLines] = next.widgetLines
            prefs[K.retention] = next.retentionDays
            prefs[K.openIn] = next.openIn.name
            prefs[K.fullText] = next.fullText
            prefs[K.font] = next.readerFont.name
            prefs[K.scale] = next.readerScale
            prefs[K.dim] = next.dimRead
            prefs[K.muted] = next.muted
            prefs[K.last] = next.lastRefresh
            prefs[K.stripped] = next.strippedTotal
        }
    }

    private inline fun <reified E : Enum<E>> Preferences.enum(key: Preferences.Key<String>, default: E): E =
        this[key]?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default

    private fun Preferences.toSettings(): Settings {
        val d = Settings()
        return Settings(
            theme = enum(K.theme, d.theme),
            dynamicColor = this[K.dynamic] ?: d.dynamicColor,
            seed = this[K.seed] ?: d.seed,
            amoled = this[K.amoled] ?: d.amoled,
            layout = enum(K.layout, d.layout),
            refreshMinutes = this[K.refresh] ?: d.refreshMinutes,
            refreshOnOpen = this[K.onOpen] ?: d.refreshOnOpen,
            wifiOnly = this[K.wifi] ?: d.wifiOnly,
            images = enum(K.images, d.images),
            findPictures = this[K.findPictures] ?: d.findPictures,
            country = this[K.country] ?: d.country,
            countryAsked = this[K.countryAsked] ?: d.countryAsked,
            widgetCategories = this[K.widgetCategories] ?: d.widgetCategories,
            widgetUnreadOnly = this[K.widgetUnread] ?: d.widgetUnreadOnly,
            widgetCount = this[K.widgetCount] ?: d.widgetCount,
            widgetLogos = this[K.widgetLogos] ?: d.widgetLogos,
            widgetLines = this[K.widgetLines] ?: d.widgetLines,
            retentionDays = this[K.retention] ?: d.retentionDays,
            openIn = enum(K.openIn, d.openIn),
            fullText = this[K.fullText] ?: d.fullText,
            readerFont = enum(K.font, d.readerFont),
            readerScale = this[K.scale] ?: d.readerScale,
            dimRead = this[K.dim] ?: d.dimRead,
            muted = this[K.muted] ?: d.muted,
            lastRefresh = this[K.last] ?: d.lastRefresh,
            strippedTotal = this[K.stripped] ?: d.strippedTotal,
        )
    }
}
