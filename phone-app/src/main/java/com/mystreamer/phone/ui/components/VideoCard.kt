package com.mystreamer.phone.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.mystreamer.phone.data.model.VideoFile
import com.mystreamer.phone.util.FormatUtils

@OptIn(ExperimentalFoundationApi::class)
@Composable fun VideoCard(video: VideoFile, imageLoader: ImageLoader, onClick: () -> Unit, onLongClick: () -> Unit) {
    val context = LocalContext.current
    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = "Add to queue")) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.55f).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(if (video.isAudio) AppIcons.audio else AppIcons.movie, null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f), modifier = Modifier.size(40.dp))
            if (!video.isAudio) {
                val request = remember(video.uri) { ImageRequest.Builder(context).data(video.uri).videoFrameMillis(1000).crossfade(true).build() }
                AsyncImage(model = request, imageLoader = imageLoader, contentDescription = null,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            Text(FormatUtils.duration(video.duration), modifier = Modifier.align(Alignment.BottomEnd).padding(7.dp)
                .clip(RoundedCornerShape(5.dp)).background(androidx.compose.ui.graphics.Color.Black.copy(alpha = .78f)).padding(horizontal = 5.dp, vertical = 2.dp),
                color = androidx.compose.ui.graphics.Color.White, style = MaterialTheme.typography.labelSmall)
        }
        Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(video.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2,
                overflow = TextOverflow.Ellipsis, minLines = 2)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(FormatUtils.size(video.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (video.isAudio) "AUDIO" else "VIDEO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable fun rememberVideoImageLoader(): ImageLoader {
    val context = LocalContext.current.applicationContext
    return remember(context) { ImageLoader.Builder(context).components { add(VideoFrameDecoder.Factory()) }.crossfade(true).build() }
}
