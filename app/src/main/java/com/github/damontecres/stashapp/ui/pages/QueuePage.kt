package com.github.damontecres.stashapp.ui.pages

import android.text.format.Formatter
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.github.damontecres.stashapp.ui.components.ghost.QueueItem
import com.github.damontecres.stashapp.ui.components.ghost.etaText
import com.github.damontecres.stashapp.ui.components.ghost.parseQueue
import com.github.damontecres.stashapp.ui.components.ghost.runOperation
import com.github.damontecres.stashapp.ui.components.ghost.stateText
import com.github.damontecres.stashapp.util.StashServer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

private const val TAG = "QueuePage"

/** What qBittorrent is doing, refreshed while the page is open */
@Composable
fun QueuePage(
    server: StashServer,
    modifier: Modifier = Modifier,
) {
    var items by remember { mutableStateOf<List<QueueItem>>(listOf()) }
    var status by remember { mutableStateOf<String?>("Loading…") }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(server, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                try {
                    val (found, error) = parseQueue(runOperation(server, mapOf("op" to "queue")))
                    items = found
                    status = error ?: if (found.isEmpty()) "Nothing in the queue" else null
                } catch (ex: CancellationException) {
                    throw ex
                } catch (ex: Exception) {
                    Log.w(TAG, "Could not get the queue", ex)
                    status = ex.localizedMessage
                }
                delay(3.seconds)
            }
        }
    }
    Column(modifier = modifier.fillMaxSize()) {
        status?.let {
            Text(it, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(16.dp))
        }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(items) { QueueRow(it) }
        }
    }
}

@Composable
private fun QueueRow(item: QueueItem) {
    val context = LocalContext.current
    val size = { bytes: Long -> Formatter.formatShortFileSize(context, bytes) }
    val info =
        listOfNotNull(
            stateText(item.state),
            "${(item.progress * 100).toInt()}% of ${size(item.size)}",
            "↓ ${size(item.downSpeed)}/s".takeIf { item.downSpeed > 0 },
            "↑ ${size(item.upSpeed)}/s".takeIf { item.upSpeed > 0 },
            etaText(item.eta).takeIf { item.progress < 1 },
        ).joinToString(" · ")
    // Focusable so the remote can scroll the list
    ListItem(
        selected = false,
        onClick = {},
        headlineContent = { Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(info)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(item.progress.coerceIn(0f, 1f))
                            .height(4.dp)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }
        },
    )
}
