package com.mystreamer.phone.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mystreamer.phone.BuildConfig

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable fun SettingsScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var port by remember(settings.port) { mutableStateOf(settings.port.toString()) }
    var portError by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        Text("LOCAL SERVER", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        OutlinedTextField(port, { port = it; portError = false }, label = { Text("Port") }, singleLine = true, isError = portError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        if (portError) Text("Choose a port from 1024 to 65535.", color = MaterialTheme.colorScheme.error)
        Button(onClick = {
            val value = port.toIntOrNull()
            if (value == null || value !in 1024..65535) portError = true else vm.update(settings.copy(port = value))
        }) { Text("Save port") }
        Text("Port changes apply after the current stream stops.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Divider()
        Text("VIDEO QUALITY", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("original" to "Original", "720p" to "720p", "480p" to "480p").forEach { (value, label) ->
                FilterChip(selected = settings.quality == value, onClick = { vm.update(settings.copy(quality = value)) }, label = { Text(label) })
            }
        }
        Text("Files are always sent in original quality. Transcoding is not implemented; 720p and 480p are preferences only.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Divider()
        Text("TV BUFFER", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("small", "medium", "large").forEach { value ->
                FilterChip(selected = settings.buffer == value, onClick = { vm.update(settings.copy(buffer = value)) },
                    label = { Text(value.replaceFirstChar { it.uppercase() }) })
            }
        }
        Text("Buffer changes apply to the next item.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Divider()
        Row(Modifier.fillMaxWidth().clickable { vm.update(settings.copy(darkTheme = !settings.darkTheme)) }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text("Dark theme", fontWeight = FontWeight.SemiBold); Text("Media-friendly appearance", style = MaterialTheme.typography.bodySmall) }
            Switch(checked = settings.darkTheme, onCheckedChange = { vm.update(settings.copy(darkTheme = it)) })
        }
        Divider()
        Text("ABOUT", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text("MyStreamer ${BuildConfig.VERSION_NAME}")
        Text("Local streaming over trusted Wi-Fi. No cloud account required.", style = MaterialTheme.typography.bodySmall)
    }
}
