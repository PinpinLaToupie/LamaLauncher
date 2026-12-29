// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorialauncher.data.HomeAlignment
import dev.victorialauncher.media.NowPlaying
import dev.victorialauncher.media.NowPlayingBus
import dev.victorialauncher.media.NowPlayingWidget
import dev.victorialauncher.media.isListenerEnabled
import kotlinx.coroutines.delay

/** Which player the home shows; set from the stored choice. */
object LamaMusicStyle {
    var full by mutableStateOf(true)
}

/** The complete player while something plays, the compact one otherwise or when asked for. */
@Composable
fun LamaNowPlaying(
    heightDp: Int,
    contentColor: Color,
    alignment: HomeAlignment,
    showPlaceholder: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val now by NowPlayingBus.state.collectAsState()
    val playing = now
    if (!LamaMusicStyle.full || playing == null || !isListenerEnabled(context)) {
        NowPlayingWidget(heightDp, contentColor, alignment, showPlaceholder, modifier)
    } else {
        MusicCard(playing, contentColor, modifier)
    }
}

/** "3:07", or "1:02:09" past the hour. */
fun clockOf(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600
    val m = s % 3600 / 60
    val r = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, r) else "%d:%02d".format(m, r)
}

private fun averageOf(art: Bitmap): Color? = runCatching {
    val soft = if (art.config == Bitmap.Config.HARDWARE) art.copy(Bitmap.Config.ARGB_8888, false) else art
    Color(Bitmap.createScaledBitmap(soft, 1, 1, true).getPixel(0, 0))
}.getOrNull()

@Composable
private fun MusicCard(now: NowPlaying, ink: Color, modifier: Modifier) {
    val controller = now.controller
    val tint = remember(now.art) { now.art?.let(::averageOf) } ?: ink.copy(alpha = 0.3f)
    val duration = controller.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
    var position by remember { mutableLongStateOf(0L) }
    var dragging by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(controller.sessionToken, now.isPlaying) {
        while (true) {
            val state = controller.playbackState
            position = when {
                state == null -> 0L
                state.state == PlaybackState.STATE_PLAYING ->
                    state.position + ((SystemClock.elapsedRealtime() - state.lastPositionUpdateTime) * state.playbackSpeed).toLong()
                else -> state.position
            }
            delay(500)
        }
    }
    val back = lerp(tint, Color.Black, 0.35f)
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.horizontalGradient(listOf(back.copy(alpha = 0.75f), back.copy(alpha = 0.35f))))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)).background(ink.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                val art = now.art
                if (art != null) {
                    Image(art.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(64.dp))
                } else {
                    Icon(Icons.Filled.MusicNote, contentDescription = null, tint = ink)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(now.title.ifBlank { "Lecture en cours" }, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (now.artist.isNotBlank()) {
                    Text(now.artist, color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (duration > 0) {
            Slider(
                value = dragging ?: (position.toFloat() / duration).coerceIn(0f, 1f),
                onValueChange = { dragging = it },
                onValueChangeFinished = {
                    dragging?.let { controller.transportControls.seekTo((it * duration).toLong()) }
                    dragging = null
                },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                ),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(28.dp),
            )
            Row(Modifier.fillMaxWidth()) {
                val shown = dragging?.let { (it * duration).toLong() } ?: position
                Text(clockOf(shown), color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                Text(clockOf(duration), color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { controller.transportControls.skipToPrevious() }) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = "Précédent", tint = Color.White, modifier = Modifier.size(30.dp))
            }
            IconButton(
                onClick = { if (now.isPlaying) controller.transportControls.pause() else controller.transportControls.play() },
                modifier = Modifier.size(56.dp).clip(CircleShape).background(Color.White),
            ) {
                Icon(
                    if (now.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (now.isPlaying) "Pause" else "Lecture",
                    tint = back, modifier = Modifier.size(30.dp),
                )
            }
            IconButton(onClick = { controller.transportControls.skipToNext() }) {
                Icon(Icons.Filled.SkipNext, contentDescription = "Suivant", tint = Color.White, modifier = Modifier.size(30.dp))
            }
        }
    }
}
