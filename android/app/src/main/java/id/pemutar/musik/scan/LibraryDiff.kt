package id.pemutar.musik.scan

import id.pemutar.musik.data.TrackEntity

data class LibraryDiff(
    val added: List<ScannedFile>,
    /** Known tracks whose file changed, moved or came back. */
    val changed: List<Pair<TrackEntity, ScannedFile>>,
    val missing: List<TrackEntity>,
)

/**
 * Compares the database with what is on the phone. Tracks on a volume that is
 * not mounted, such as a removed SD card, are left alone.
 */
fun diffLibrary(
    known: List<TrackEntity>,
    found: List<ScannedFile>,
    mountedVolumes: Set<String>,
): LibraryDiff {
    val knownByLocation = known.associateBy { "${it.volume}|${it.relativePath}|${it.fileName}" }
    val foundLocations = found.mapTo(HashSet()) { it.location }

    val changed = mutableListOf<Pair<TrackEntity, ScannedFile>>()
    val unmatched = mutableListOf<ScannedFile>()
    for (file in found) {
        val track = knownByLocation[file.location]
        when {
            track == null -> unmatched += file
            track.isMissing ||
                track.mediaStoreId != file.mediaStoreId ||
                track.dateModified != file.dateModified ||
                track.sizeBytes != file.sizeBytes -> changed += track to file
        }
    }

    val gone = known.filter {
        "${it.volume}|${it.relativePath}|${it.fileName}" !in foundLocations &&
            (it.isMissing || it.volume in mountedVolumes)
    }

    // A moved or renamed file keeps its track only when the match is certain:
    // exactly one lost track and exactly one new file look alike.
    val goneByLooks = gone.groupBy { Triple(it.sizeBytes, it.durationMs, it.titleKey) }
    val newByLooks = unmatched.groupBy { Triple(it.sizeBytes, it.durationMs, nameKey(it.title)) }
    val movedIds = HashSet<Long>()
    val added = mutableListOf<ScannedFile>()
    for (file in unmatched) {
        val looks = Triple(file.sizeBytes, file.durationMs, nameKey(file.title))
        val track = goneByLooks[looks]?.singleOrNull()
        if (track != null && newByLooks.getValue(looks).size == 1) {
            movedIds += track.id
            changed += track to file
        } else {
            added += file
        }
    }
    return LibraryDiff(added, changed, gone.filter { !it.isMissing && it.id !in movedIds })
}
