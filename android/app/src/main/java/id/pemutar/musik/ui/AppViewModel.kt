package id.pemutar.musik.ui

import android.app.Application
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.pemutar.musik.data.MusicDatabase
import id.pemutar.musik.data.SongRow
import id.pemutar.musik.scan.LibraryScanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ScanState { NOT_STARTED, SCANNING, DONE, FAILED }

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val db = MusicDatabase.get(app)
    private val scanner = LibraryScanner(app, db)

    val player = PlayerConnection(app)

    /** Null until the database has answered. */
    val songs: StateFlow<List<SongRow>?> = db.catalogue().observeSongs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _scanState = MutableStateFlow(ScanState.NOT_STARTED)
    val scanState: StateFlow<ScanState> = _scanState

    private var pendingScan: Job? = null
    private var watching = false
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        // Copying an album fires many changes; scan once they settle.
        override fun onChange(selfChange: Boolean) = scan(afterMs = 2_000)
    }

    /** Call once access to audio files has been granted. */
    fun onAccessGranted() {
        if (watching) return
        watching = true
        getApplication<Application>().contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, observer,
        )
        scan()
    }

    fun scan(afterMs: Long = 0) {
        pendingScan?.cancel()
        pendingScan = viewModelScope.launch {
            delay(afterMs)
            _scanState.value = ScanState.SCANNING
            _scanState.value = try {
                scanner.scan()
                ScanState.DONE
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AppViewModel", "Scan failed", e)
                ScanState.FAILED
            }
        }
    }

    override fun onCleared() {
        getApplication<Application>().contentResolver.unregisterContentObserver(observer)
        player.release()
    }
}
