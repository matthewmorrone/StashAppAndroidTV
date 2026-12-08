package com.github.damontecres.stashapp

import com.github.damontecres.stashapp.ui.components.ghost.GhostScene
import com.github.damontecres.stashapp.ui.components.ghost.GhostState
import com.github.damontecres.stashapp.ui.components.ghost.parseGhostPage
import org.junit.Assert
import org.junit.Test

class GhostSceneParseTest {
    @Test
    fun parsesPage() {
        val page =
            parseGhostPage(
                mapOf(
                    "scenes" to
                        listOf(
                            mapOf("id" to "a", "title" to "A", "date" to null, "state" to "downloading"),
                            mapOf("id" to "b", "title" to "B", "state" to "something new"),
                        ),
                    "nextPage" to 2,
                    "error" to null,
                ),
            )
        Assert.assertEquals(
            GhostScene("a", "A", null, null, null, GhostState.DOWNLOADING),
            page.scenes[0],
        )
        Assert.assertEquals(GhostState.MISSING, page.scenes[1].state)
        Assert.assertEquals(2, page.nextPage)
        Assert.assertNull(page.error)
    }

    @Test
    fun noAnswerIsAnError() {
        val page = parseGhostPage(null)
        Assert.assertTrue(page.scenes.isEmpty())
        Assert.assertNotNull(page.error)
    }
}
