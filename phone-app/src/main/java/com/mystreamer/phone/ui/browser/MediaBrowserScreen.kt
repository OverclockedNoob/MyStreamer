package com.mystreamer.phone.ui.browser

import com.mystreamer.phone.ui.components.AppIcons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mystreamer.phone.data.model.VideoFile
import com.mystreamer.phone.ui.components.MediaSearchBar
import com.mystreamer.phone.ui.components.VideoCard
import com.mystreamer.phone.ui.components.rememberVideoImageLoader

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable fun MediaBrowserScreen(
    vm: MediaBrowserViewModel,
    mediaGranted: Boolean,
    onRequestPermission: () -> Unit,
    onChooseTv: () -> Unit,
    onPlay: (VideoFile) -> Unit,
    onQueue: (VideoFile) -> Unit,
    onOpenQueue: () -> Unit,
    onSettings: () -> Unit,
    onRemote: () -> Unit,
) {
    val videos by vm.videos.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val sort by vm.sort.collectAsStateWithLifecycle()
    val grouping by vm.groupFolders.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val scanError by vm.scanError.collectAsStateWithLifecycle()
    val device by vm.session.device.collectAsStateWithLifecycle()
    val connected by vm.session.connected.collectAsStateWithLifecycle()
    val current by vm.session.current.collectAsStateWithLifecycle()
    val queue by vm.session.queue.collectAsStateWithLifecycle()
    val imageLoader = rememberVideoImageLoader()
    var sortExpanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("MY LIBRARY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text("MyStreamer", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onOpenQueue) {
                BadgedBox(badge = { if (queue.isNotEmpty()) Badge { Text(queue.size.toString()) } }) {
                    Icon(AppIcons.queue, "Queue")
                }
            }
            IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Settings") }
        }
        OutlinedButton(onClick = onChooseTv, modifier = Modifier.fillMaxWidth()) {
            Icon(AppIcons.tv, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.size(8.dp))
            Text(if (connected && device != null) "Connected to ${device!!.name}" else if (device != null) "TV disconnected · tap to reconnect" else "Find a TV")
        }
        if (current != null) TextButton(onClick = onRemote, modifier = Modifier.align(Alignment.End)) { Text("Open remote  →") }
        MediaSearchBar(query = query, onQueryChange = { vm.query.value = it }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box {
                FilterChip(selected = true, onClick = { sortExpanded = true }, label = { Text("Sort: ${sort.label} ▾") })
                DropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                    SortOrder.entries.forEach { order -> DropdownMenuItem(text = { Text(order.label) }, onClick = { vm.sort.value = order; sortExpanded = false }) }
                }
            }
            FilterChip(selected = grouping, onClick = { vm.groupFolders.value = !grouping }, label = { Text("Folders") })
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { if (mediaGranted) vm.refresh() else onRequestPermission() }) { Icon(Icons.Default.Refresh, "Rescan media") }
        }
        if (scanError != null) Text(scanError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        if (loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else if (!mediaGranted) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Allow media access to browse your files.")
                    TextButton(onClick = onRequestPermission) { Text("Grant access") }
                }
            }
        } else if (videos.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(if (query.isBlank()) "No accessible .mp4 files found." else "No matching .mp4 files.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (grouping) {
                    videos.groupBy { it.folder }.toSortedMap(String.CASE_INSENSITIVE_ORDER).forEach { (folder, files) ->
                        item(key = "folder:$folder", span = { GridItemSpan(maxLineSpan) }) {
                            Text(folder, modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        items(files, key = { it.uri.toString() }) { video -> VideoCard(video, imageLoader, { onPlay(video) }, { onQueue(video) }) }
                    }
                } else {
                    items(videos, key = { it.uri.toString() }) { video -> VideoCard(video, imageLoader, { onPlay(video) }, { onQueue(video) }) }
                }
            }
        }
    }
}
