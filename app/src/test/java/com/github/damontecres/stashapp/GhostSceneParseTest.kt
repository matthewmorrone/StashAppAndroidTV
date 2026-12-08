package com.github.damontecres.stashapp

import com.github.damontecres.stashapp.ui.components.ghost.GhostScene
import com.github.damontecres.stashapp.ui.components.ghost.GhostState
import com.github.damontecres.stashapp.ui.components.ghost.GridSlot
import com.github.damontecres.stashapp.ui.components.ghost.gridIndexOf
import com.github.damontecres.stashapp.ui.components.ghost.gridSlot
import com.github.damontecres.stashapp.ui.components.ghost.parseGhostList
import org.junit.Assert
import org.junit.Test

class GhostSceneParseTest {
    @Test
    fun parsesList() {
        val list =
            parseGhostList(
                mapOf(
                    "scenes" to
                        listOf(
                            mapOf("id" to "a", "title" to "A", "state" to "downloading", "position" to 2),
                            mapOf("id" to "b", "title" to "B", "state" to "something new", "position" to 0),
                        ),
                ),
            )
        Assert.assertEquals(
            GhostScene("a", "A", null, null, null, GhostState.DOWNLOADING, 2),
            list.scenes[1],
        )
        Assert.assertEquals(GhostState.MISSING, list.scenes[0].state)
        Assert.assertNotNull(parseGhostList(null).error)
    }

    @Test
    fun mixesGhostsBetweenLibraryItems() {
        // ghost, mine0, mine1, ghost, ghost, mine2
        val positions = listOf(0, 2, 2)
        Assert.assertEquals(
            listOf(
                GridSlot.Ghost(0),
                GridSlot.Owned(0),
                GridSlot.Owned(1),
                GridSlot.Ghost(1),
                GridSlot.Ghost(2),
                GridSlot.Owned(2),
            ),
            (0..5).map { gridSlot(positions, it) },
        )
        Assert.assertEquals(listOf(1, 2, 5), (0..2).map { gridIndexOf(positions, it) })
        Assert.assertEquals(GridSlot.Owned(3), gridSlot(listOf(), 3))
    }
}
