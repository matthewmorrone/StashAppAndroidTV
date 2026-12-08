package com.github.damontecres.stashapp.ui.components.ghost

/** A StashDB scene that isn't in the library, as returned by the ghost-scenes Stash plugin */
data class GhostScene(
    val id: String,
    val title: String,
    val date: String?,
    val studio: String?,
    val image: String?,
    val state: GhostState,
)

enum class GhostState {
    MISSING,
    DOWNLOADING,
    FAILED,
}

data class GhostPage(
    val scenes: List<GhostScene>,
    val nextPage: Int?,
    val error: String?,
)

fun parseGhostPage(raw: Any?): GhostPage {
    val map =
        raw as? Map<*, *>
            ?: return GhostPage(listOf(), null, "No answer from the ghost-scenes plugin")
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
            )
        }
    return GhostPage(scenes, (map["nextPage"] as? Number)?.toInt(), map["error"] as? String)
}
