package com.justnews.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderTidyTest {
    @Test
    fun dropsRepeatedHeadlineAndLeadPicture() {
        val og = "https://i.guim.co.uk/img/media/1c8d8e8a167f874b2bfc0b461e5ff9d4e62268f5/0_0_5000_3000/master/5000.jpg?width=1200&overlay-align=bottom"
        val inStory = "https://i.guim.co.uk/img/media/1c8d8e8a167f874b2bfc0b461e5ff9d4e62268f5/750_743_3572_2857/master/3572.jpg?width=700"
        val blocks = listOf(
            Block.Picture(inStory, "The court"),
            Block.Heading(1, listOf(Span("Even on Christmas Day, the wheels of justice turn"))),
            Block.Para(listOf(Span("The first real paragraph of the story."))),
            Block.Picture("https://i.guim.co.uk/img/media/ffffffffffffffffffffffffffffffffffffffff/0_0/master/1.jpg", null),
        )
        val (hero, body) = Reader.tidy(blocks, "Even on Christmas Day, the wheels of justice turn", og)
        assertEquals(inStory, hero)
        assertEquals(2, body.size)
        assertEquals("The first real paragraph of the story.", (body[0] as Block.Para).spans[0].text)
    }

    @Test
    fun keysMatchAcrossSizes() {
        assertEquals(Reader.pictureKey("https://ichef.bbci.co.uk/ace/standard/240/cpsprodpb/df9c/live/76a57e50-fee1-11f1-9964-5fae67907ab3.jpg"),
            Reader.pictureKey("https://ichef.bbci.co.uk/ace/branded_news/1200/cpsprodpb/df9c/live/76a57e50-fee1-11f1-9964-5fae67907ab3.jpg"))
        assertEquals(Reader.pictureKey("https://site.example/wp-content/uploads/2026/12/a-long-picture-name-1200x800.jpg"),
            Reader.pictureKey("https://site.example/wp-content/uploads/2026/12/a-long-picture-name.jpg"))
    }
}
