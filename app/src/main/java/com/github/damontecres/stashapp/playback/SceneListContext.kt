package com.github.damontecres.stashapp.playback

import com.github.damontecres.stashapp.api.fragment.SlimSceneData
import com.github.damontecres.stashapp.navigation.FilterAndPosition
import com.github.damontecres.stashapp.suppliers.FilterArgs

/**
 * Remembers which list a scene was last picked from, so playback can continue down that list
 */
object SceneListContext {
    private var sceneId: String? = null
    private var source: FilterAndPosition? = null

    fun remember(
        item: Any?,
        filterAndPosition: FilterAndPosition?,
    ) {
        if (item is SlimSceneData && filterAndPosition != null) {
            sceneId = item.id
            source = filterAndPosition
        }
    }

    fun get(sceneId: String): FilterAndPosition? = source?.takeIf { this.sceneId == sceneId }

    /**
     * Playback moved on to another scene in the same list
     */
    fun advance(
        sceneId: String,
        filter: FilterArgs,
        position: Int,
    ) {
        this.sceneId = sceneId
        source = FilterAndPosition(filter, position)
    }
}
