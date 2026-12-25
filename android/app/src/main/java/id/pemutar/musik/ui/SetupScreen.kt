package id.pemutar.musik.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.pemutar.musik.R

/** S01: asks for access to the music files. */
@Composable
fun SetupScreen(wasDenied: Boolean, onAllow: () -> Unit, onOpenSettings: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Message(
            title = stringResource(R.string.setup_title),
            body = stringResource(if (wasDenied) R.string.denied_body else R.string.setup_body),
        ) {
            Button(onAllow) { Text(stringResource(R.string.setup_allow)) }
            // Android stops showing the prompt after two refusals.
            if (wasDenied) {
                TextButton(onOpenSettings) { Text(stringResource(R.string.open_settings)) }
            }
        }
    }
}

/** A centred full-screen message, used for setup and empty states. */
@Composable
fun Message(
    title: String,
    body: String? = null,
    busy: Boolean = false,
    actions: @Composable () -> Unit = {},
) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (busy) {
            CircularProgressIndicator()
        } else {
            Icon(
                painterResource(R.drawable.ic_note), null,
                Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary,
            )
        }
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        if (body != null) {
            Text(
                body, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
            )
        }
        actions()
    }
}
