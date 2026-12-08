package com.github.damontecres.stashapp

import com.github.damontecres.stashapp.util.groupByCoPerformer
import org.junit.Assert
import org.junit.Test

class GroupByCoPerformerTest {
    @Test
    fun oneGroupPerCoPerformerMostSharedFirst() {
        val scenes = listOf(listOf("me", "a"), listOf("me", "b", "a"), listOf("me"), listOf("b", "me", "a"))
        val groups = groupByCoPerformer(scenes, "me") { it }
        Assert.assertEquals(listOf("a", "b"), groups.map { it.first })
        Assert.assertEquals(listOf(3, 2), groups.map { it.second.size })
    }
}
