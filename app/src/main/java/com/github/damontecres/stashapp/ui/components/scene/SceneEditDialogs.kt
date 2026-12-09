package com.github.damontecres.stashapp.ui.components.scene

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.github.damontecres.stashapp.R
import com.github.damontecres.stashapp.data.DataType
import com.github.damontecres.stashapp.ui.ComposeUiConfig
import com.github.damontecres.stashapp.ui.components.DialogItem
import com.github.damontecres.stashapp.ui.components.DialogPopup
import com.github.damontecres.stashapp.ui.pages.SearchForDialog
import com.github.damontecres.stashapp.util.StashServer

/**
 * A list of the tags or performers on a scene, picking one removes it
 */
@Composable
fun RemoveFromSceneDialog(
    title: String,
    dataType: DataType,
    items: List<Pair<String, String>>,
    onRemove: (id: String) -> Unit,
    onDismissRequest: () -> Unit,
) {
    DialogPopup(
        showDialog = true,
        title = title,
        dialogItems =
            items.map { (id, name) ->
                DialogItem(name, dataType.iconStringId) { onRemove(id) }
            },
        onDismissRequest = onDismissRequest,
        waitToLoad = false,
    )
}

/**
 * Edit a scene's tags, performers and studio on top of whatever is showing, such as the player
 */
@Composable
fun SceneEditDialog(
    server: StashServer,
    sceneId: String,
    uiConfig: ComposeUiConfig,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    val viewModel =
        ViewModelProvider.create(
            LocalViewModelStoreOwner.current!!,
            SceneDetailsViewModel.Factory,
            MutableCreationExtras().apply {
                set(SceneDetailsViewModel.SERVER_KEY, server)
                set(SceneDetailsViewModel.SCENE_ID_KEY, sceneId)
                set(SceneDetailsViewModel.PAGE_SIZE_KEY, uiConfig.preferences.searchPreferences.maxResults)
            },
        )["edit_$sceneId", SceneDetailsViewModel::class]
    LaunchedEffect(sceneId) { viewModel.init() }

    val ready by viewModel.editReady.observeAsState(false)
    val tags by viewModel.tags.observeAsState(listOf())
    val performers by viewModel.performers.observeAsState(listOf())
    val studio by viewModel.studio.observeAsState()

    var addType by remember { mutableStateOf<DataType?>(null) }
    var removeType by remember { mutableStateOf<DataType?>(null) }

    // Changes replace the whole list on the server, so wait until the current lists are loaded
    if (!ready) {
        return
    }

    DialogPopup(
        showDialog = true,
        title = context.getString(R.string.stashapp_actions_edit) + "...",
        dialogItems =
            buildList {
                add(
                    DialogItem(context.getString(R.string.add_tag), DataType.TAG.iconStringId) {
                        addType = DataType.TAG
                    },
                )
                if (tags.isNotEmpty()) {
                    add(
                        DialogItem(context.getString(R.string.remove_tag), DataType.TAG.iconStringId) {
                            removeType = DataType.TAG
                        },
                    )
                }
                add(
                    DialogItem(context.getString(R.string.add_performer), DataType.PERFORMER.iconStringId) {
                        addType = DataType.PERFORMER
                    },
                )
                if (performers.isNotEmpty()) {
                    add(
                        DialogItem(context.getString(R.string.remove_performer), DataType.PERFORMER.iconStringId) {
                            removeType = DataType.PERFORMER
                        },
                    )
                }
                add(
                    DialogItem(context.getString(R.string.set_studio), DataType.STUDIO.iconStringId) {
                        addType = DataType.STUDIO
                    },
                )
            },
        onDismissRequest = onDismissRequest,
        dismissOnClick = false,
        waitToLoad = false,
    )
    when (removeType) {
        DataType.TAG -> {
            RemoveFromSceneDialog(
                title = context.getString(R.string.remove_tag),
                dataType = DataType.TAG,
                items = tags.map { it.id to it.name },
                onRemove = viewModel::removeTag,
                onDismissRequest = { removeType = null },
            )
        }

        DataType.PERFORMER -> {
            RemoveFromSceneDialog(
                title = context.getString(R.string.remove_performer),
                dataType = DataType.PERFORMER,
                items = performers.map { it.id to it.name },
                onRemove = viewModel::removePerformer,
                onDismissRequest = { removeType = null },
            )
        }

        else -> {}
    }
    SearchForDialog(
        show = addType != null,
        dataType = addType ?: DataType.TAG,
        onItemClick = { item ->
            when (addType) {
                DataType.TAG -> {
                    viewModel.addTag(item.id)
                }

                DataType.PERFORMER -> {
                    viewModel.addPerformer(item.id)
                }

                DataType.STUDIO -> {
                    viewModel.setStudio(item.id)
                }

                else -> {}
            }
            addType = null
        },
        onDismissRequest = { addType = null },
        dialogTitle = null,
        dismissOnClick = false,
        uiConfig = uiConfig,
        excludeIds =
            when (addType) {
                DataType.TAG -> tags.map { it.id }.toSet()
                DataType.PERFORMER -> performers.map { it.id }.toSet()
                DataType.STUDIO -> setOfNotNull(studio?.id)
                else -> emptySet()
            },
    )
}
