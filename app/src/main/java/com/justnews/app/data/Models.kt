package com.justnews.app.data

/** Category names. "All" is a virtual tab, it is never stored on a feed. */
object Countries {
    /** Countries with their own bundled news sources. Nothing is on until the user picks one. */
    val all = listOf("India", "Pakistan", "United States", "United Kingdom", "Canada", "Australia")
}

object Categories {
    val defaults = listOf("World", "Geopolitics") + Countries.all + listOf(
        "Tech", "Science", "Business", "Sports",
        "Entertainment", "Health", "Gaming", "Security", "Culture", "Dev",
    )
}

data class Feed(
    val id: Long,
    val url: String,
    val title: String,
    val site: String?,
    val category: String,
    val enabled: Boolean,
    val builtin: Boolean,
    val lastFetch: Long,
    val lastError: String?,
    val total: Int,
    val unread: Int,
    /** The source's own logo, when one was found. */
    val icon: String? = null,
)

/** One story as shown in lists (no body, so lists stay light). */
data class Article(
    val id: Long,
    val feedId: Long,
    val feedTitle: String,
    val category: String,
    val title: String,
    val summary: String,
    val image: String?,
    val link: String,
    val author: String?,
    val published: Long,
    val read: Boolean,
    val saved: Boolean,
    /** Logo of the story's source, when one was found. */
    val logo: String? = null,
)

enum class TimeRange(val label: String, val millis: Long) {
    ANY("Any time", 0L),
    HOUR("1 hour", 3_600_000L),
    SIX("6 hours", 6 * 3_600_000L),
    DAY("24 hours", 24 * 3_600_000L),
    WEEK("7 days", 7 * 24 * 3_600_000L),
}

enum class SortOrder(val label: String) { NEWEST("Newest first"), OLDEST("Oldest first") }

data class ArticleFilter(
    val category: String? = null,
    /** Any of these categories (empty = no limit). Used by the widget. */
    val categories: Set<String> = emptySet(),
    val feedIds: Set<Long> = emptySet(),
    val range: TimeRange = TimeRange.ANY,
    val unreadOnly: Boolean = false,
    val imagesOnly: Boolean = false,
    val savedOnly: Boolean = false,
    val query: String = "",
    val sort: SortOrder = SortOrder.NEWEST,
) {
    /** Number of filters the user switched on in the filter sheet (category and search have their own UI). */
    val activeCount: Int
        get() = (if (feedIds.isNotEmpty()) 1 else 0) +
            (if (range != TimeRange.ANY) 1 else 0) +
            (if (unreadOnly) 1 else 0) +
            (if (imagesOnly) 1 else 0) +
            (if (sort != SortOrder.NEWEST) 1 else 0)
}

data class ParsedItem(
    val guid: String?,
    val title: String,
    val link: String,
    val summary: String,
    val content: String?,
    val author: String?,
    val published: Long?,
    val image: String?,
    val strippedParams: Int,
)

data class ParsedFeed(
    val title: String?,
    val site: String?,
    val items: List<ParsedItem>,
)

data class RefreshProgress(
    val running: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val startedAt: Long = 0L,
)

data class RefreshResult(val newArticles: Int, val failed: Int, val checked: Int)
