package com.github.damontecres.stashapp.ui.components.ghost

/** A StashDB scene that isn't in the library, as returned by the ghost-scenes Stash plugin */
data class GhostScene(
    val id: String,
    val title: String,
    val date: String?,
    val studio: String?,
    val image: String?,
    val state: GhostState,
    /** How many library scenes come before this one in the grid */
    val position: Int,
)

enum class GhostState {
    MISSING,
    DOWNLOADING,
    FAILED,
}

data class GhostList(
    val scenes: List<GhostScene>,
    val error: String?,
)

/** What one cell of a grid with ghosts mixed in holds */
sealed interface GridSlot {
    data class Owned(
        val index: Int,
    ) : GridSlot

    data class Ghost(
        val index: Int,
    ) : GridSlot
}

/**
 * Ghost `i` sits after `positions[i]` library items and the `i` ghosts before it.
 *
 * @param positions ascending
 */
fun gridSlot(
    positions: List<Int>,
    index: Int,
): GridSlot {
    var low = 0
    var high = positions.size
    // Find the number of ghosts in cells before this one
    while (low < high) {
        val mid = (low + high) / 2
        if (positions[mid] + mid < index) low = mid + 1 else high = mid
    }
    return if (low < positions.size && positions[low] + low == index) {
        GridSlot.Ghost(low)
    } else {
        GridSlot.Owned(index - low)
    }
}

/** The grid cell showing the library item at [ownedIndex] */
fun gridIndexOf(
    positions: List<Int>,
    ownedIndex: Int,
): Int = ownedIndex + positions.count { it <= ownedIndex }

fun parseGhostList(raw: Any?): GhostList {
    val map =
        raw as? Map<*, *>
            ?: return GhostList(listOf(), "No answer from the ghost-scenes plugin")
    val scenes =
        (map["scenes"] as? List<*>).orEmpty().mapNotNull { item ->
            val scene = item as? Map<*, *> ?: return@mapNotNull null
            val id = scene["id"] as? String ?: return@mapNotNull null
            GhostScene(
                id = id,
                title = scene["title"] as? String ?: "",
                date = scene["date"] as? String,
                studio = scene["studio"] as? String,
                image = scene["image"] as? String,
                state =
                    GhostState.entries.firstOrNull {
                        it.name.equals(scene["state"] as? String, ignoreCase = true)
                    } ?: GhostState.MISSING,
                position = (scene["position"] as? Number)?.toInt() ?: 0,
            )
        }
    return GhostList(scenes.sortedBy { it.position }, map["error"] as? String)
}

data class GhostRelease(
    val key: String,
    val title: String,
    val size: Long,
    val seeders: Int,
    /** Whether the torrent's name contains the scene's title */
    val match: Boolean,
)

/** Someone in a scene, by StashDB id */
data class GhostPerformer(
    val id: String,
    val name: String,
)

data class GhostDetails(
    /** Date, studio, length and performers */
    val summary: String,
    val description: String?,
    val releases: List<GhostRelease>,
    val error: String?,
    val cast: List<GhostPerformer> = listOf(),
)

fun parseGhostDetails(raw: Any?): GhostDetails {
    val map =
        raw as? Map<*, *>
            ?: return GhostDetails("", null, listOf(), "No answer from the ghost-scenes plugin")
    val seconds = (map["duration"] as? Number)?.toInt()
    val line =
        listOfNotNull(
            map["date"] as? String,
            map["studio"] as? String,
            seconds?.let { "${(it + 30) / 60} min" },
        ).joinToString(" · ")
    val performers = (map["performers"] as? List<*>).orEmpty().filterIsInstance<String>().joinToString(", ")
    val releases =
        (map["releases"] as? List<*>).orEmpty().mapNotNull { item ->
            val release = item as? Map<*, *> ?: return@mapNotNull null
            GhostRelease(
                key = release["key"] as? String ?: return@mapNotNull null,
                title = release["title"] as? String ?: "",
                size = (release["size"] as? Number)?.toLong() ?: 0,
                seeders = (release["seeders"] as? Number)?.toInt() ?: 0,
                match = release["match"] == true,
            )
        }
    val cast =
        (map["cast"] as? List<*>).orEmpty().mapNotNull { item ->
            val performer = item as? Map<*, *> ?: return@mapNotNull null
            GhostPerformer(
                id = performer["id"] as? String ?: return@mapNotNull null,
                name = performer["name"] as? String ?: return@mapNotNull null,
            )
        }
    return GhostDetails(
        listOf(line, performers).filter { it.isNotEmpty() }.joinToString("\n"),
        (map["description"] as? String)?.ifBlank { null },
        releases,
        map["error"] as? String,
        cast,
    )
}
