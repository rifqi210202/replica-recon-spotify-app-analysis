package id.pemutar.musik.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Placeholder colours until /replica-design sets the real tokens.
private val Colors = darkColorScheme(
    primary = Color(0xFFF2B25C),
    onPrimary = Color(0xFF2B1A00),
    background = Color(0xFF14121A),
    onBackground = Color(0xFFEDE9F2),
    surface = Color(0xFF14121A),
    onSurface = Color(0xFFEDE9F2),
    onSurfaceVariant = Color(0xFFB5AEC2),
    surfaceContainerHigh = Color(0xFF2A2633),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = Colors, content = content)
