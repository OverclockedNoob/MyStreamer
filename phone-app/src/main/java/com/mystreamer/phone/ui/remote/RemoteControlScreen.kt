package com.mystreamer.phone.ui.remote

import com.mystreamer.phone.ui.components.AppIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import android.widget.Toast
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mystreamer.phone.util.FormatUtils

@Composable fun RemoteControlScreen(vm: RemoteViewModel, onBack: () -> Unit, onQueue: () -> Unit) {
    val status by vm.session.status.collectAsStateWithLifecycle()
    val current by vm.session.current.collectAsStateWithLifecycle()
    val device by vm.session.device.collectAsStateWithLifecycle()
    val connected by vm.session.connected.collectAsStateWithLifecycle()
    val queue by vm.session.queue.collectAsStateWithLifecycle()
    val streamUrl by vm.session.streamUrl.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var dragging by remember { mutableStateOf(false) }
    var seek by remember { mutableFloatStateOf(0f) }
    val duration = status.duration.takeIf { it > 0 } ?: current?.duration ?: 0L
    LaunchedEffect(status.position, duration) {
        if (!dragging) seek = if (duration > 0) (status.position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Library") }
            Column(Modifier.weight(1f)) {
                Text("REMOTE CONTROL", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(device?.name ?: "TV", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onQueue) { Text("Queue (${queue.size})") }
        }
        Spacer(Modifier.height(22.dp))
        Box(Modifier.size(168.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(28.dp)), contentAlignment = Alignment.Center) {
            Icon(AppIcons.movie, null, modifier = Modifier.size(78.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(20.dp))
        Text(current?.title ?: status.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(if (connected) status.state.replaceFirstChar { it.uppercase() } else "Reconnecting…",
            modifier = Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.primary)
        status.error?.let { Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp)) }
        Spacer(Modifier.height(18.dp))
        Slider(value = seek, onValueChange = { dragging = true; seek = it }, onValueChangeFinished = {
            vm.command("seek", (seek.toDouble() * duration).toLong()); dragging = false
        }, enabled = connected && duration > 0, modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(FormatUtils.duration(if (dragging) (seek.toDouble() * duration).toLong() else status.position), style = MaterialTheme.typography.labelMedium)
            Text(FormatUtils.duration(duration), style = MaterialTheme.typography.labelMedium)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = vm::previous, enabled = connected) { Icon(AppIcons.previous, "Previous") }
            IconButton(onClick = { vm.command("rewind", 10_000) }, enabled = connected) { Icon(AppIcons.rewind, "Rewind 10 seconds") }
            FilledIconButton(onClick = { vm.command(if (status.state == "playing") "pause" else "play") }, enabled = connected,
                modifier = Modifier.size(64.dp)) {
                Icon(if (status.state == "playing") AppIcons.pause else Icons.Default.PlayArrow, if (status.state == "playing") "Pause" else "Play", modifier = Modifier.size(34.dp))
            }
            IconButton(onClick = { vm.command("forward", 10_000) }, enabled = connected) { Icon(AppIcons.forward, "Forward 10 seconds") }
            IconButton(onClick = vm::next, enabled = connected) { Icon(AppIcons.next, "Next") }
        }
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.command("volume_down") }, enabled = connected) { Icon(AppIcons.volumeDown, "Volume down") }
                Text("${status.volume}%", style = MaterialTheme.typography.labelLarge)
                IconButton(onClick = { vm.command("volume_up") }, enabled = connected) { Icon(AppIcons.volumeUp, "Volume up") }
                IconButton(onClick = { vm.command("subtitle_toggle") }, enabled = connected) { Icon(AppIcons.subtitles, "Toggle subtitles") }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = vm::stop, modifier = Modifier.weight(1f)) { Icon(AppIcons.stop, null); Text("Stop") }
            OutlinedButton(onClick = vm::disconnect, modifier = Modifier.weight(1f)) { Text("Disconnect") }
        }
        if (streamUrl != null) TextButton(onClick = {
            clipboard.setText(AnnotatedString(streamUrl!!))
            Toast.makeText(context, "Private stream URL copied", Toast.LENGTH_SHORT).show()
        }) { Text("Copy test URL") }
        Text("The test URL grants access to this file; share it only on trusted Wi-Fi.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Text("TV volume control depends on HDMI and device settings.", modifier = Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}
