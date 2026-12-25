package id.pemutar.musik.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.pemutar.musik.R
import kotlinx.coroutines.delay

/** S11, first version: cover, seek bar and transport. */
@Composable
fun NowPlayingScreen(now: NowPlaying, player: PlayerConnection, onClose: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(horizontal = 24.dp, vertical = 8.dp)) {
            IconButton(onClose) {
                Icon(painterResource(R.drawable.ic_down), stringResource(R.string.close))
            }
            // Takes whatever height is left, so the controls always fit.
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Cover(now.coverUri, Modifier.padding(vertical = 16.dp).aspectRatio(1f))
            }
            Text(
                now.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                now.artist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SeekBar(now, player)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(player::previous, Modifier.size(56.dp)) {
                    Icon(
                        painterResource(R.drawable.ic_previous), stringResource(R.string.previous),
                        Modifier.size(32.dp),
                    )
                }
                FilledIconButton(player::playPause, Modifier.size(72.dp)) {
                    Icon(
                        painterResource(if (now.isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                        stringResource(if (now.isPlaying) R.string.pause else R.string.play),
                        Modifier.size(36.dp),
                    )
                }
                IconButton(player::next, Modifier.size(56.dp), enabled = now.hasNext) {
                    Icon(
                        painterResource(R.drawable.ic_next), stringResource(R.string.next),
                        Modifier.size(32.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SeekBar(now: NowPlaying, player: PlayerConnection) {
    var position by remember(now.trackId) { mutableLongStateOf(player.positionMs) }
    var dragging by remember(now.trackId) { mutableStateOf(false) }
    var dragTo by remember(now.trackId) { mutableFloatStateOf(0f) }

    // Keeps polling while paused too, so a seek from the lock screen shows.
    LaunchedEffect(now.trackId) {
        while (true) {
            position = player.positionMs
            delay(500)
        }
    }

    val duration = now.durationMs.coerceAtLeast(1).toFloat()
    val shown = (if (dragging) dragTo else position.toFloat()).coerceIn(0f, duration)
    val label = stringResource(R.string.position)
    Slider(
        value = shown,
        onValueChange = {
            dragging = true
            dragTo = it
        },
        onValueChangeFinished = {
            player.seekTo(dragTo.toLong())
            position = dragTo.toLong()
            dragging = false
        },
        valueRange = 0f..duration,
        modifier = Modifier.padding(top = 16.dp).semantics { contentDescription = label },
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(formatTime(shown.toLong()), style = MaterialTheme.typography.bodySmall)
        Text(formatTime(now.durationMs), style = MaterialTheme.typography.bodySmall)
    }
}
