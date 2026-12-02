package pe.sst.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF086C62), onPrimary = Color.White,
    primaryContainer = Color(0xFFD7F4EB), onPrimaryContainer = Color(0xFF063E38),
    secondary = Color(0xFF526662), secondaryContainer = Color(0xFFE7EEEB),
    tertiary = Color(0xFFAD4B1B), tertiaryContainer = Color(0xFFFFE3D4), onTertiaryContainer = Color(0xFF743010),
    background = Color(0xFFF5F7F6), onBackground = Color(0xFF172C28),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF172C28),
    surfaceVariant = Color(0xFFE9F0ED), onSurfaceVariant = Color(0xFF5C6C67),
    surfaceContainer = Color(0xFFEDF2EF), surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFE6EEEA),
    outline = Color(0xFF7C8D86), outlineVariant = Color(0xFFDCE5DF),
    error = Color(0xFFB3261E),
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF83D6C2), onPrimary = Color(0xFF00382F),
    primaryContainer = Color(0xFF125046), onPrimaryContainer = Color(0xFFC0F4E5),
    secondary = Color(0xFFB3CCC3), secondaryContainer = Color(0xFF30453D),
    tertiary = Color(0xFFFFB68E), tertiaryContainer = Color(0xFF62321B), onTertiaryContainer = Color(0xFFFFDCC8),
    background = Color(0xFF101C18), onBackground = Color(0xFFE1EBE5),
    surface = Color(0xFF15231E), onSurface = Color(0xFFE1EBE5),
    surfaceVariant = Color(0xFF2E4037), onSurfaceVariant = Color(0xFFB4C6BC),
    surfaceContainer = Color(0xFF1B2C24), surfaceContainerLow = Color(0xFF1A2922),
    surfaceContainerHighest = Color(0xFF2C3C33),
    outline = Color(0xFF8C9E93), outlineVariant = Color(0xFF384C40),
)
private val SstTypography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.8).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
)

@Composable
fun SstTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = SstTypography,
        shapes = Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(28.dp)),
        content = content,
    )
}
