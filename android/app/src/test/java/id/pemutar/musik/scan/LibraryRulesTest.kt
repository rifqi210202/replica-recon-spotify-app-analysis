package id.pemutar.musik.scan

import id.pemutar.musik.data.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryRulesTest {
    private fun file(
        name: String, path: String = "Music/", volume: String = "main", id: Long = 1,
        title: String? = "Song", album: String? = null, albumArtist: String? = null,
        artist: String? = null, track: Int? = null, disc: String? = null,
        size: Long = 100, modified: Long = 5,
    ) = ScannedFile(
        volume, path, name, id, title, artist, album, albumArtist, track, disc,
        null, null, 60_000, size, null, 1, modified, null,
    )

    private fun track(id: Long, f: ScannedFile, missing: Boolean = false) = TrackEntity(
        id = id, volume = f.volume, relativePath = f.relativePath, fileName = f.fileName,
        mediaStoreId = f.mediaStoreId, title = f.title, titleKey = nameKey(f.title), albumId = null,
        discNumber = 1, trackNumber = null, durationMs = f.durationMs, genre = null, year = null,
        mimeType = null, sizeBytes = f.sizeBytes, dateAdded = 1, dateModified = f.dateModified,
        isMissing = missing,
    )

    private val main = setOf("main")

    @Test fun `keys ignore accents, case and spaces`() {
        assertEquals("beyonce", nameKey("  BEYONCÉ "))
        assertEquals("a b", nameKey("A   b"))
        assertEquals("周杰倫", nameKey("周杰倫"))
    }

    @Test fun `messy tags fall back`() {
        assertEquals("01. Lagu", file("01. Lagu.mp3", title = " ").title)
        assertNull(file("a.mp3", artist = "<unknown>").artist)
    }

    @Test fun `disc and track numbers in both forms`() {
        file("a.mp3", track = 2005).let { assertEquals(2 to 5, it.discNumber to it.trackNumber) }
        file("a.mp3", track = 7, disc = "3/4").let { assertEquals(3 to 7, it.discNumber to it.trackNumber) }
        file("a.mp3", track = 0).let { assertEquals(1 to null, it.discNumber to it.trackNumber) }
    }

    @Test fun `same album name is split by artist or folder`() {
        val a = file("a", album = "Best Of", albumArtist = "X").albumKey
        assertEquals(a, file("b", album = "best of", albumArtist = "x", path = "Other/").albumKey)
        assertNotEquals(a, file("b", album = "Best Of", albumArtist = "Y").albumKey)
        assertNotEquals(
            file("a", album = "Best Of", path = "X/").albumKey,
            file("a", album = "Best Of", path = "Y/").albumKey,
        )
    }

    @Test fun `unchanged library produces no work`() {
        val f = file("a.mp3")
        assertEquals(LibraryDiff(emptyList(), emptyList(), emptyList()), diffLibrary(listOf(track(1, f)), listOf(f), main))
    }

    @Test fun `added, edited, deleted and returned files`() {
        val edited = file("edit.mp3")
        val deleted = file("gone.mp3", title = "Gone")
        val returned = file("back.mp3", title = "Back")
        val new = file("new.mp3", title = "New")
        val editedNow = edited.copy(dateModified = 9)
        val diff = diffLibrary(
            listOf(track(1, edited), track(2, deleted), track(3, returned, missing = true)),
            listOf(editedNow, returned, new), main,
        )
        assertEquals(listOf(new), diff.added)
        assertEquals(listOf(1L, 3L), diff.changed.map { it.first.id })
        assertEquals(listOf(2L), diff.missing.map { it.id })
    }

    @Test fun `moved file keeps its track`() {
        val old = file("a.mp3", path = "Download/")
        val diff = diffLibrary(listOf(track(1, old)), listOf(file("a.mp3", id = 8)), main)
        assertEquals(1L, diff.changed.single().first.id)
        assertTrue(diff.added.isEmpty() && diff.missing.isEmpty())
    }

    @Test fun `ambiguous move is not guessed`() {
        val a = file("a.mp3", path = "1/")
        val b = file("b.mp3", path = "2/")
        val moved = file("c.mp3", path = "3/")
        val diff = diffLibrary(listOf(track(1, a), track(2, b)), listOf(moved), main)
        assertEquals(listOf(moved), diff.added)
        assertEquals(listOf(1L, 2L), diff.missing.map { it.id })
    }

    @Test fun `removed sd card leaves its tracks alone`() {
        val card = file("a.mp3", volume = "sd")
        assertTrue(diffLibrary(listOf(track(1, card)), emptyList(), main).missing.isEmpty())
    }
}
