package com.github.damontecres.stashapp.util

/**
 * Fetch items by ID, skipping any that the server can't return.
 *
 * Stash fails a whole by-ID query if any one ID no longer exists, so if the batch fails, each ID is
 * requested on its own.
 */
suspend fun <T> fetchSkippingMissing(
    ids: List<String>,
    fetch: suspend (List<String>) -> List<T>,
): List<T> =
    try {
        fetch(ids)
    } catch (_: QueryEngine.QueryException) {
        ids.flatMap { id ->
            try {
                fetch(listOf(id))
            } catch (_: QueryEngine.QueryException) {
                emptyList()
            }
        }
    }
