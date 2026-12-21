package de.marceldiy.meditagebuch.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import de.marceldiy.meditagebuch.R

/** Farb-Tokens aus dem Gestaltungsentwurf. */
object Farben {
    val bg = Color(0xFF0F1419)
    val surface = Color(0xFF171D23)
    val surface2 = Color(0xFF1F262E)
    val surface3 = Color(0xFF29313A)
    val outline = Color(0xFF45505C)
    val text = Color(0xFFECEFF3)
    val muted = Color(0xFFB3BDC8)
    val primary = Color(0xFF8FCBFF)
    val onPrimary = Color(0xFF00294A)
    val primaryCont = Color(0xFF1C3A55)
    val onPrimaryCont = Color(0xFFD6EAFF)
    val fresh = Color(0xFFFF94A2)
    val rest = Color(0xFFE8C57E)
    val ok = Color(0xFF72DDB8)
    val body = Color(0xFF2B343F)
    val bodyLine = Color(0xFF404C59)
    val heldOben = Color(0xFF1B2D3E)
    val kachelText = Color(0xFF10151A)
    val ausLinie = Color(0xFF6B7684)
}

/** DM Mono (OFL, gebündelt) für Zahlen/Uhrzeiten; Fließtext in der Systemschrift (Manrope nicht verfügbar). */
val Mono = FontFamily(Font(R.font.dm_mono_regular, FontWeight.Normal), Font(R.font.dm_mono_medium, FontWeight.Medium))

private val schema = darkColorScheme(
    primary = Farben.primary,
    onPrimary = Farben.onPrimary,
    primaryContainer = Farben.primaryCont,
    onPrimaryContainer = Farben.onPrimaryCont,
    secondaryContainer = Farben.primaryCont,
    onSecondaryContainer = Farben.onPrimaryCont,
    background = Farben.bg,
    onBackground = Farben.text,
    surface = Farben.bg,
    onSurface = Farben.text,
    surfaceVariant = Farben.surface2,
    onSurfaceVariant = Farben.muted,
    surfaceContainerLowest = Farben.bg,
    surfaceContainerLow = Farben.surface,
    surfaceContainer = Farben.surface,
    surfaceContainerHigh = Farben.surface2,
    surfaceContainerHighest = Farben.surface3,
    outline = Farben.outline,
    outlineVariant = Farben.surface3,
    inverseSurface = Color(0xFFE4E8EE),
    inverseOnSurface = Color(0xFF161B21),
    inversePrimary = Color(0xFF00497F),
    error = Farben.fresh,
)

@Composable
fun MediTheme(inhalt: @Composable () -> Unit) {
    val t = Typography()
    MaterialTheme(
        colorScheme = schema,
        typography = t.copy(
            headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
            titleLarge = t.titleLarge.copy(fontWeight = FontWeight.Bold),
        ),
        content = inhalt,
    )
}

val MonoStil = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium)
