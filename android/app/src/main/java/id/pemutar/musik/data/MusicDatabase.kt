package id.pemutar.musik.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex

private const val SONGS = """
    SELECT t.id, t.media_store_id, t.title, t.duration_ms, al.name AS album, al.cover_uri,
        (SELECT ar.name FROM track_artists ta JOIN artists ar ON ar.id = ta.artist_id
         WHERE ta.track_id = t.id ORDER BY ta.position LIMIT 1) AS artist
    FROM tracks t LEFT JOIN albums al ON al.id = t.album_id
    WHERE t.is_missing = 0
    ORDER BY t.title_key, t.id
"""

@Dao
interface CatalogueDao {
    @Query(SONGS)
    fun observeSongs(): Flow<List<SongRow>>

    @Query(SONGS)
    suspend fun songs(): List<SongRow>

    @Query("SELECT * FROM tracks")
    suspend fun allTracks(): List<TrackEntity>

    @Query("SELECT * FROM artists")
    suspend fun allArtists(): List<ArtistEntity>

    @Query("SELECT * FROM albums")
    suspend fun allAlbums(): List<AlbumEntity>

    @Insert
    suspend fun insertTrack(track: TrackEntity): Long

    @Update
    suspend fun updateTrack(track: TrackEntity)

    @Query("UPDATE tracks SET is_missing = 1 WHERE id = :id")
    suspend fun markMissing(id: Long)

    @Insert
    suspend fun insertArtist(artist: ArtistEntity): Long

    @Insert
    suspend fun insertAlbum(album: AlbumEntity): Long

    @Update
    suspend fun updateAlbum(album: AlbumEntity)

    @Query("DELETE FROM track_artists WHERE track_id = :trackId")
    suspend fun clearTrackArtists(trackId: Long)

    @Insert
    suspend fun insertTrackArtist(link: TrackArtistEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlbumArtist(link: AlbumArtistEntity)
}

@Database(
    entities = [
        ArtistEntity::class,
        AlbumEntity::class,
        TrackEntity::class,
        TrackArtistEntity::class,
        AlbumArtistEntity::class,
    ],
    version = 1,
)
abstract class MusicDatabase : RoomDatabase() {
    abstract fun catalogue(): CatalogueDao

    /** Held while a scan reads the files and writes the result. */
    val scanLock = Mutex()

    companion object {
        @Volatile private var instance: MusicDatabase? = null

        fun get(context: Context): MusicDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, MusicDatabase::class.java, "music.db",
            ).build().also { instance = it }
        }
    }
}
