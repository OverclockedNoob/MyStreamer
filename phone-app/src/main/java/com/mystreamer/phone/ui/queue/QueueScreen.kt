package com.mystreamer.phone.ui.queue

import com.mystreamer.phone.ui.components.AppIcons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mystreamer.phone.util.FormatUtils

@Composable fun QueueScreen(vm: QueueViewModel, onBack: () -> Unit) {
    val queue by vm.queue.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text("Up next", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        Text("Long-press media in your library to add it. Use arrows to reorder.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (queue.isEmpty()) Text("Your queue is empty.", modifier = Modifier.padding(vertical = 32.dp))
        else {
            Button(onClick = { vm.playNext() }, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) { Text("Play next now") }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(queue, key = { _, item -> item.id }) { index, item ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.video.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                                Text(FormatUtils.duration(item.video.duration), style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { vm.move(item.id, -1) }, enabled = index > 0) { Icon(AppIcons.up, "Move up") }
                            IconButton(onClick = { vm.move(item.id, 1) }, enabled = index < queue.lastIndex) { Icon(AppIcons.down, "Move down") }
                            IconButton(onClick = { vm.remove(item.id) }) { Icon(AppIcons.delete, "Remove") }
                        }
                    }
                }
            }
        }
    }
}
