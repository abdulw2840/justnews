package com.justnews.app.ui.home

import com.justnews.app.data.Article

/** One block of the magazine layout. Stories flow through a repeating rhythm of block sizes. */
sealed interface MagBlock {
    val key: String

    data class Top(val items: List<Article>) : MagBlock {
        override val key get() = "top-${items.first().id}"
    }

    data class Hero(val a: Article) : MagBlock {
        override val key get() = "hero-${a.id}"
    }

    data class Duo(val a: Article, val b: Article?) : MagBlock {
        override val key get() = "duo-${a.id}"
    }

    data class Wide(val a: Article) : MagBlock {
        override val key get() = "wide-${a.id}"
    }

    data class Rows(val items: List<Article>) : MagBlock {
        override val key get() = "rows-${items.first().id}"
    }
}

object Magazine {
    private enum class Slot(val size: Int, val wantsImage: Boolean) {
        HERO(1, true), PAIR(2, false), ROWS(3, false), WIDE(1, true)
    }

    private val rhythm = listOf(Slot.HERO, Slot.PAIR, Slot.ROWS, Slot.WIDE, Slot.PAIR, Slot.ROWS)

    /**
     * @param withTop whether to pull the freshest illustrated stories into a carousel at the head.
     * @param hasImage tells if a story will actually be shown with a picture (images on, link works).
     */
    fun build(items: List<Article>, withTop: Boolean, hasImage: (Article) -> Boolean): List<MagBlock> {
        if (items.isEmpty()) return emptyList()
        val queue = ArrayDeque(items)
        val out = ArrayList<MagBlock>()

        if (withTop && items.size >= 8) {
            val top = ArrayList<Article>(6)
            val window = queue.take(30)
            for (a in window) {
                if (top.size == 6) break
                if (hasImage(a)) top += a
            }
            if (top.size >= 4) {
                val ids = top.mapTo(HashSet()) { it.id }
                queue.removeAll { it.id in ids }
                out += MagBlock.Top(top)
            }
        }

        var step = 0
        while (queue.isNotEmpty()) {
            val slot = rhythm[step % rhythm.size]
            step++
            when (slot) {
                Slot.HERO, Slot.WIDE -> {
                    // Prefer an illustrated story within the next few for the big slots.
                    val pick = queue.take(4).indexOfFirst(hasImage).takeIf { it >= 0 } ?: 0
                    val a = queue.removeAt(pick)
                    out += if (slot == Slot.HERO) MagBlock.Hero(a) else MagBlock.Wide(a)
                }
                Slot.PAIR -> {
                    val a = queue.removeFirst()
                    out += MagBlock.Duo(a, queue.removeFirstOrNull())
                }
                Slot.ROWS -> {
                    val rows = ArrayList<Article>(3)
                    repeat(3) { queue.removeFirstOrNull()?.let { rows += it } }
                    out += MagBlock.Rows(rows)
                }
            }
        }
        return out
    }
}
