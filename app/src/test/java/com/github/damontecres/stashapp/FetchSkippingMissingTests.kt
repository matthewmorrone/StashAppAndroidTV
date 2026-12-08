package com.github.damontecres.stashapp

import com.github.damontecres.stashapp.util.QueryEngine
import com.github.damontecres.stashapp.util.fetchSkippingMissing
import kotlinx.coroutines.runBlocking
import org.junit.Assert
import org.junit.Test

class FetchSkippingMissingTests {
    private val server: suspend (List<String>) -> List<String> = { ids ->
        if ("84" in ids) {
            throw QueryEngine.QueryException(1, "FindTags", "tag with id 84 not found")
        }
        ids
    }

    @Test
    fun deletedIdIsSkipped() =
        runBlocking {
            Assert.assertEquals(listOf("1", "2"), fetchSkippingMissing(listOf("1", "84", "2"), server))
        }

    @Test
    fun allDeletedGivesEmptyList() =
        runBlocking {
            Assert.assertEquals(emptyList<String>(), fetchSkippingMissing(listOf("84"), server))
        }
}
