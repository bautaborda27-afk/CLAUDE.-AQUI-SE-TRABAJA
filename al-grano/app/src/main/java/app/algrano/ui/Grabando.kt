package app.algrano.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.algrano.audio.EnCurso
import app.algrano.audio.GrabacionService
import app.algrano.ia.reloj
import kotlin.math.pow

private val Amarillo = Color(0xFFF6B800)
private val Tinta = Color(0xFF16281C)

/** Mientras graba, toda la pantalla es un grano: se ve de lejos que está andando. */
@Composable
fun PantallaGrabando(e: EnCurso?, onVolver: () -> Unit, onOrden: (String) -> Unit) {
    val vibrar = LocalHapticFeedback.current
    fun orden(a: String) { vibrar.performHapticFeedback(HapticFeedbackType.LongPress); onOrden(a) }
    val seg = ((e?.ms ?: 0) / 1000).toInt()

    Column(Modifier.fillMaxSize().background(Amarillo).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            BotonIcono(Iconos.Abajo, "Seguir grabando en segundo plano", tinta = Tinta, onClick = onVolver)
            Text(
                e?.modo?.nombre ?: "", Modifier.weight(1f).padding(end = 48.dp), style = Letra.fila, color = Tinta, textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.weight(.8f))
        Reloj(seg)
        Spacer(Modifier.height(34.dp))
        Flujo(e?.niveles.orEmpty(), e?.pausada == true)
        Spacer(Modifier.height(34.dp))
        val aviso = when {
            e == null -> "Abriendo el micrófono"
            e.sinSonido -> "No me llega sonido. Hay una llamada o el micrófono está bloqueado. Sigo apenas se libere."
            e.pausada -> "En pausa. No se está grabando nada."
            e.marcas > 0 -> if (e.marcas == 1) "1 momento marcado. Lo voy a tener en cuenta sí o sí." else "${e.marcas} momentos marcados. Los voy a tener en cuenta sí o sí."
            else -> "Ya podés apagar la pantalla o usar otra app. Sigo grabando."
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 36.dp).height(78.dp), contentAlignment = Alignment.TopCenter) {
            AnimatedContent(aviso, label = "aviso") { Text(it, Modifier.fillMaxWidth(), style = Letra.grande, color = Tinta, textAlign = TextAlign.Center) }
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 28.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Redondo(Iconos.Marca, "Marcar") { orden(GrabacionService.MARCAR) }
            Boton("Terminar", Modifier.width(158.dp), fondo = Tinta, tinta = Color(0xFFEEF2E3), activo = e != null, alto = 76) { orden(GrabacionService.TERMINAR) }
            val p = e?.pausada == true
            Redondo(if (p) Iconos.Seguir else Iconos.Pausa, if (p) "Seguir" else "Pausar") { orden(GrabacionService.PAUSAR) }
        }
    }
}

@Composable
private fun Redondo(i: ImageVector, t: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(64.dp).clip(CircleShape).border(2.dp, Tinta, CircleShape).tocable(t, onClick = onClick).semantics { contentDescription = t },
            contentAlignment = Alignment.Center,
        ) { Icon(i, null, Modifier.size(26.dp), tint = Tinta) }
        Text(t, Modifier.padding(top = 6.dp).clearAndSetSemantics { }, style = Letra.chica, color = Tinta)
    }
}

/** Cada dígito en su casillero, para que el reloj no baile. */
@Composable
private fun Reloj(seg: Int) {
    val t = reloj(seg)
    val tam = if (t.length > 5) 68 else 92
    val e = LocalDensity.current
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "Tiempo grabado $t" },
        horizontalArrangement = Arrangement.Center,
    ) {
        t.forEach { ch ->
            Text(
                "$ch", Modifier.width(with(e) { (tam * if (ch == ':') .3f else .58f).sp.toDp() }).clearAndSetSemantics { },
                style = Letra.marca.copy(fontSize = tam.sp, lineHeight = tam.sp), color = Tinta, textAlign = TextAlign.Center, softWrap = false,
            )
        }
    }
}

/** Los últimos segundos de sonido, como granos que van cayendo de derecha a izquierda. */
@Composable
private fun Flujo(niveles: List<Float>, pausada: Boolean) {
    Canvas(Modifier.fillMaxWidth().height(96.dp).clearAndSetSemantics { }) {
        val n = GrabacionService.BARRAS
        val paso = size.width / n
        for (i in 0 until n) {
            val v = niveles.getOrNull(niveles.size - n + i) ?: 0f
            val h = size.height * (.07f + .93f * v.pow(1.7f))
            grano(paso * (i + .5f), size.height / 2, paso * .74f, h, Tinta.copy(alpha = if (pausada) .35f else 1f))
        }
    }
}
