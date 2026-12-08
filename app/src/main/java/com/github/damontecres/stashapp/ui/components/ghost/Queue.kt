package com.github.damontecres.stashapp.ui.components.ghost

import java.util.Locale

data class QueueItem(
    val name: String,
    /** 0 to 1 */
    val progress: Float,
    val state: String,
    val downSpeed: Long,
    val upSpeed: Long,
    /** Seconds */
    val eta: Long,
    val size: Long,
)

fun parseQueue(raw: Any?): Pair<List<QueueItem>, String?> {
    val map = raw as? Map<*, *> ?: return listOf<QueueItem>() to "No answer from the ghost-scenes plugin"
    val items =
        (map["torrents"] as? List<*>).orEmpty().mapNotNull { item ->
            val torrent = item as? Map<*, *> ?: return@mapNotNull null

            fun long(key: String) = (torrent[key] as? Number)?.toLong() ?: 0L
            QueueItem(
                name = torrent["name"] as? String ?: return@mapNotNull null,
                progress = (torrent["progress"] as? Number)?.toFloat() ?: 0f,
                state = torrent["state"] as? String ?: "",
                downSpeed = long("dlspeed"),
                upSpeed = long("upspeed"),
                eta = long("eta"),
                size = long("size"),
            )
        }
    return items to map["error"] as? String
}

/** qBittorrent's state names in words */
fun stateText(state: String): String =
    when (state) {
        "downloading", "forcedDL" -> "Downloading"
        "metaDL", "forcedMetaDL" -> "Getting details"
        "stalledDL" -> "Waiting for seeders"
        "queuedDL", "queuedUP" -> "Queued"
        "pausedDL", "stoppedDL" -> "Paused"
        "uploading", "forcedUP", "stalledUP" -> "Seeding"
        "pausedUP", "stoppedUP" -> "Finished"
        "checkingDL", "checkingUP", "checkingResumeData" -> "Checking"
        "missingFiles" -> "Files missing"
        "error" -> "Error"
        else -> state
    }

fun etaText(seconds: Long): String? =
    when {
        // qBittorrent uses 100 days for "unknown"
        seconds <= 0 || seconds >= 8_640_000 -> null

        seconds < 60 -> "${seconds}s left"

        seconds < 3600 -> "${seconds / 60} min left"

        else -> String.format(Locale.US, "%d h %02d min left", seconds / 3600, seconds % 3600 / 60)
    }
