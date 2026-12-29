package bi.apdy.backup.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** Tailwind colors used by the Vault web app, so both clients share one look. */
object Tw {
    val Indigo50 = Color(0xFFEEF2FF)
    val Indigo100 = Color(0xFFE0E7FF)
    val Indigo200 = Color(0xFFC7D2FE)
    val Indigo300 = Color(0xFFA5B4FC)
    val Indigo400 = Color(0xFF818CF8)
    val Indigo500 = Color(0xFF6366F1)
    val Indigo600 = Color(0xFF4F46E5)
    val Indigo700 = Color(0xFF4338CA)
    val Indigo950 = Color(0xFF1E1B4B)
    val Violet600 = Color(0xFF7C3AED)
    val Purple100 = Color(0xFFF3E8FF)
    val Purple500 = Color(0xFFA855F7)
    val Purple600 = Color(0xFF9333EA)
    val Purple800 = Color(0xFF6B21A8)
    val Blue300 = Color(0xFF93C5FD)
    val Blue500 = Color(0xFF3B82F6)
    val Blue600 = Color(0xFF2563EB)

    val Slate50 = Color(0xFFF8FAFC)
    val Slate100 = Color(0xFFF1F5F9)
    val Slate200 = Color(0xFFE2E8F0)
    val Slate300 = Color(0xFFCBD5E1)
    val Slate400 = Color(0xFF94A3B8)
    val Slate500 = Color(0xFF64748B)
    val Slate600 = Color(0xFF475569)
    val Slate700 = Color(0xFF334155)
    val Slate800 = Color(0xFF1E293B)
    val Slate900 = Color(0xFF0F172A)
    val Slate950 = Color(0xFF020617)
    val Gray900 = Color(0xFF111827)

    val Emerald300 = Color(0xFF6EE7B7)
    val Emerald400 = Color(0xFF34D399)
    val Emerald600 = Color(0xFF059669)
    val Emerald700 = Color(0xFF047857)
    val Green600 = Color(0xFF16A34A)
    val Yellow600 = Color(0xFFCA8A04)
    val Amber200 = Color(0xFFFDE68A)
    val Amber500 = Color(0xFFF59E0B)
    val Red50 = Color(0xFFFEF2F2)
    val Red300 = Color(0xFFFCA5A5)
    val Red500 = Color(0xFFEF4444)
    val Red600 = Color(0xFFDC2626)
    val Red700 = Color(0xFFB91C1C)
    val Rose500 = Color(0xFFF43F5E)
}

object VaultBrush {
    /** `from-blue-600 to-indigo-600`: primary buttons. */
    val PrimaryButton = Brush.horizontalGradient(listOf(Tw.Blue600, Tw.Indigo600))
    /** `from-blue-500 to-purple-500`: logo tiles and progress bars. */
    val Logo = Brush.linearGradient(listOf(Tw.Blue500, Tw.Purple500))
    /** `from-indigo-500 to-purple-500`: navbar logo. */
    val NavLogo = Brush.linearGradient(listOf(Tw.Indigo500, Tw.Purple500))
    /** `from-indigo-500 to-violet-600`: user avatars. */
    val Avatar = Brush.linearGradient(listOf(Tw.Indigo500, Tw.Violet600))
    /** Login hero panel. */
    val Hero = Brush.linearGradient(listOf(Tw.Indigo600, Tw.Indigo700, Tw.Purple800))
    /** Header of the dark security pages. */
    val DarkHeader = Brush.linearGradient(listOf(Tw.Indigo950, Tw.Slate900, Tw.Slate900))
}

/**
 * Colors of the "light" pages (dashboard, add account, admin), which follow the system theme
 * like the web app's `dark:` variants.
 */
@Immutable
data class PageColors(
    val isDark: Boolean,
    val background: Brush,
    val headerBackground: Brush,
    val headerBorder: Color,
    val card: Color,
    val cardBorder: Color,
    val cardMuted: Color,
    val field: Color,
    val fieldBorder: Color,
    val text: Color,
    val textMuted: Color,
    val textSubtle: Color,
    val accent: Color,
    val divider: Color,
    val navBar: Color
)

private val LightPage = PageColors(
    isDark = false,
    background = Brush.linearGradient(listOf(Tw.Slate50, Color.White, Tw.Indigo50.copy(alpha = 0.6f))),
    headerBackground = Brush.linearGradient(listOf(Color.White, Color.White, Tw.Indigo50)),
    headerBorder = Tw.Indigo100,
    card = Color.White,
    cardBorder = Tw.Slate200,
    cardMuted = Tw.Slate100,
    field = Color.White,
    fieldBorder = Tw.Slate300,
    text = Tw.Slate900,
    textMuted = Tw.Slate600,
    textSubtle = Tw.Slate500,
    accent = Tw.Indigo600,
    divider = Tw.Slate100,
    navBar = Color.White
)

private val DarkPage = PageColors(
    isDark = true,
    background = Brush.linearGradient(listOf(Tw.Slate950, Tw.Slate950, Tw.Indigo950.copy(alpha = 0.3f))),
    headerBackground = Brush.linearGradient(listOf(Tw.Slate900, Tw.Slate900, Tw.Indigo950.copy(alpha = 0.4f))),
    headerBorder = Tw.Slate800,
    card = Tw.Slate900,
    cardBorder = Tw.Slate800,
    cardMuted = Tw.Slate800,
    field = Tw.Slate800.copy(alpha = 0.5f),
    fieldBorder = Tw.Slate700,
    text = Color.White,
    textMuted = Tw.Slate400,
    textSubtle = Tw.Slate400,
    accent = Tw.Indigo300,
    divider = Tw.Slate800,
    navBar = Tw.Gray900
)

val LocalPageColors = staticCompositionLocalOf { LightPage }

@Composable
fun VaultTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val scheme = if (dark) {
        darkColorScheme(
            primary = Tw.Indigo500,
            onPrimary = Color.White,
            secondary = Tw.Purple500,
            background = Tw.Slate950,
            surface = Tw.Slate900,
            onSurface = Color.White,
            error = Tw.Red500
        )
    } else {
        lightColorScheme(
            primary = Tw.Indigo600,
            onPrimary = Color.White,
            secondary = Tw.Purple600,
            background = Tw.Slate50,
            surface = Color.White,
            onSurface = Tw.Slate900,
            error = Tw.Red600
        )
    }
    // Respect the system font size, but cap very large settings so headers and buttons keep their layout.
    val density = LocalDensity.current
    val cappedDensity = Density(density.density, fontScale = density.fontScale.coerceAtMost(1.15f))
    CompositionLocalProvider(
        LocalPageColors provides if (dark) DarkPage else LightPage,
        LocalDensity provides cappedDensity
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
