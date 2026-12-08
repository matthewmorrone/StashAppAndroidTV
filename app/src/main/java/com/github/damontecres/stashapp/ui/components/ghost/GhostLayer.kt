package com.github.damontecres.stashapp.ui.components.ghost

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.github.damontecres.stashapp.api.RunPluginOperationMutation
import com.github.damontecres.stashapp.presenters.ScenePresenter
import com.github.damontecres.stashapp.suppliers.FilterArgs
import com.github.damontecres.stashapp.ui.ComposeUiConfig
import com.github.damontecres.stashapp.ui.cards.RootCard
import com.github.damontecres.stashapp.util.MutationEngine
import com.github.damontecres.stashapp.util.StashServer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val TAG = "GhostLayer"
private const val PLUGIN_ID = "ghost-scenes"

private suspend fun runOperation(
    server: StashServer,
    args: Map<String, Any>,
): Any? =
    MutationEngine(server)
        .executeMutation(
            RunPluginOperationMutation(plugin_id = PLUGIN_ID, args = args),
            // Listing changes nothing; requests are blocked separately below
            overrideReadOnly = args["op"] == "list",
        ).data
        ?.runPluginOperation

/** Missing scenes to show among the library's own in a grid */
class GhostLayer(
    val scenes: List<GhostScene>,
    val onClick: (GhostScene) -> Unit,
)

/**
 * @param kind "studio" or "performer"
 * @param depth -1 to include sub-studios
 */
@Composable
fun rememberGhostLayer(
    server: StashServer,
    kind: String,
    localId: String,
    depth: Int,
    filter: FilterArgs,
): GhostLayer? {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sort = filter.sortAndDirection.sortKey
    val direction = filter.sortAndDirection.direction.name
    var scenes by remember(server, localId, depth, sort, direction) { mutableStateOf<List<GhostScene>>(listOf()) }
    LaunchedEffect(server, localId, depth, sort, direction) {
        try {
            val args =
                mapOf(
                    "op" to "list",
                    "kind" to kind,
                    "id" to localId,
                    "depth" to depth,
                    "sort" to sort,
                    "direction" to direction,
                )
            scenes = parseGhostList(runOperation(server, args)).scenes
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Exception) {
            // Without the plugin the grid is just the library
            Log.w(TAG, "Could not list missing scenes for $kind $localId", ex)
        }
    }
    // A search only covers the library
    if (scenes.isEmpty() || !filter.findFilter?.q.isNullOrBlank()) {
        return null
    }
    return GhostLayer(scenes) { scene ->
        scope.launch {
            val state = request(server, context, scene)
            if (state != null) {
                scenes = scenes.map { if (it.id == scene.id) it.copy(state = state) else it }
            }
        }
    }
}

private suspend fun request(
    server: StashServer,
    context: Context,
    scene: GhostScene,
): GhostState? {
    Toast.makeText(context, "Looking for ${scene.title}…", Toast.LENGTH_SHORT).show()
    var state: GhostState? = null
    val text =
        try {
            val result = runOperation(server, mapOf("op" to "request", "stashDbId" to scene.id)) as? Map<*, *>
            if (result?.get("state") in setOf("requested", "downloading")) {
                state = GhostState.DOWNLOADING
            }
            result?.get("message") as? String ?: "No answer from the ghost-scenes plugin"
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Exception) {
            Log.e(TAG, "Error requesting ${scene.id}", ex)
            ex.localizedMessage ?: "Request failed"
        }
    Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    return state
}

@Composable
fun GhostCard(
    scene: GhostScene,
    uiConfig: ComposeUiConfig,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RootCard(
        item = scene,
        onClick = onClick,
        title = AnnotatedString(scene.title),
        uiConfig = uiConfig,
        imageWidth = ScenePresenter.CARD_WIDTH.dp / 2,
        imageHeight = ScenePresenter.CARD_HEIGHT.dp / 2,
        longClicker = { _, _ -> },
        getFilterAndPosition = null,
        imageUrl = scene.image,
        subtitle = {
            Text(
                when (scene.state) {
                    GhostState.MISSING -> listOfNotNull(scene.date, scene.studio).joinToString(" · ")
                    GhostState.DOWNLOADING -> "Downloading"
                    GhostState.FAILED -> "Import failed"
                },
            )
        },
        modifier = modifier.alpha(if (scene.state == GhostState.DOWNLOADING) .7f else .4f),
    )
}
