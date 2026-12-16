package doug.financetracker.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val Menta = darkColorScheme(
    primary = Mint, onPrimary = Ink, primaryContainer = Color(0xFF234D40), onPrimaryContainer = Mint,
    secondary = Sky, onSecondary = Ink, secondaryContainer = Color(0xFF29483F), onSecondaryContainer = Mint,
    tertiary = Butter, onTertiary = Ink, tertiaryContainer = Color(0xFF50402B), onTertiaryContainer = Butter,
    background = Color(0xFF080909), surface = Color(0xFF080909),
    onBackground = Color.White, onSurface = Color(0xFFF7FAF9),
    surfaceContainerLowest = Color(0xFF0F1010), surfaceContainerLow = Color(0xFF202222),
    surfaceContainer = Color(0xFF1B1D1D), surfaceContainerHigh = Color(0xFF282B2B),
    surfaceContainerHighest = Color(0xFF222525), surfaceVariant = Color(0xFF262929),
    onSurfaceVariant = Color(0xFFB7BFBC), outline = Color(0xFF828D88),
    outlineVariant = Color(0xFF404844), error = Color(0xFFFFB2AB), surfaceTint = Mint
)

@Composable
fun FinanceTrackerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Menta, typography = Typography,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(10.dp), small = RoundedCornerShape(16.dp),
            medium = RoundedCornerShape(21.dp), large = RoundedCornerShape(25.dp),
            extraLarge = RoundedCornerShape(30.dp)
        ),
        content = content
    )
}
