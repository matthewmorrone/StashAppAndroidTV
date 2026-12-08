package com.github.damontecres.stashapp

import com.github.damontecres.stashapp.ui.components.ghost.etaText
import com.github.damontecres.stashapp.ui.components.ghost.parseQueue
import org.junit.Assert
import org.junit.Test

class QueueTest {
    @Test
    fun parsesAndFormats() {
        val (items, error) =
            parseQueue(mapOf("torrents" to listOf(mapOf("name" to "n", "progress" to 1, "state" to "stalledUP"))))
        Assert.assertEquals(1f, items.single().progress)
        Assert.assertNull(error)
        Assert.assertNotNull(parseQueue(null).second)
        Assert.assertNull(etaText(8_640_000))
        Assert.assertEquals("1 h 05 min left", etaText(3900))
    }
}
