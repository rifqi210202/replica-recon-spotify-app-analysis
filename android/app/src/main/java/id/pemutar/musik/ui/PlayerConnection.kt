package id.pemutar.musik.ui

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import id.pemutar.musik.player.PlaybackService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class NowPlaying(
    val trackId: Long,
    val title: String,
    val artist: String,
    val coverUri: String?,
    val durationMs: Long,
    val isPlaying: Boolean,
    val hasNext: Boolean,
)

/** The screens' remote control for [PlaybackService]. Use on the main thread. */
class PlayerConnection(context: Context) {
    private val _nowPlaying = MutableStateFlow<NowPlaying?>(null)
    val nowPlaying: StateFlow<NowPlaying?> = _nowPlaying

    private var controller: MediaController? = null
    private var pendingTrackId: Long? = null
    private val future = MediaController.Builder(
        context, SessionToken(context, ComponentName(context, PlaybackService::class.java)),
    ).buildAsync()

    init {
        future.addListener({
            // Fails only if the service cannot start; the list stays usable.
            val connected = runCatching { future.get() }.getOrNull() ?: return@addListener
            controller = connected
            connected.addListener(object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) = publish(player)
            })
            publish(connected)
            pendingTrackId?.let(::playFrom)
        }, ContextCompat.getMainExecutor(context))
    }

    val positionMs: Long get() = controller?.currentPosition ?: 0

    fun playFrom(trackId: Long) {
        val player = controller
        if (player == null) {
            pendingTrackId = trackId
            return
        }
        pendingTrackId = null
        player.sendCustomCommand(
            PlaybackService.PLAY_ALL,
            Bundle().apply { putLong(PlaybackService.ARG_TRACK_ID, trackId) },
        )
    }

    fun playPause() {
        val player = controller ?: return
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition()
            player.play()
        }
    }

    fun next() { controller?.seekToNext() }

    fun previous() { controller?.seekToPrevious() }

    fun seekTo(positionMs: Long) { controller?.seekTo(positionMs) }

    fun release() = MediaController.releaseFuture(future)

    private fun publish(player: Player) {
        val item: MediaItem? = player.currentMediaItem
        _nowPlaying.value = item?.let {
            NowPlaying(
                trackId = it.mediaId.toLongOrNull() ?: 0,
                title = it.mediaMetadata.title?.toString().orEmpty(),
                artist = it.mediaMetadata.artist?.toString().orEmpty(),
                coverUri = it.mediaMetadata.artworkUri?.toString(),
                durationMs = player.duration.takeIf { d -> d != C.TIME_UNSET } ?: 0,
                isPlaying = player.isPlaying,
                hasNext = player.hasNextMediaItem(),
            )
        }
    }
}
