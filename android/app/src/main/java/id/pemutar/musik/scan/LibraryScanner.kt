package id.pemutar.musik.scan

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.room.withTransaction
import id.pemutar.musik.data.AlbumArtistEntity
import id.pemutar.musik.data.AlbumEntity
import id.pemutar.musik.data.ArtistEntity
import id.pemutar.musik.data.MusicDatabase
import id.pemutar.musik.data.TrackArtistEntity
import id.pemutar.musik.data.TrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

/** Copies Android's list of music files into our database. */
class LibraryScanner(
    private val context: Context,
    private val db: MusicDatabase,
    private val mountedVolumes: () -> Set<String> = { externalVolumes(context) },
) {
    private val dao = db.catalogue()

    suspend fun scan() = db.scanLock.withLock {
        withContext(Dispatchers.IO) {
            val volumes = mountedVolumes()
            val found = readMediaStore()
            db.withTransaction { apply(diffLibrary(dao.allTracks(), found, volumes)) }
        }
    }

    private suspend fun apply(diff: LibraryDiff) {
        val now = System.currentTimeMillis()
        val artists = dao.allArtists().associateTo(HashMap()) { it.nameKey to it.id }
        val albums = dao.allAlbums().associateByTo(HashMap()) { it.albumKey }

        suspend fun artistId(name: String): Long {
            val key = nameKey(name)
            return artists[key]
                ?: dao.insertArtist(ArtistEntity(name = name, nameKey = key, createdAt = now))
                    .also { artists[key] = it }
        }

        suspend fun albumId(file: ScannedFile): Long? {
            val key = file.albumKey ?: return null
            val known = albums[key]
            val album = when {
                known == null -> {
                    val new = AlbumEntity(
                        name = file.album!!, albumKey = key, releaseYear = file.year,
                        coverUri = file.coverUri, createdAt = now,
                    )
                    new.copy(id = dao.insertAlbum(new))
                }
                known.coverUri != file.coverUri ->
                    known.copy(coverUri = file.coverUri).also { dao.updateAlbum(it) }
                else -> known
            }
            albums[key] = album
            file.albumArtist?.let {
                dao.insertAlbumArtist(AlbumArtistEntity(album.id, artistId(it), 0))
            }
            return album.id
        }

        suspend fun linkArtist(trackId: Long, file: ScannedFile) {
            file.artist?.let { dao.insertTrackArtist(TrackArtistEntity(trackId, artistId(it), 0)) }
        }

        // Before anything new is inserted, so a freed location cannot collide.
        diff.missing.forEach { dao.markMissing(it.id) }
        for ((track, file) in diff.changed) {
            dao.updateTrack(
                file.toEntity(albumId(file))
                    .copy(id = track.id, dateAdded = track.dateAdded, gainDb = track.gainDb),
            )
            dao.clearTrackArtists(track.id)
            linkArtist(track.id, file)
        }
        for (file in diff.added) {
            linkArtist(dao.insertTrack(file.toEntity(albumId(file))), file)
        }
    }

    private fun ScannedFile.toEntity(albumId: Long?) = TrackEntity(
        volume = volume,
        relativePath = relativePath,
        fileName = fileName,
        mediaStoreId = mediaStoreId,
        title = title,
        titleKey = nameKey(title),
        albumId = albumId,
        discNumber = discNumber,
        trackNumber = trackNumber,
        durationMs = durationMs,
        genre = genre,
        year = year,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
        dateAdded = dateAdded,
        dateModified = dateModified,
    )

    private fun readMediaStore(): List<ScannedFile> {
        val columns = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.YEAR)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DATE_MODIFIED)
            if (Build.VERSION.SDK_INT >= 29) {
                add(MediaStore.Audio.Media.VOLUME_NAME)
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION") add(MediaStore.Audio.Media.DATA)
            }
            if (Build.VERSION.SDK_INT >= 30) {
                add(MediaStore.Audio.Media.ALBUM_ARTIST)
                add(MediaStore.Audio.Media.DISC_NUMBER)
                add(MediaStore.Audio.Media.GENRE)
            }
        }
        val cursor = context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            columns.toTypedArray(),
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 0",
            null,
            null,
        // An empty answer means no music; no answer must not mark everything missing.
        ) ?: throw IOException("MediaStore did not answer")
        return cursor.use { c -> buildList { while (c.moveToNext()) add(c.readFile()) } }
    }

    private fun Cursor.readFile(): ScannedFile {
        val oldPath = @Suppress("DEPRECATION") text(MediaStore.Audio.Media.DATA)
        val fileName = text(MediaStore.Audio.Media.DISPLAY_NAME)
            ?: oldPath?.substringAfterLast('/')
            ?: number(MediaStore.Audio.Media._ID).toString()
        return ScannedFile(
            volume = text(MediaStore.MediaColumns.VOLUME_NAME) ?: OLD_VOLUME,
            relativePath = text(MediaStore.MediaColumns.RELATIVE_PATH) ?: oldPath?.let(::folderOf) ?: "",
            fileName = fileName,
            mediaStoreId = number(MediaStore.Audio.Media._ID)!!,
            rawTitle = text(MediaStore.Audio.Media.TITLE),
            rawArtist = text(MediaStore.Audio.Media.ARTIST),
            rawAlbum = text(MediaStore.Audio.Media.ALBUM),
            rawAlbumArtist = text(MediaStore.MediaColumns.ALBUM_ARTIST),
            rawTrack = number(MediaStore.Audio.Media.TRACK)?.toInt(),
            rawDisc = text(MediaStore.MediaColumns.DISC_NUMBER),
            genre = text(MediaStore.MediaColumns.GENRE),
            year = number(MediaStore.Audio.Media.YEAR)?.toInt()?.takeIf { it > 0 },
            durationMs = number(MediaStore.Audio.Media.DURATION) ?: 0,
            sizeBytes = number(MediaStore.Audio.Media.SIZE) ?: 0,
            mimeType = text(MediaStore.Audio.Media.MIME_TYPE),
            dateAdded = (number(MediaStore.Audio.Media.DATE_ADDED) ?: 0) * 1000,
            dateModified = (number(MediaStore.Audio.Media.DATE_MODIFIED) ?: 0) * 1000,
            coverUri = number(MediaStore.Audio.Media.ALBUM_ID)
                ?.let { ContentUris.withAppendedId(ALBUM_ART, it).toString() },
        )
    }

    private fun folderOf(path: String): String {
        @Suppress("DEPRECATION")
        val root = Environment.getExternalStorageDirectory().path + "/"
        return path.removePrefix(root).substringBeforeLast('/', "") + "/"
    }

    private fun Cursor.text(column: String): String? =
        getColumnIndex(column).takeIf { it >= 0 }?.let(::getString)

    private fun Cursor.number(column: String): Long? =
        getColumnIndex(column).takeIf { it >= 0 && !isNull(it) }?.let(::getLong)

    private companion object {
        const val OLD_VOLUME = "external"
        val ALBUM_ART: Uri = Uri.parse("content://media/external/audio/albumart")

        fun externalVolumes(context: Context): Set<String> =
            if (Build.VERSION.SDK_INT >= 29) MediaStore.getExternalVolumeNames(context)
            else setOf(OLD_VOLUME)
    }
}
