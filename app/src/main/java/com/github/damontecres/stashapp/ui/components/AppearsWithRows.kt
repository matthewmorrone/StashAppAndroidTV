package com.github.damontecres.stashapp.ui.components

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.apollographql.apollo.api.Optional
import com.github.damontecres.stashapp.api.fragment.StashData
import com.github.damontecres.stashapp.api.type.CriterionModifier
import com.github.damontecres.stashapp.api.type.FindFilterType
import com.github.damontecres.stashapp.api.type.MultiCriterionInput
import com.github.damontecres.stashapp.api.type.SceneFilterType
import com.github.damontecres.stashapp.api.type.SortDirectionEnum
import com.github.damontecres.stashapp.ui.ComposeUiConfig
import com.github.damontecres.stashapp.util.QueryEngine
import com.github.damontecres.stashapp.util.StashServer
import com.github.damontecres.stashapp.util.groupByCoPerformer
import kotlinx.coroutines.CancellationException

private const val TAG = "AppearsWithRows"

private data class CoPerformerRow(
    val name: String,
    /** The co-performer, then the scenes together */
    val items: List<StashData>,
)

/** One row per performer appearing with this one, scrolling right through their scenes together */
@Composable
fun AppearsWithRows(
    server: StashServer,
    performerId: String,
    uiConfig: ComposeUiConfig,
    itemOnClick: ItemOnClicker<Any>,
    longClicker: LongClicker<Any>,
    modifier: Modifier = Modifier,
) {
    var rows by remember(server, performerId) { mutableStateOf<List<CoPerformerRow>?>(null) }
    var error by remember(server, performerId) { mutableStateOf<String?>(null) }
    LaunchedEffect(server, performerId) {
        try {
            val queryEngine = QueryEngine(server)
            val scenes =
                queryEngine.findScenes(
                    findFilter =
                        FindFilterType(
                            per_page = Optional.present(-1),
                            sort = Optional.present("date"),
                            direction = Optional.present(SortDirectionEnum.DESC),
                        ),
                    sceneFilter =
                        SceneFilterType(
                            performers =
                                Optional.present(
                                    MultiCriterionInput(
                                        value = Optional.present(listOf(performerId)),
                                        modifier = CriterionModifier.INCLUDES,
                                    ),
                                ),
                        ),
                    useRandom = false,
                )
            val groups = groupByCoPerformer(scenes, performerId) { scene -> scene.performers.map { it.id } }
            val performers =
                if (groups.isEmpty()) {
                    mapOf()
                } else {
                    queryEngine.findPerformers(performerIds = groups.map { it.first }).associateBy { it.id }
                }
            rows =
                groups.mapNotNull { (id, together) ->
                    performers[id]?.let { CoPerformerRow(it.name, listOf<StashData>(it) + together) }
                }
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Exception) {
            Log.e(TAG, "Error loading scenes for performer $performerId", ex)
            error = ex.localizedMessage
        }
    }

    val found = rows
    if (found.isNullOrEmpty()) {
        Text(
            text = error ?: if (found == null) "Loading…" else "No scenes with other performers",
            color = MaterialTheme.colorScheme.onBackground,
            modifier = modifier.padding(16.dp),
        )
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(found, key = { it.items.first().id }) { row ->
            ItemsRow(
                title = row.name,
                items = row.items,
                uiConfig = uiConfig,
                itemOnClick = itemOnClick,
                longClicker = longClicker,
            )
        }
    }
}
