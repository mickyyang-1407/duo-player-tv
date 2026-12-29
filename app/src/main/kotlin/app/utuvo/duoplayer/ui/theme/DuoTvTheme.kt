package app.utuvo.duoplayer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object DuoColors {
    val Canvas = Color(0xFF050B1A)
    val CanvasDeep = Color(0xFF020714)
    val Surface = Color(0xFF0C1730)
    val SurfaceCard = Color(0xFF132240)
    val SurfaceFocused = Color(0xFF1A315E)
    val RailBg = Color(0xFF071024)
    val Accent = Color(0xFF2563EB)
    val AccentBright = Color(0xFF3B82F6)
    val FocusRing = Color(0xFF60A5FA)
    val FocusGlow = Color(0xFF93C5FD)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
    val BorderSubtle = Color(0xFF1E3A6E)
    val Success = Color(0xFF34D399)
    val Danger = Color(0xFFF87171)
    val Warning = Color(0xFFFBBF24)
}

private val DuoColorScheme = darkColorScheme(
    primary = DuoColors.Accent,
    onPrimary = DuoColors.TextPrimary,
    secondary = DuoColors.FocusRing,
    onSecondary = DuoColors.CanvasDeep,
    background = DuoColors.Canvas,
    onBackground = DuoColors.TextPrimary,
    surface = DuoColors.Surface,
    onSurface = DuoColors.TextPrimary,
    surfaceVariant = DuoColors.SurfaceCard,
    onSurfaceVariant = DuoColors.TextSecondary,
    error = DuoColors.Danger,
)

@Composable
fun DuoTvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DuoColorScheme,
        content = content,
    )
}
