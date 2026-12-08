package com.github.damontecres.stashapp.ui.components.ghost

import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.github.damontecres.stashapp.api.RunPluginOperationMutation
import com.github.damontecres.stashapp.presenters.ScenePresenter
import com.github.damontecres.stashapp.ui.ComposeUiConfig
import com.github.damontecres.stashapp.ui.cards.RootCard
import com.github.damontecres.stashapp.ui.components.DialogItem
import com.github.damontecres.stashapp.ui.components.DialogPopup
import com.github.damontecres.stashapp.util.MutationEngine
import com.github.damontecres.stashapp.util.StashServer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val TAG = "GhostScenesTab"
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

/**
 * StashDB scenes missing from the library for a studio or performer
 *
 * @param kind "studio" or "performer"
 */
@Composable
fun GhostScenesTab(
    server: StashServer,
    kind: String,
    localId: String,
    uiConfig: ComposeUiConfig,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scenes = remember(server, localId) { mutableStateListOf<GhostScene>() }
    var nextPage by remember(server, localId) { mutableStateOf<Int?>(1) }
    var loading by remember(server, localId) { mutableStateOf(false) }
    var message by remember(server, localId) { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<GhostScene?>(null) }
    val gridState = rememberLazyGridState()

    suspend fun load(page: Int) {
        loading = true
        try {
            val result =
                parseGhostPage(runOperation(server, mapOf("op" to "list", "kind" to kind, "id" to localId, "page" to page)))
            val known = scenes.mapTo(mutableSetOf()) { it.id }
            scenes.addAll(result.scenes.filter { it.id !in known })
            message = result.error
            nextPage = result.nextPage
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Exception) {
            Log.e(TAG, "Error listing $kind $localId", ex)
            message = ex.localizedMessage
            nextPage = null
        }
        loading = false
    }

    val nearEnd =
        (
            gridState.layoutInfo.visibleItemsInfo
                .lastOrNull()
                ?.index ?: 0
        ) >=
            scenes.size - uiConfig.cardSettings.columns * 3
    // Also runs again after a page with nothing new, so the tab doesn't look empty
    LaunchedEffect(server, localId, nextPage, nearEnd) {
        val page = nextPage
        if (page != null && (nearEnd || scenes.isEmpty())) {
            load(page)
        }
    }

    Column(modifier = modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        val status =
            message ?: when {
                scenes.isNotEmpty() -> null
                loading || nextPage != null -> "Looking on StashDB…"
                else -> "Nothing missing"
            }
        if (status != null) {
            Text(
                text = status,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(8.dp),
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(uiConfig.cardSettings.columns),
            state = gridState,
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            itemsIndexed(scenes, key = { _, scene -> scene.id }) { _, scene ->
                RootCard(
                    item = scene,
                    onClick = { selected = scene },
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
                    modifier = Modifier.alpha(if (scene.state == GhostState.DOWNLOADING) .7f else .4f),
                )
            }
        }
    }

    selected?.let { scene ->
        DialogPopup(
            showDialog = true,
            title = scene.title,
            dialogItems =
                listOf(
                    DialogItem(
                        headlineContent = { Text("Download this scene") },
                        onClick = {
                            scope.launch {
                                val text =
                                    try {
                                        val result =
                                            runOperation(server, mapOf("op" to "request", "stashDbId" to scene.id)) as? Map<*, *>
                                        val index = scenes.indexOfFirst { it.id == scene.id }
                                        if (index >= 0 && result?.get("state") in setOf("requested", "downloading")) {
                                            scenes[index] = scene.copy(state = GhostState.DOWNLOADING)
                                        }
                                        result?.get("message") as? String ?: "No answer from the ghost-scenes plugin"
                                    } catch (ex: CancellationException) {
                                        throw ex
                                    } catch (ex: Exception) {
                                        Log.e(TAG, "Error requesting ${scene.id}", ex)
                                        ex.localizedMessage ?: "Request failed"
                                    }
                                Toast.makeText(context, text, Toast.LENGTH_LONG).show()
                            }
                        },
                    ),
                    DialogItem(headlineContent = { Text("Cancel") }, onClick = {}),
                ),
            onDismissRequest = { selected = null },
            waitToLoad = false,
        )
    }
}
