package com.github.damontecres.stashapp.util

/**
 * Scenes keyed by each other performer in them, most scenes together first.
 */
fun <T> groupByCoPerformer(
    scenes: List<T>,
    performerId: String,
    performerIds: (T) -> List<String>,
): List<Pair<String, List<T>>> =
    scenes
        .flatMap { scene -> performerIds(scene).filter { it != performerId }.map { it to scene } }
        .groupBy({ it.first }, { it.second })
        .toList()
        .sortedByDescending { it.second.size }
