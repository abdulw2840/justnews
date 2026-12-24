package com.justnews.app.ui

import com.justnews.app.data.Article
import com.justnews.app.ui.home.MagBlock
import com.justnews.app.ui.home.Magazine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MagazineTest {
    private fun stories(n: Int) = (1..n).map { i ->
        Article(i.toLong(), 1, "S", "World", "T$i", "", if (i % 3 == 0) null else "https://x/$i.jpg", "https://l/$i", null, 1000L - i, false, false)
    }

    private fun ids(blocks: List<MagBlock>) = blocks.flatMap {
        when (it) {
            is MagBlock.Top -> it.items
            is MagBlock.Hero -> listOf(it.a)
            is MagBlock.Duo -> listOfNotNull(it.a, it.b)
            is MagBlock.Wide -> listOf(it.a)
            is MagBlock.Rows -> it.items
        }
    }.map { it.id }

    @Test
    fun everyStoryAppearsExactlyOnce() {
        for (n in listOf(1, 2, 3, 7, 8, 12, 13, 40, 101)) {
            val blocks = Magazine.build(stories(n), withTop = true) { it.image != null }
            val ids = ids(blocks)
            assertEquals("n=$n", n, ids.size)
            assertEquals("n=$n", n, ids.toSet().size)
        }
    }

    @Test
    fun topCarouselOnlyHoldsIllustratedStories() {
        val blocks = Magazine.build(stories(40), withTop = true) { it.image != null }
        val top = blocks.first() as MagBlock.Top
        assertTrue(top.items.all { it.image != null })
        assertEquals(6, top.items.size)
    }

    @Test
    fun emptyInputGivesNoBlocks() {
        assertTrue(Magazine.build(emptyList(), true) { true }.isEmpty())
    }
}
