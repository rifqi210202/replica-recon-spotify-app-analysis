package id.pemutar.musik.player

import android.app.PendingIntent
import android.content.ContentUris
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import id.pemutar.musik.MainActivity
import id.pemutar.musik.R
import id.pemutar.musik.data.MusicDatabase
import id.pemutar.musik.data.SongRow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.guava.future

/** Owns the player. Screens and system controls reach it through the session. */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player.addListener(SkipBrokenFiles(player))
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider(this).apply { setSmallIcon(R.drawable.ic_note) },
        )
        session = MediaSession.Builder(this, player)
            .setCallback(Callback())
            .setSessionActivity(
                PendingIntent.getActivity(
                    this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        scope.cancel()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    /** Plays the whole library in list order, starting at one track. */
    private suspend fun playAll(startTrackId: Long): SessionResult {
        val songs = MusicDatabase.get(this).catalogue().songs()
        val start = songs.indexOfFirst { it.id == startTrackId }
        val player = session?.player
        if (start < 0 || player == null) return SessionResult(SessionError.ERROR_BAD_VALUE)
        player.setMediaItems(songs.map { it.toMediaItem() }, start, 0)
        player.prepare()
        player.play()
        return SessionResult(SessionResult.RESULT_SUCCESS)
    }

    private fun SongRow.toMediaItem() = MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(
            ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, mediaStoreId),
        )
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist ?: getString(R.string.unknown_artist))
                .setAlbumTitle(album)
                .setArtworkUri(coverUri?.let(Uri::parse))
                .build(),
        )
        .build()

    private inner class Callback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val result = MediaSession.ConnectionResult.AcceptedResultBuilder(session)
            // Other apps get the standard transport controls and nothing more.
            if (controller.packageName == packageName) {
                result.setAvailableSessionCommands(
                    MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                        .add(PLAY_ALL)
                        .build(),
                )
            }
            return result.build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> = when (customCommand.customAction) {
            PLAY_ALL.customAction -> scope.future { playAll(args.getLong(ARG_TRACK_ID)) }
            else -> Futures.immediateFuture(SessionResult(SessionError.ERROR_NOT_SUPPORTED))
        }
    }

    /** Moves on when a file is broken or deleted, but gives up if they all are. */
    private class SkipBrokenFiles(private val player: Player) : Player.Listener {
        private var failures = 0

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) failures = 0
        }

        override fun onPlayerError(error: PlaybackException) {
            if (++failures <= MAX_FAILURES && player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
                player.prepare()
            }
        }
    }

    companion object {
        const val ARG_TRACK_ID = "track_id"
        val PLAY_ALL = SessionCommand("id.pemutar.musik.PLAY_ALL", Bundle.EMPTY)
        private const val MAX_FAILURES = 10
    }
}
