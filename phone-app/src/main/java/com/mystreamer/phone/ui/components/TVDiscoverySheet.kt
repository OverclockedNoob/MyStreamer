package com.mystreamer.phone.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mystreamer.phone.data.model.TVDevice

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun TVDiscoverySheet(devices: List<TVDevice>, message: String, onDismiss: () -> Unit, onSelect: (TVDevice) -> Unit) {
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("9090") }
    var invalid by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Available TVs", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            devices.forEach { device ->
                Row(Modifier.fillMaxWidth().clickable { onSelect(device) }.padding(vertical = 12.dp)) {
                    Icon(AppIcons.tv, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(14.dp))
                    Column { Text(device.name, fontWeight = FontWeight.SemiBold); Text("${device.host}:${device.port}", style = MaterialTheme.typography.bodySmall) }
                }
                Divider()
            }
            Spacer(Modifier.height(4.dp))
            Text("Connect manually", style = MaterialTheme.typography.titleMedium)
            Text("Find the TV IP on its MyStreamer screen.", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(host, { host = it; invalid = false }, label = { Text("TV IPv4 address") }, singleLine = true,
                    modifier = Modifier.weight(1f), isError = invalid, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                OutlinedTextField(port, { port = it; invalid = false }, label = { Text("Port") }, singleLine = true,
                    modifier = Modifier.width(104.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
            if (invalid) Text("Enter a valid IPv4 address and port (1–65535).", color = MaterialTheme.colorScheme.error)
            Button(onClick = {
                val parts = host.trim().split('.')
                val validIp = parts.size == 4 && parts.all { it.isNotEmpty() && it.all(Char::isDigit) && (it.toIntOrNull() ?: -1) in 0..255 }
                val parsedPort = port.toIntOrNull()
                if (!validIp || parsedPort !in 1..65535) invalid = true
                else onSelect(TVDevice("Manual TV", host.trim(), parsedPort!!))
            }, modifier = Modifier.fillMaxWidth()) { Text("Connect") }
        }
    }
}
