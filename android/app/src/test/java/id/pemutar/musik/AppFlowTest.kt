package id.pemutar.musik

import android.Manifest
import android.app.Application
import android.content.ContentProvider
import android.content.ComponentName
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.MediaStore.Audio.Media
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.media3.session.MediaSessionService
import id.pemutar.musik.data.MusicDatabase
import id.pemutar.musik.player.PlaybackService
import id.pemutar.musik.scan.LibraryScanner
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileNotFoundException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Runs the real app against a pretend MediaStore that serves silent WAV files. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h760dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppFlowTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()

    private lateinit var service: ServiceController<PlaybackService>

    @After fun tearDown() { service.destroy() }

    @Before fun setUp() {
        FakeMedia.brokenId = null
        FakeMedia.rows = listOf(
            song(1, "pagi.mp3", "Pagi di Pelabuhan", "Contoh Satu"),
            song(2, "angin.mp3", "Angin Timur", "Contoh Dua"),
            song(3, "tanpa-tag.mp3", null, "<unknown>"),
        )
        Robolectric.buildContentProvider(FakeMedia::class.java)
            .create(ProviderInfo().apply { authority = MediaStore.AUTHORITY })
        // Robolectric does not start services by itself.
        service = Robolectric.buildService(PlaybackService::class.java).create()
        shadowOf(app).setComponentNameAndServiceForBindService(
            ComponentName(app, PlaybackService::class.java),
            service.get().onBind(Intent(MediaSessionService.SERVICE_INTERFACE)),
        )
        // Each test gets a fresh app, but the singleton lives as long as the JVM.
        MusicDatabase::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, null)
    }

    @Test fun `library follows the files`() = runBlocking {
        val db = MusicDatabase.get(app)
        val scanner = LibraryScanner(app, db) { setOf("external_primary") }
        scanner.scan()
        val first = db.catalogue().songs()
        assertEquals(listOf("Angin Timur", "Pagi di Pelabuhan", "tanpa-tag"), first.map { it.title })
        assertEquals(listOf("Contoh Dua", "Contoh Satu", null), first.map { it.artist })

        FakeMedia.rows = listOf(song(2, "angin.mp3", "Angin Barat", "Contoh Tiga", modified = 99))
        scanner.scan()
        val second = db.catalogue().songs().single()
        assertEquals("Angin Barat" to "Contoh Tiga", second.title to second.artist)
        assertEquals(first[0].id, second.id)
        assertEquals(3, db.catalogue().allTracks().size)
        db.close()
    }

    @Test fun `asks for access first`() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText(app.getString(R.string.setup_allow)).assertExists()
            shot("1-izin")
        }
    }

    @Test fun `shows an empty library`() {
        FakeMedia.rows = emptyList()
        grantAccess()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntilAtLeastOneExists(hasText(app.getString(R.string.empty_title)), 15_000)
        }
    }

    @Test fun `tapping a song queues the library and opens the player`() {
        grantAccess()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntilAtLeastOneExists(hasText("Pagi di Pelabuhan"), 15_000)
            compose.onNodeWithText("Pagi di Pelabuhan").performClick()
            // Second match is the mini player.
            compose.waitUntil(15_000) {
                compose.onAllNodes(hasText("Pagi di Pelabuhan")).fetchSemanticsNodes().size == 2
            }
            compose.waitUntilAtLeastOneExists(
                hasContentDescription(app.getString(R.string.pause)), 5_000,
            )
            shot("2-daftar")
            compose.onAllNodes(hasText("Pagi di Pelabuhan"))[1].performClick()
            compose.onNodeWithContentDescription(app.getString(R.string.close)).assertExists()
            shot("3-pemutar")
            compose.onNodeWithContentDescription(app.getString(R.string.next)).performClick()
            compose.waitUntilAtLeastOneExists(hasText("tanpa-tag"), 15_000)
        }
    }

    @Test fun `a broken file is skipped`() {
        FakeMedia.brokenId = "1"
        grantAccess()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntilAtLeastOneExists(hasText("Pagi di Pelabuhan"), 15_000)
            compose.onNodeWithText("Pagi di Pelabuhan").performClick()
            compose.waitUntil(15_000) {
                compose.onAllNodes(hasText("tanpa-tag")).fetchSemanticsNodes().size == 2
            }
        }
    }

    @Test fun `cannot send anything out`() {
        val asked = app.packageManager
            .getPackageInfo(app.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)
            .requestedPermissions!!.toList()
        assertTrue(Manifest.permission.READ_MEDIA_AUDIO in asked)
        assertTrue(Manifest.permission.INTERNET !in asked)
    }

    private fun grantAccess() = shadowOf(app).grantPermissions(Manifest.permission.READ_MEDIA_AUDIO)

    /** Saves a picture when SHOTS names a folder. */
    private fun shot(name: String) {
        val dir = System.getenv("SHOTS") ?: return
        File(dir, "$name.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun song(id: Long, file: String, title: String?, artist: String, modified: Long = 1) =
        mapOf<String, Any?>(
            Media._ID to id, Media.DISPLAY_NAME to file, Media.TITLE to title,
            Media.ARTIST to artist, Media.ALBUM to "Demo", Media.ALBUM_ID to 7L,
            Media.DURATION to 185_000L, Media.SIZE to 1_000L + id, Media.DATE_ADDED to 1L,
            Media.DATE_MODIFIED to modified, Media.VOLUME_NAME to "external_primary",
            Media.RELATIVE_PATH to "Music/",
        )

    class FakeMedia : ContentProvider() {
        override fun onCreate() = true

        override fun query(
            uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, sort: String?,
        ): Cursor = MatrixCursor(projection!!).apply {
            rows.forEach { row -> addRow(projection.map { row[it] }) }
        }

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            if (uri.lastPathSegment == brokenId) throw FileNotFoundException()
            return ParcelFileDescriptor.open(silence, ParcelFileDescriptor.MODE_READ_ONLY)
        }

        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
        override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<String>?) = 0

        companion object {
            var rows: List<Map<String, Any?>> = emptyList()
            var brokenId: String? = null

            /** 185 seconds, 8 kHz, 16-bit mono. */
            private val silence: File by lazy {
                val bytes = 185 * 8_000 * 2
                val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
                    .put("RIFF".toByteArray()).putInt(36 + bytes).put("WAVEfmt ".toByteArray())
                    .putInt(16).putShort(1).putShort(1).putInt(8_000).putInt(16_000)
                    .putShort(2).putShort(16).put("data".toByteArray()).putInt(bytes)
                File.createTempFile("silence", ".wav").apply {
                    deleteOnExit()
                    writeBytes(header.array() + ByteArray(bytes))
                }
            }
        }
    }
}
