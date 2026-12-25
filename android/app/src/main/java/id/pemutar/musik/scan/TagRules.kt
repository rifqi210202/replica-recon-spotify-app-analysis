package id.pemutar.musik.scan

import java.text.Normalizer
import java.util.Locale

/** A music file as Android reports it, with its raw and possibly messy tags. */
data class ScannedFile(
    val volume: String,
    val relativePath: String,
    val fileName: String,
    val mediaStoreId: Long,
    val rawTitle: String?,
    val rawArtist: String?,
    val rawAlbum: String?,
    val rawAlbumArtist: String?,
    val rawTrack: Int?,
    val rawDisc: String?,
    val genre: String?,
    val year: Int?,
    val durationMs: Long,
    val sizeBytes: Long,
    val mimeType: String?,
    val dateAdded: Long,
    val dateModified: Long,
    val coverUri: String?,
) {
    val location: String get() = "$volume|$relativePath|$fileName"
    val title: String get() = clean(rawTitle) ?: fileName.substringBeforeLast('.')
    val artist: String? get() = clean(rawArtist)
    val album: String? get() = clean(rawAlbum)
    val albumArtist: String? get() = clean(rawAlbumArtist)

    /** Android may pack the disc into the track number: 2005 is disc 2, track 5. */
    val trackNumber: Int? get() = rawTrack?.rem(1000)?.takeIf { it > 0 }
    val discNumber: Int
        get() = rawDisc?.substringBefore('/')?.trim()?.toIntOrNull()?.takeIf { it > 0 }
            ?: rawTrack?.div(1000)?.takeIf { it > 0 }
            ?: 1

    /** Without an album artist, the folder keeps two "Greatest Hits" apart. */
    val albumKey: String?
        get() = album?.let {
            val owner = albumArtist?.let { a -> "a:" + nameKey(a) } ?: "f:$volume/$relativePath"
            nameKey(it) + "|" + owner
        }
}

private fun clean(raw: String?): String? =
    raw?.trim()?.takeIf { it.isNotEmpty() && it != "<unknown>" }

private val ACCENTS = Regex("\\p{Mn}+")
private val SPACES = Regex("\\s+")

/** Same key for "Beyoncé", " beyonce " and "BEYONCE". */
fun nameKey(name: String): String =
    Normalizer.normalize(name, Normalizer.Form.NFD)
        .replace(ACCENTS, "")
        .lowercase(Locale.ROOT)
        .replace(SPACES, " ")
        .trim()
