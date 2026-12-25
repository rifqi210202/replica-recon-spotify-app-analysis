package id.pemutar.musik.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import id.pemutar.musik.R
import id.pemutar.musik.data.SongRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(viewModel: AppViewModel) {
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val scanState by viewModel.scanState.collectAsStateWithLifecycle()
    val nowPlaying by viewModel.player.nowPlaying.collectAsStateWithLifecycle()
    var playerOpen by rememberSaveable { mutableStateOf(false) }

    val current = nowPlaying
    if (playerOpen && current != null) {
        BackHandler { playerOpen = false }
        NowPlayingScreen(current, viewModel.player, onClose = { playerOpen = false })
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.songs))
                        songs?.takeIf { it.isNotEmpty() }?.let {
                            Text(
                                pluralStringResource(R.plurals.song_count, it.size, it.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    TextButton({ viewModel.scan() }, enabled = scanState != ScanState.SCANNING) {
                        Text(stringResource(R.string.rescan))
                    }
                },
            )
        },
        bottomBar = {
            if (current != null) MiniPlayer(current, viewModel.player) { playerOpen = true }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val list = songs
            when {
                !list.isNullOrEmpty() -> LazyColumn {
                    items(list, key = { it.id }) { song ->
                        SongItem(song, isCurrent = song.id == current?.trackId) {
                            viewModel.player.playFrom(song.id)
                        }
                    }
                }
                scanState == ScanState.FAILED -> Message(stringResource(R.string.scan_failed)) {
                    Button({ viewModel.scan() }) { Text(stringResource(R.string.rescan)) }
                }
                scanState == ScanState.DONE && list != null -> Message(
                    stringResource(R.string.empty_title), stringResource(R.string.empty_body),
                ) {
                    Button({ viewModel.scan() }) { Text(stringResource(R.string.rescan)) }
                }
                else -> Message(stringResource(R.string.scanning), busy = true)
            }
        }
    }
}

@Composable
private fun SongItem(song: SongRow, isCurrent: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(song.coverUri, 48.dp)
        TitleAndArtist(
            song.title,
            song.artist ?: stringResource(R.string.unknown_artist),
            highlight = isCurrent,
            Modifier.weight(1f).padding(horizontal = 12.dp),
        )
        Text(
            formatTime(song.durationMs),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MiniPlayer(now: NowPlaying, player: PlayerConnection, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onOpen)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(now.coverUri, 44.dp)
        TitleAndArtist(
            now.title, now.artist, highlight = false,
            Modifier.weight(1f).padding(horizontal = 12.dp),
        )
        PlayPauseIcon(now.isPlaying, player::playPause)
        IconButton(player::next, enabled = now.hasNext) {
            Icon(painterResource(R.drawable.ic_next), stringResource(R.string.next))
        }
    }
}

@Composable
private fun PlayPauseIcon(isPlaying: Boolean, onClick: () -> Unit) {
    IconButton(onClick) {
        Icon(
            painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
            stringResource(if (isPlaying) R.string.pause else R.string.play),
        )
    }
}

@Composable
private fun TitleAndArtist(title: String, artist: String, highlight: Boolean, modifier: Modifier) {
    Column(modifier) {
        Text(
            title, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (highlight) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
        )
        Text(
            artist, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Album cover over a note icon, which stays visible when there is no cover. */
@Composable
private fun Cover(uri: String?, size: Dp) = Cover(uri, Modifier.size(size))

@Composable
fun Cover(uri: String?, modifier: Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_note), null,
            Modifier.fillMaxSize(0.45f), tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AsyncImage(uri, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

fun formatTime(ms: Long): String {
    val seconds = ms / 1000
    val hours = seconds / 3600
    return if (hours > 0) "%d:%02d:%02d".format(hours, seconds / 60 % 60, seconds % 60)
    else "%d:%02d".format(seconds / 60, seconds % 60)
}
