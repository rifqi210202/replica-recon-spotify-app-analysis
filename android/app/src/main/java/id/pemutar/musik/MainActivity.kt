package id.pemutar.musik

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import id.pemutar.musik.ui.AppTheme
import id.pemutar.musik.ui.AppViewModel
import id.pemutar.musik.ui.LibraryScreen
import id.pemutar.musik.ui.SetupScreen

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()
    private var hasAccess by mutableStateOf(false)
    private var wasDenied by mutableStateOf(false)

    private val permission =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE

    private val askAccess =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            wasDenied = !granted
            checkAccess()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            AppTheme {
                if (hasAccess) {
                    LibraryScreen(viewModel)
                } else {
                    SetupScreen(
                        wasDenied = wasDenied,
                        onAllow = { askAccess.launch(permission) },
                        onOpenSettings = {
                            startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", packageName, null),
                                ),
                            )
                        },
                    )
                }
            }
        }
    }

    // Also covers coming back from the system settings.
    override fun onStart() {
        super.onStart()
        checkAccess()
    }

    private fun checkAccess() {
        hasAccess = ContextCompat.checkSelfPermission(this, permission) ==
            PackageManager.PERMISSION_GRANTED
        if (hasAccess) viewModel.onAccessGranted()
    }
}
