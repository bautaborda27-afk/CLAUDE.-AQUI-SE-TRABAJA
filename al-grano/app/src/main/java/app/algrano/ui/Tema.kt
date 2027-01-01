package app.algrano.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.algrano.R

/** Colores de una planta de maíz: chala de fondo, hoja para el texto, grano para lo que importa. */
@Immutable
class Paleta(
    val oscuro: Boolean,
    val fondo: Color,
    val papel: Color,
    val tinta: Color,
    val suave: Color,
    val raya: Color,
    val grano: Color,
    val sobreGrano: Color,
    /** El grano como texto o trazo fino sobre el fondo, donde el amarillo puro no se lee. */
    val tostado: Color,
    val paja: Color,
    val colorado: Color,
    val campo: Color,
    val sobreCampo: Color,
)

private val Dia = Paleta(
    oscuro = false,
    fondo = Color(0xFFEEF2E3), papel = Color(0xFFFAFCF4), tinta = Color(0xFF16281C), suave = Color(0xFF55644F),
    raya = Color(0xFFD5DCC4), grano = Color(0xFFF6B800), sobreGrano = Color(0xFF16281C), tostado = Color(0xFF8A5A00),
    paja = Color(0xFFB4BD9F), colorado = Color(0xFFA8321F), campo = Color(0xFF16281C), sobreCampo = Color(0xFFEEF2E3),
)
private val Noche = Paleta(
    oscuro = true,
    fondo = Color(0xFF0F1A12), papel = Color(0xFF1A281D), tinta = Color(0xFFEDF2DF), suave = Color(0xFFA3B199),
    raya = Color(0xFF2B3B2D), grano = Color(0xFFFFC933), sobreGrano = Color(0xFF16281C), tostado = Color(0xFFFFC933),
    paja = Color(0xFF56664F), colorado = Color(0xFFFF8E75), campo = Color(0xFF1F3024), sobreCampo = Color(0xFFEDF2DF),
)

val Sansita = FontFamily(
    Font(R.font.sansita_700, FontWeight.Bold),
    Font(R.font.sansita_800, FontWeight.ExtraBold),
)
val Asap = FontFamily(
    Font(R.font.asap_400, FontWeight.Normal),
    Font(R.font.asap_500, FontWeight.Medium),
    Font(R.font.asap_600, FontWeight.SemiBold),
    Font(R.font.asap_700, FontWeight.Bold),
)

private val LocalPaleta = staticCompositionLocalOf { Dia }
val c: Paleta @Composable get() = LocalPaleta.current

object Letra {
    val marca = TextStyle(fontFamily = Sansita, fontWeight = FontWeight.ExtraBold, fontSize = 36.sp, lineHeight = 40.sp)
    val titulo = TextStyle(fontFamily = Sansita, fontWeight = FontWeight.Bold, fontSize = 29.sp, lineHeight = 33.sp)
    val seccion = TextStyle(fontFamily = Sansita, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 26.sp)
    val fila = TextStyle(fontFamily = Asap, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 23.sp)
    val grande = TextStyle(fontFamily = Asap, fontSize = 18.sp, lineHeight = 27.sp)
    val texto = TextStyle(fontFamily = Asap, fontSize = 16.sp, lineHeight = 23.sp)
    val firme = TextStyle(fontFamily = Asap, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp)
    val chica = TextStyle(fontFamily = Asap, fontSize = 14.sp, lineHeight = 19.sp)
}

@Composable
fun Tema(oscuro: Boolean = isSystemInDarkTheme(), contenido: @Composable () -> Unit) {
    val p = if (oscuro) Noche else Dia
    val base = if (oscuro) darkColorScheme() else lightColorScheme()
    val colores = base.copy(
        primary = p.grano, onPrimary = p.sobreGrano, primaryContainer = p.grano, onPrimaryContainer = p.sobreGrano,
        secondary = p.tinta, onSecondary = p.fondo, background = p.fondo, onBackground = p.tinta,
        surface = p.papel, onSurface = p.tinta, surfaceVariant = p.raya, onSurfaceVariant = p.suave,
        surfaceContainer = p.papel, surfaceContainerLow = p.papel, surfaceContainerHigh = p.papel, surfaceContainerHighest = p.papel,
        outline = p.paja, outlineVariant = p.raya, error = p.colorado, surfaceTint = Color.Transparent,
    )
    val t = Typography()
    val tipos = Typography(
        bodyLarge = Letra.texto, bodyMedium = Letra.texto, bodySmall = Letra.chica,
        labelLarge = Letra.firme, labelMedium = Letra.chica, labelSmall = Letra.chica,
        titleLarge = Letra.seccion, titleMedium = Letra.fila, titleSmall = Letra.firme,
        headlineSmall = Letra.seccion, headlineMedium = Letra.titulo, headlineLarge = Letra.titulo,
        displayLarge = t.displayLarge,
    )
    CompositionLocalProvider(LocalPaleta provides p) {
        MaterialTheme(colorScheme = colores, typography = tipos, content = contenido)
    }
}
