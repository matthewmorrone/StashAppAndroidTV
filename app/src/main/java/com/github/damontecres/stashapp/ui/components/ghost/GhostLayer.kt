package com.github.damontecres.stashapp.ui.components.ghost

import android.content.Context
import android.text.format.Formatter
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.github.damontecres.stashapp.api.RunPluginOperationMutation
import com.github.damontecres.stashapp.data.DataType
import com.github.damontecres.stashapp.navigation.Destination
import com.github.damontecres.stashapp.presenters.ScenePresenter
import com.github.damontecres.stashapp.suppliers.FilterArgs
import com.github.damontecres.stashapp.ui.ComposeUiConfig
import com.github.damontecres.stashapp.ui.LocalGlobalContext
import com.github.damontecres.stashapp.ui.cards.RootCard
import com.github.damontecres.stashapp.ui.components.DialogItem
import com.github.damontecres.stashapp.ui.components.DialogItemDivider
import com.github.damontecres.stashapp.ui.components.DialogItemEntry
import com.github.damontecres.stashapp.ui.components.DialogPopup
import com.github.damontecres.stashapp.util.MutationEngine
import com.github.damontecres.stashapp.util.StashServer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val TAG = "GhostLayer"
private const val PLUGIN_ID = "ghost-scenes"

internal suspend fun runOperation(
    server: StashServer,
    args: Map<String, Any>,
): Any? =
    MutationEngine(server)
        .executeMutation(
            RunPluginOperationMutation(plugin_id = PLUGIN_ID, args = args),
            // Listing changes nothing; downloading and adding performers are blocked in read only mode
            overrideReadOnly = args["op"] != "request" && args["op"] != "performer",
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
    val navigationManager = LocalGlobalContext.current.navigationManager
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
    var selected by remember { mutableStateOf<GhostScene?>(null) }
    selected?.let { scene ->
        GhostDialog(
            server = server,
            scene = scene,
            onDismissRequest = { selected = null },
            onPerformer = { performer ->
                scope.launch {
                    val id = addPerformer(server, context, performer)
                    // Already on this page otherwise
                    if (id != null && !(kind == "performer" && id == localId)) {
                        navigationManager.navigate(Destination.Item(DataType.PERFORMER, id))
                    }
                }
            },
            onPick = { release ->
                scope.launch {
                    val state = request(server, context, scene, release)
                    if (state != null) {
                        scenes = scenes.map { if (it.id == scene.id) it.copy(state = state) else it }
                    }
                }
            },
        )
    }

    // A search only covers the library
    if (scenes.isEmpty() || !filter.findFilter?.q.isNullOrBlank()) {
        return null
    }
    return GhostLayer(scenes) { selected = it }
}

/** What the scene is, and the torrents that could be it */
@Composable
private fun GhostDialog(
    server: StashServer,
    scene: GhostScene,
    onDismissRequest: () -> Unit,
    onPerformer: (GhostPerformer) -> Unit,
    onPick: (GhostRelease) -> Unit,
) {
    val context = LocalContext.current
    var details by remember(scene.id) { mutableStateOf<GhostDetails?>(null) }
    LaunchedEffect(scene.id) {
        details =
            try {
                parseGhostDetails(runOperation(server, mapOf("op" to "details", "stashDbId" to scene.id)))
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Exception) {
                Log.e(TAG, "Error getting details for ${scene.id}", ex)
                GhostDetails("", null, listOf(), ex.localizedMessage ?: "Request failed")
            }
    }
    val items =
        buildList<DialogItemEntry> {
            val found = details
            if (found == null) {
                add(DialogItem(headlineContent = { Text("Searching…") }, onClick = {}))
                return@buildList
            }
            add(
                DialogItem(
                    headlineContent = { Text(found.summary) },
                    supportingContent = found.description?.let { { Text(it, maxLines = 6, overflow = TextOverflow.Ellipsis) } },
                    onClick = {},
                    enabled = false,
                ),
            )
            add(DialogItemDivider)
            found.releases.forEach { release ->
                val info =
                    listOfNotNull(
                        Formatter.formatShortFileSize(context, release.size),
                        "${release.seeders} seeders",
                        "may be a different scene".takeUnless { release.match },
                    ).joinToString(" · ")
                add(
                    DialogItem(
                        headlineContent = { Text(release.title) },
                        supportingContent = { Text(info) },
                        onClick = { onPick(release) },
                        enabled = release.seeders > 0,
                    ),
                )
            }
            if (found.releases.isEmpty()) {
                add(DialogItem(headlineContent = { Text(found.error ?: "Not on your tracker") }, onClick = {}))
            }
            if (found.cast.isNotEmpty()) {
                add(DialogItemDivider)
                found.cast.forEach { performer ->
                    add(
                        DialogItem(
                            headlineContent = { Text("Scenes with ${performer.name}") },
                            onClick = { onPerformer(performer) },
                        ),
                    )
                }
            }
            add(DialogItem(headlineContent = { Text("Close") }, onClick = {}))
        }
    DialogPopup(
        showDialog = true,
        title = scene.title,
        dialogItems = items,
        onDismissRequest = onDismissRequest,
        waitToLoad = false,
    )
}

/** The library id of a performer from a missing scene, adding them if they are new */
private suspend fun addPerformer(
    server: StashServer,
    context: Context,
    performer: GhostPerformer,
): String? =
    try {
        val result = runOperation(server, mapOf("op" to "performer", "stashDbId" to performer.id)) as? Map<*, *>
        val id = result?.get("id") as? String
        if (id == null) {
            Toast.makeText(context, "Could not add ${performer.name}", Toast.LENGTH_LONG).show()
        }
        id
    } catch (ex: CancellationException) {
        throw ex
    } catch (ex: Exception) {
        Log.e(TAG, "Error adding performer ${performer.id}", ex)
        Toast.makeText(context, ex.localizedMessage ?: "Request failed", Toast.LENGTH_LONG).show()
        null
    }

private suspend fun request(
    server: StashServer,
    context: Context,
    scene: GhostScene,
    release: GhostRelease,
): GhostState? {
    Toast.makeText(context, "Starting ${release.title}…", Toast.LENGTH_SHORT).show()
    var state: GhostState? = null
    val text =
        try {
            val result = runOperation(server, mapOf("op" to "request", "stashDbId" to scene.id, "release" to release.key)) as? Map<*, *>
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
