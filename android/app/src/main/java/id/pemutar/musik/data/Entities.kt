package id.pemutar.musik.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Mirrors replica/schema.sql, catalogue tables only. Times are UTC milliseconds.

@Entity(
    tableName = "artists",
    indices = [Index("name_key", unique = true), Index("followed_at")],
)
data class ArtistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo("name_key") val nameKey: String,
    @ColumnInfo("followed_at") val followedAt: Long? = null,
    @ColumnInfo("created_at") val createdAt: Long,
)

@Entity(
    tableName = "albums",
    indices = [Index("album_key", unique = true), Index("name"), Index("saved_at")],
)
data class AlbumEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo("album_key") val albumKey: String,
    @ColumnInfo("album_type", defaultValue = "album") val albumType: String = "album",
    @ColumnInfo("release_year") val releaseYear: Int?,
    @ColumnInfo("cover_uri") val coverUri: String?,
    @ColumnInfo("saved_at") val savedAt: Long? = null,
    @ColumnInfo("created_at") val createdAt: Long,
)

@Entity(
    tableName = "tracks",
    foreignKeys = [
        ForeignKey(AlbumEntity::class, ["id"], ["album_id"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [
        Index("volume", "relative_path", "file_name", unique = true),
        Index("volume", "media_store_id"),
        Index("album_id", "disc_number", "track_number"),
        Index("title_key"),
        Index("date_added"),
        Index("genre"),
    ],
)
data class TrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val volume: String,
    @ColumnInfo("relative_path") val relativePath: String,
    @ColumnInfo("file_name") val fileName: String,
    @ColumnInfo("media_store_id") val mediaStoreId: Long,
    val title: String,
    @ColumnInfo("title_key") val titleKey: String,
    @ColumnInfo("album_id") val albumId: Long?,
    @ColumnInfo("disc_number", defaultValue = "1") val discNumber: Int,
    @ColumnInfo("track_number") val trackNumber: Int?,
    @ColumnInfo("duration_ms") val durationMs: Long,
    val genre: String?,
    val year: Int?,
    @ColumnInfo("mime_type") val mimeType: String?,
    @ColumnInfo("size_bytes") val sizeBytes: Long,
    @ColumnInfo("gain_db") val gainDb: Double? = null,
    @ColumnInfo("date_added") val dateAdded: Long,
    @ColumnInfo("date_modified") val dateModified: Long,
    @ColumnInfo("is_missing", defaultValue = "0") val isMissing: Boolean = false,
)

@Entity(
    tableName = "track_artists",
    primaryKeys = ["track_id", "artist_id"],
    foreignKeys = [
        ForeignKey(TrackEntity::class, ["id"], ["track_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ArtistEntity::class, ["id"], ["artist_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("artist_id")],
)
data class TrackArtistEntity(
    @ColumnInfo("track_id") val trackId: Long,
    @ColumnInfo("artist_id") val artistId: Long,
    val position: Int,
)

@Entity(
    tableName = "album_artists",
    primaryKeys = ["album_id", "artist_id"],
    foreignKeys = [
        ForeignKey(AlbumEntity::class, ["id"], ["album_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ArtistEntity::class, ["id"], ["artist_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("artist_id")],
)
data class AlbumArtistEntity(
    @ColumnInfo("album_id") val albumId: Long,
    @ColumnInfo("artist_id") val artistId: Long,
    val position: Int,
)

/** One row of the songs list. [artist] is null when the file has no artist tag. */
data class SongRow(
    val id: Long,
    @ColumnInfo("media_store_id") val mediaStoreId: Long,
    val title: String,
    val artist: String?,
    val album: String?,
    @ColumnInfo("cover_uri") val coverUri: String?,
    @ColumnInfo("duration_ms") val durationMs: Long,
)
