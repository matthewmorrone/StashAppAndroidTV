package com.github.damontecres.stashapp.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.preference.PreferenceManager
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.ProvideTextStyle
import androidx.tv.material3.Tab
import androidx.tv.material3.TabRow
import androidx.tv.material3.Text
import com.github.damontecres.stashapp.R
import com.github.damontecres.stashapp.StashApplication
import com.github.damontecres.stashapp.api.fragment.StashData
import com.github.damontecres.stashapp.data.DataType
import com.github.damontecres.stashapp.data.StashFindFilter
import com.github.damontecres.stashapp.navigation.Destination
import com.github.damontecres.stashapp.proto.TabType
import com.github.damontecres.stashapp.suppliers.FilterArgs
import com.github.damontecres.stashapp.ui.ComposeUiConfig
import com.github.damontecres.stashapp.ui.FilterViewModel
import com.github.damontecres.stashapp.ui.LocalGlobalContext
import com.github.damontecres.stashapp.ui.cards.CardContext
import com.github.damontecres.stashapp.ui.compat.isTvDevice
import com.github.damontecres.stashapp.ui.components.ghost.GhostLayer
import com.github.damontecres.stashapp.ui.filterArgsSaver
import com.github.damontecres.stashapp.ui.tryRequestFocus
import com.github.damontecres.stashapp.ui.util.OneTimeLaunchedEffect
import com.github.damontecres.stashapp.util.PageFilterKey
import com.github.damontecres.stashapp.util.StashServer
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

private val HIDDEN_TABS = setOf(TabType.GALLERIES, TabType.IMAGES, TabType.GROUPS, TabType.MARKERS)

/** Whether a grid shown now should take focus on its first item */
val LocalFocusFirstItem = compositionLocalOf { false }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabPage(
    name: AnnotatedString,
    rememberTab: Boolean,
    tabs: List<TabProvider>,
    dataType: DataType,
    modifier: Modifier = Modifier,
    showTitle: Boolean = true,
) {
    // Hidden on performer, studio and tag pages
    @Suppress("NAME_SHADOWING")
    val tabs =
        if (dataType == DataType.PERFORMER || dataType == DataType.STUDIO || dataType == DataType.TAG) {
            tabs.filterNot { it.type in HIDDEN_TABS }
        } else {
            tabs
        }
    val context = LocalContext.current
    val preferences = PreferenceManager.getDefaultSharedPreferences(context)
    val rememberTabKey = context.getString(R.string.pref_key_ui_remember_tab) + ".${dataType.name}"

    // Performer and studio pages open on their scenes
    val defaultTabIndex =
        if (dataType == DataType.PERFORMER || dataType == DataType.STUDIO) {
            tabs.indexOfFirst { it.type == TabType.SCENES }.coerceAtLeast(0)
        } else {
            0
        }
    var selectedTabIndex by rememberSaveable {
        mutableIntStateOf(
            if (rememberTab) {
                preferences.getInt(
                    rememberTabKey,
                    defaultTabIndex,
                )
            } else {
                defaultTabIndex
            },
        )
    }
    // Only the tab the page opened on takes focus, not ones passed over in the tab row
    val openingTabIndex = rememberSaveable { selectedTabIndex }
    var leftOpeningTab by rememberSaveable { mutableStateOf(false) }
    if (selectedTabIndex != openingTabIndex) leftOpeningTab = true
    // A remembered tab may no longer exist
    if (tabs.isNotEmpty() && selectedTabIndex >= tabs.size) selectedTabIndex = 0
    val tabRowFocusRequester = remember { FocusRequester() }
    var showTabRowRaw by rememberSaveable { mutableStateOf(true) }
    val showTabRow by remember { derivedStateOf { showTabRowRaw } }
    val focusRequesters = remember { List(tabs.size) { FocusRequester() } }

    var resolvedTabIndex by remember { mutableIntStateOf(selectedTabIndex) }
    if (tabs.isNotEmpty() && resolvedTabIndex >= tabs.size) resolvedTabIndex = 0
    LaunchedEffect(selectedTabIndex) {
        // Add a slight delay so if scrolling quickly through tabs, can skip rending the skipped tabs
        delay(200.milliseconds)
        resolvedTabIndex = selectedTabIndex
        if (rememberTab) {
            preferences.edit { putInt(rememberTabKey, resolvedTabIndex) }
        }
    }

    OneTimeLaunchedEffect {
        tabRowFocusRequester.tryRequestFocus()
    }
    Column(
        modifier = modifier.fillMaxSize(),
    ) {
        if (showTitle) {
            Text(
                text = name,
                color = MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.headlineLarge,
                modifier =
                    Modifier
                        .align(Alignment.CenterHorizontally),
            )
        }
        AnimatedVisibility(
            showTabRow,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            if (isTvDevice) {
                TabRow(
                    selectedTabIndex = selectedTabIndex,
                    modifier =
                        Modifier
                            .focusRestorer(focusRequesters[selectedTabIndex])
                            .focusRequester(tabRowFocusRequester),
                ) {
                    tabs.forEachIndexed { index, tab ->
                        key(index) {
                            Tab(
                                selected = index == selectedTabIndex,
                                onFocus = { selectedTabIndex = index },
                                modifier =
                                    Modifier
                                        .align(Alignment.CenterHorizontally)
                                        .focusRequester(focusRequesters[index]),
                            ) {
                                ProvideTextStyle(MaterialTheme.typography.titleMedium) {
                                    Text(
                                        text = tab.name,
                                        modifier =
                                            Modifier.padding(
                                                horizontal = 16.dp,
                                                vertical = 6.dp,
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Not tv
                PrimaryScrollableTabRow(
                    selectedTabIndex = selectedTabIndex,
                    modifier = Modifier,
                ) {
                    tabs.forEachIndexed { index, tab ->
                        key(index) {
                            androidx.compose.material3.Tab(
                                selected = index == selectedTabIndex,
                                onClick = { selectedTabIndex = index },
                                selectedContentColor = MaterialTheme.colorScheme.onSurface,
                                unselectedContentColor = MaterialTheme.colorScheme.onSurface,
                                text = {
                                    androidx.compose.material3.Text(
                                        text = tab.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier =
                                            Modifier.padding(
                                                horizontal = 16.dp,
                                                vertical = 6.dp,
                                            ),
                                    )
                                },
                                modifier =
                                    Modifier
                                        .align(Alignment.CenterHorizontally)
                                        .focusRequester(focusRequesters[index]),
                            )
                        }
                    }
                }
            }
        }
        if (tabs.isNotEmpty()) {
//            Log.i("Tabs", "resolvedTabIndex=$resolvedTabIndex")
            CompositionLocalProvider(LocalFocusFirstItem provides !leftOpeningTab) {
                tabs[resolvedTabIndex].content(this) { columns, position ->
                    showTabRowRaw = position < columns
                }
            }
        }
    }
}

data class TabProvider(
    val name: String,
    val type: TabType,
    val content: @Composable ColumnScope.(
        /**
         * Callback when grid position changes, passed to [StashGrid]. None-StashGrid can probably ignore this
         */
        positionCallback: (columns: Int, position: Int) -> Unit,
    ) -> Unit,
)

fun createTabFunc(
    server: StashServer,
    itemOnClick: ItemOnClicker<Any>,
    longClicker: LongClicker<Any>,
    composeUiConfig: ComposeUiConfig,
    ghosts: (@Composable (FilterArgs) -> GhostLayer?)? = null,
): (initialFilter: FilterArgs) -> TabProvider =
    { initialFilter ->
        val name =
            StashApplication.getApplication().getString(initialFilter.dataType.pluralStringId)
        val type =
            when (initialFilter.dataType) {
                DataType.SCENE -> TabType.SCENES
                DataType.GROUP -> TabType.GROUPS
                DataType.MARKER -> TabType.MARKERS
                DataType.PERFORMER -> TabType.PERFORMERS
                DataType.STUDIO -> TabType.STUDIOS
                DataType.TAG -> TabType.TAGS
                DataType.IMAGE -> TabType.IMAGES
                DataType.GALLERY -> TabType.GALLERIES
            }
        TabProvider(name, type) { positionCallback ->
            var filter by rememberSaveable(name, saver = filterArgsSaver) {
                mutableStateOf(
                    initialFilter,
                )
            }
            StashGridTab(
                name = name,
                server = server,
                initialFilter = filter,
                itemOnClick = itemOnClick,
                longClicker = longClicker,
                modifier = Modifier,
                positionCallback = positionCallback,
                composeUiConfig = composeUiConfig,
                onFilterChange = {
                    filter = it
                },
                ghosts = if (initialFilter.dataType == DataType.SCENE) ghosts?.invoke(filter) else null,
            )
        }
    }

@Composable
fun StashGridTab(
    name: String,
    server: StashServer,
    initialFilter: FilterArgs,
    itemOnClick: ItemOnClicker<Any>,
    longClicker: LongClicker<Any>,
    composeUiConfig: ComposeUiConfig,
    onFilterChange: (FilterArgs) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FilterViewModel = viewModel(key = name),
    positionCallback: ((columns: Int, position: Int) -> Unit)? = null,
    subToggleLabel: String? = null,
    onSubToggleCheck: ((Boolean) -> Unit)? = null,
    subToggleChecked: Boolean = false,
    subToggleEnabled: Boolean = true,
    cardContext: ((index: Int, item: StashData) -> CardContext)? = null,
    ghosts: GhostLayer? = null,
) {
    val navigationManager = LocalGlobalContext.current.navigationManager
    LaunchedEffect(server, initialFilter) {
        viewModel.setFilter(server, initialFilter, composeUiConfig.cardSettings.columns)
    }
    val pager by viewModel.pager.observeAsState()
    val focusFirstItem = LocalFocusFirstItem.current
    pager?.let { newPager ->
        StashGridControls(
            server = server,
            pager = newPager,
            initialPosition = if (focusFirstItem) 0 else -1,
            itemOnClick = itemOnClick,
            longClicker = longClicker,
            filterUiMode = FilterUiMode.CREATE_FILTER,
            createFilter = {
                navigationManager.navigate(
                    Destination.CreateFilter(
                        dataType = newPager.filter.dataType,
                        startingFilter = newPager.filter,
                    ),
                )
            },
            modifier = modifier,
            positionCallback = positionCallback,
            uiConfig = composeUiConfig,
            updateFilter = { onFilterChange?.invoke(it) },
            letterPosition = viewModel::findLetterPosition,
            subToggleLabel = subToggleLabel,
            onSubToggleCheck = onSubToggleCheck,
            subToggleChecked = subToggleChecked,
            subToggleEnabled = subToggleEnabled,
            requestFocus = focusFirstItem,
            cardContext = cardContext,
            ghosts = ghosts,
        )
    }
}

fun tabFindFilter(
    server: StashServer,
    pageFilterKey: PageFilterKey,
): StashFindFilter? =
    server.serverPreferences
        .getDefaultPageFilter(pageFilterKey)
        .findFilter
        ?.withResolvedRandom()
