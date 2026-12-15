package com.longtake.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.longtake.data.Repository
import com.longtake.data.VideoTag
import com.longtake.data.VideoWithState
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** Your review, small and in quotes under its video. */
@Composable
private fun ReviewQuote(text: String) {
    Text(
        "“$text”",
        style = MaterialTheme.typography.bodySmall,
        fontStyle = FontStyle.Italic,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 4,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
    )
}

private fun VideoWithState.stars() = user?.rating ?: 0

/** A Library section as plain text: title, channel, stars, link and note for each video. */
internal fun exportText(title: String, items: List<VideoWithState>): String =
    items.withIndex().joinToString("\n\n", prefix = "$title (${items.size})\n\n") { (i, item) ->
        listOfNotNull(
            "${i + 1}. ${item.video.title} - ${item.video.channelTitle}",
            item.stars().takeIf { it > 0 }?.let { "$it/5" },
            VideoTag.of(item.user?.tag)?.label,
            "https://youtu.be/${item.video.id}",
            item.user?.note?.trim()?.takeIf { it.isNotEmpty() }?.let { "Note: $it" },
        ).joinToString("\n")
    }

private fun copyToClipboard(context: Context, text: String, count: Int) {
    val message = runCatching {
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Long Take", text))
    }.fold({ "Copied $count ${if (count == 1) "video" else "videos"}" }, { "Couldn't copy the list" })
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}

/** A small row like the ones on your profile: thumbnail, title, channel, stars and note. */
@Composable
private fun CompactRow(item: VideoWithState, onClick: () -> Unit, showNote: Boolean, handle: (@Composable () -> Unit)? = null) {
    val v = item.video
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp, end = if (handle != null) 4.dp else 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            v.thumbnailUrl, null, contentScale = ContentScale.Crop,
            modifier = Modifier.width(120.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(v.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${v.channelTitle} · ${formatDuration(v.durationSec)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val tag = VideoTag.of(item.user?.tag)
            if (item.stars() > 0 || tag != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (item.stars() > 0) Stars(item.stars())
                    if (tag != null) TagLabel(tag)
                }
            }
            val note = item.user?.note?.trim().orEmpty()
            if (showNote && note.isNotEmpty()) {
                Text("“$note”", style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
        }
        handle?.invoke()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(repo: Repository, onOpen: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var byStars by rememberSaveable { mutableStateOf(true) }
    val saved by repo.db.videos().saved().collectAsStateWithLifecycle(initialValue = emptyList())
    val watched by repo.db.videos().watched().collectAsStateWithLifecycle(initialValue = emptyList())
    val rated by repo.db.videos().ratedOrNoted().collectAsStateWithLifecycle(initialValue = emptyList())
    val ranked by repo.db.videos().ratedByStars().collectAsStateWithLifecycle(initialValue = emptyList())
    val checking by repo.checking.collectAsStateWithLifecycle()

    val onToggleSave: (VideoWithState) -> Unit = { item -> scope.launch { repo.setSaved(item.video.id, item.user?.saved != true) } }
    val onToggleWatched: (VideoWithState) -> Unit = { item -> scope.launch { repo.setWatched(item.video.id, item.user?.watched != true) } }
    val ratedHeader: @Composable () -> Unit = {
        Column(Modifier.padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = byStars, onClick = { byStars = true }, label = { Text("Most stars") })
                FilterChip(selected = !byStars, onClick = { byStars = false }, label = { Text("Recent") })
            }
            if (!byStars) Text(
                "Videos you've rated or written notes on, most recent first.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
    val noteBelow: @Composable (VideoWithState) -> Unit = { item ->
        item.user?.note?.trim()?.takeIf { it.isNotEmpty() }?.let { ReviewQuote(it) }
    }

    val list = when (tab) { 0 -> saved; 1 -> watched; else -> if (byStars) ranked else rated }
    val section = when (tab) { 0 -> "Saved"; 1 -> "Watched"; else -> "Rated & notes" }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Library") },
            actions = {
                TextButton(onClick = { copyToClipboard(context, exportText(section, list), list.size) }, enabled = list.isNotEmpty()) {
                    Text("Copy list")
                }
            },
        )
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            TabRow(selectedTabIndex = tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text("Saved (${saved.size})") })
                Tab(tab == 1, { tab = 1 }, text = { Text("Watched (${watched.size})") })
                Tab(tab == 2, { tab = 2 }, text = { Text("Rated & notes", maxLines = 1, overflow = TextOverflow.Ellipsis) })
            }
            if (tab == 2 && byStars && ranked.isNotEmpty()) {
                RankedList(
                    items = ranked, checking = checking, onOpen = onOpen,
                    onToggleSave = onToggleSave, onToggleWatched = onToggleWatched,
                    header = ratedHeader, below = noteBelow,
                    onSaveRanks = { ranks -> scope.launch { repo.setRanks(ranks) } },
                )
                return@Column
            }
            VideoList(
                items = list,
                checking = checking,
                onOpen = onOpen,
                onToggleSave = onToggleSave,
                onToggleWatched = onToggleWatched,
                header = if (tab == 2) ratedHeader else null,
                row = if (tab == 0) null else { item -> CompactRow(item, { onOpen(item.video.id) }, showNote = tab == 2) },
                empty = {
                    when (tab) {
                        0 -> EmptyMessage("Nothing saved yet", "Tap the bookmark on any video to save it for later.")
                        1 -> EmptyMessage("No watched videos yet", "Videos you open from this app are logged here. You can also import your YouTube history in Settings.")
                        else -> EmptyMessage("No ratings or notes yet", "Open a video to rate it or write down your thoughts.")
                    }
                },
            )
        }
    }
}

/**
 * Your ratings, most stars first. Hold and drag a video to move it, but only among videos with the
 * same stars, so a 4-star video can never sit above a 5-star one. Notes without stars stay at the bottom.
 */
@Composable
private fun RankedList(
    items: List<VideoWithState>,
    checking: Set<String>,
    onOpen: (String) -> Unit,
    onToggleSave: (VideoWithState) -> Unit,
    onToggleWatched: (VideoWithState) -> Unit,
    header: @Composable () -> Unit,
    below: @Composable (VideoWithState) -> Unit,
    onSaveRanks: (Map<String, Double>) -> Unit,
) {
    // The order on screen; it follows the saved order except mid-drag.
    var order by remember { mutableStateOf(items) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(items) { if (!dragging) order = items }

    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val a = order.indexOfFirst { it.video.id == from.key }
        val b = order.indexOfFirst { it.video.id == to.key }
        // Only swap with a video that has the same stars.
        if (a >= 0 && b >= 0 && order[a].stars() == order[b].stars()) {
            order = order.toMutableList().apply { add(b, removeAt(a)) }
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    // After a drop, give the moved video a rank between its new neighbours, so only it needs saving.
    fun dropped(id: String) {
        dragging = false
        val moved = order.firstOrNull { it.video.id == id } ?: return
        val tier = order.filter { it.stars() == moved.stars() }
        val i = tier.indexOf(moved)
        val cur = moved.user?.rank ?: return
        val prev = tier.getOrNull(i - 1)?.user?.rank
        val next = tier.getOrNull(i + 1)?.user?.rank
        if ((prev == null || prev < cur) && (next == null || cur < next)) return // didn't move
        val r = when {
            prev != null && next != null -> (prev + next) / 2
            prev != null -> prev + 1
            next != null -> next - 1
            else -> return
        }
        // Two ranks too close to fit one between (or equal): number the whole star count afresh.
        if ((prev != null && r <= prev) || (next != null && r >= next)) {
            onSaveRanks(tier.mapIndexed { k, t -> t.video.id to k.toDouble() }.toMap())
        } else {
            onSaveRanks(mapOf(id to r))
        }
    }

    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 24.dp)) {
        item(key = "header") { header() }
        items(order, key = { it.video.id }) { item ->
            val canDrag = item.stars() > 0
            ReorderableItem(reorderState, key = item.video.id, enabled = canDrag) { isDragging ->
                val lift by animateDpAsState(if (isDragging) 8.dp else 0.dp, label = "lift")
                Surface(
                    shadowElevation = lift,
                    modifier = Modifier.longPressDraggableHandle(
                        enabled = canDrag,
                        onDragStarted = {
                            dragging = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDragStopped = { dropped(item.video.id) },
                    ),
                ) {
                    CompactRow(item, { onOpen(item.video.id) }, showNote = true, handle = if (!canDrag) null else {
                        {
                            Icon(
                                Icons.Filled.DragHandle, contentDescription = "Drag to reorder",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .draggableHandle(
                                        onDragStarted = {
                                            dragging = true
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onDragStopped = { dropped(item.video.id) },
                                    )
                                    .padding(12.dp)
                                    .size(24.dp),
                            )
                        }
                    })
                }
            }
        }
    }
}
