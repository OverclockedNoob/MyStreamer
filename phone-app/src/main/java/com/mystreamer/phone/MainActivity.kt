package com.mystreamer.phone

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mystreamer.phone.data.model.TVDevice
import com.mystreamer.phone.data.model.VideoFile
import com.mystreamer.phone.ui.browser.MediaBrowserScreen
import com.mystreamer.phone.ui.browser.MediaBrowserViewModel
import com.mystreamer.phone.ui.components.TVDiscoverySheet
import com.mystreamer.phone.ui.queue.QueueScreen
import com.mystreamer.phone.ui.queue.QueueViewModel
import com.mystreamer.phone.ui.remote.RemoteControlScreen
import com.mystreamer.phone.ui.remote.RemoteViewModel
import com.mystreamer.phone.ui.settings.SettingsScreen
import com.mystreamer.phone.ui.settings.SettingsViewModel
import com.mystreamer.phone.ui.splash.SplashScreen
import com.mystreamer.phone.ui.theme.MyStreamerTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AppRoot() }
    }
}

@Composable private fun AppRoot(settings: SettingsViewModel = hiltViewModel()) {
    val preferences by settings.settings.collectAsStateWithLifecycle()
    MyStreamerTheme(preferences.darkTheme) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            var splash by remember { mutableStateOf(true) }
            LaunchedEffect(Unit) { delay(1_500); splash = false }
            if (splash) SplashScreen() else PhoneContent(settings)
        }
    }
}

private fun permissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED, Manifest.permission.POST_NOTIFICATIONS)
    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}
private fun hasSomeMediaAccess(context: android.content.Context): Boolean {
    val candidates = when {
        Build.VERSION.SDK_INT >= 34 -> listOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        Build.VERSION.SDK_INT >= 33 -> listOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO)
        else -> listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    return candidates.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
}

@Composable private fun PhoneContent(settings: SettingsViewModel) {
    val browser: MediaBrowserViewModel = hiltViewModel()
    val remote: RemoteViewModel = hiltViewModel()
    val queue: QueueViewModel = hiltViewModel()
    val session = browser.session
    val coordinator = browser.coordinator
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    val devices by browser.discovery.devices.collectAsStateWithLifecycle()
    val discoveryMessage by browser.discovery.message.collectAsStateWithLifecycle()
    val connected by session.connected.collectAsStateWithLifecycle()
    val pairDevice by session.pairingDevice.collectAsStateWithLifecycle()
    val remoteVisible by session.remoteVisible.collectAsStateWithLifecycle()
    val error by session.error.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf("browser") }
    var sheet by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<VideoFile?>(null) }
    var mediaGranted by remember { mutableStateOf(hasSomeMediaAccess(context)) }
    var explainPermission by remember { mutableStateOf(false) }
    var pin by remember(pairDevice) { mutableStateOf("") }
    var pairingBusy by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        mediaGranted = hasSomeMediaAccess(context)
        if (mediaGranted) browser.refresh() else explainPermission = true
    }
    LaunchedEffect(Unit) {
        if (!mediaGranted) permissionLauncher.launch(permissions()) else browser.refresh()
    }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = hasSomeMediaAccess(context)
                if (granted && !mediaGranted) browser.refresh()
                mediaGranted = granted
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(remoteVisible) {
        if (remoteVisible) page = "remote" else if (page == "remote") page = "browser"
    }
    LaunchedEffect(connected, pending) {
        val selected = pending
        if (connected && selected != null) {
            pending = null
            sheet = false
            coordinator.play(selected)
        }
    }
    LaunchedEffect(error) {
        val message = error ?: return@LaunchedEffect
        snack.showSnackbar(message)
        if (session.error.value == message) session.error.value = null
    }
    BackHandler(enabled = page != "browser") { page = "browser" }
    Box(Modifier.fillMaxSize()) {
        AnimatedContent(targetState = page, label = "page", transitionSpec = {
            (fadeIn() + slideInHorizontally { it / 10 }) togetherWith (fadeOut() + slideOutHorizontally { -it / 10 })
        }) { target ->
            when (target) {
                "remote" -> RemoteControlScreen(remote, onBack = { page = "browser" }, onQueue = { page = "queue" })
                "queue" -> QueueScreen(queue, onBack = { page = if (session.current.value != null) "remote" else "browser" })
                "settings" -> SettingsScreen(settings, onBack = { page = "browser" })
                else -> MediaBrowserScreen(browser, mediaGranted,
                    onRequestPermission = { permissionLauncher.launch(permissions()) }, onChooseTv = { sheet = true },
                    onPlay = { video -> pending = video; if (!connected) sheet = true },
                    onQueue = { video -> if (coordinator.enqueue(video)) scope.launch { snack.showSnackbar("Added to queue") } },
                    onOpenQueue = { page = "queue" }, onSettings = { page = "settings" }, onRemote = { page = "remote" })
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(12.dp))
    }
    if (sheet) TVDiscoverySheet(devices, discoveryMessage, onDismiss = { sheet = false }, onSelect = { device: TVDevice ->
        sheet = false
        scope.launch {
            if (session.current.value != null && session.device.value != device) coordinator.stop()
            coordinator.connect(device)
        }
    })
    if (pairDevice != null) AlertDialog(
        onDismissRequest = { coordinator.cancelPairing(); pending = null },
        title = { Text("Pair with ${pairDevice!!.name}") },
        text = {
            Column {
                Text("Enter the six-digit code shown on the TV. Pairing and streaming use your local Wi-Fi.")
                OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(6) }, label = { Text("TV pairing code") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                error?.takeIf { it.startsWith("Pairing") || it.startsWith("Enter") }?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(enabled = !pairingBusy && pin.length == 6, onClick = {
            scope.launch { pairingBusy = true; try { coordinator.pair(pin) } finally { pairingBusy = false } }
        }) { Text("Pair") } },
        dismissButton = { TextButton(onClick = { coordinator.cancelPairing(); pending = null }) { Text("Cancel") } },
    )
    if (explainPermission) AlertDialog(onDismissRequest = { explainPermission = false },
        title = { Text("Media access needed") },
        text = { Text("Allow video and/or audio access so MyStreamer can find your files. You can also grant access in Android settings.") },
        confirmButton = { TextButton(onClick = { explainPermission = false; permissionLauncher.launch(permissions()) }) { Text("Try again") } },
        dismissButton = { TextButton(onClick = {
            explainPermission = false
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
        }) { Text("Open settings") } })
}
