package app.algrano.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.algrano.datos.Grano
import app.algrano.datos.Tramo
import kotlin.math.pow

/** Todo lo que se toca cede un poco, para que se sienta que respondió. */
@Composable
fun Modifier.tocable(
    etiqueta: String? = null, rol: Role = Role.Button, activo: Boolean = true, onLargo: (() -> Unit)? = null, onClick: () -> Unit,
): Modifier {
    val i = remember { MutableInteractionSource() }
    val apretado by i.collectIsPressedAsState()
    val e by animateFloatAsState(if (apretado) 0.97f else 1f, spring(dampingRatio = 0.7f, stiffness = 900f), label = "toque")
    val base = this.graphicsLayer { scaleX = e; scaleY = e }
    return if (onLargo == null) base.clickable(i, ripple(), activo, etiqueta, rol, onClick = onClick)
    else base.combinedClickable(i, ripple(), activo, etiqueta, rol, onLongClick = onLargo, onClick = onClick)
}

@Composable
fun Boton(
    texto: String, modifier: Modifier = Modifier, icono: ImageVector? = null,
    fondo: Color = c.grano, tinta: Color = c.sobreGrano, activo: Boolean = true, alto: Int = 56, onClick: () -> Unit,
) {
    Row(
        modifier.clip(RoundedCornerShape(50)).background(if (activo) fondo else c.raya)
            .tocable(activo = activo, onClick = onClick).defaultMinSize(minHeight = alto.dp).padding(horizontal = 22.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        val col = if (activo) tinta else c.suave
        if (icono != null) { Icon(icono, null, Modifier.padding(end = 10.dp).size(22.dp), tint = col) }
        Text(texto, style = if (alto >= 56) Letra.fila else Letra.firme, color = col)
    }
}

@Composable
fun BotonIcono(icono: ImageVector, etiqueta: String, modifier: Modifier = Modifier, tinta: Color = c.tinta, onClick: () -> Unit) {
    Box(
        modifier.size(48.dp).clip(CircleShape).tocable(etiqueta, onClick = onClick).semantics { contentDescription = etiqueta },
        contentAlignment = Alignment.Center,
    ) { Icon(icono, null, Modifier.size(24.dp), tint = tinta) }
}

@Composable
fun Encabezado(onVolver: () -> Unit, modifier: Modifier = Modifier, acciones: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        BotonIcono(Iconos.Volver, "Volver", onClick = onVolver)
        Box(Modifier.weight(1f))
        acciones()
    }
}

/**
 * La tira: cada columna es un grano. Los amarillos son lo importante, los comunes son charla,
 * y los palitos finos son la paja (las jodas que quedaron afuera).
 */
@Composable
fun TiraDeGranos(
    onda: List<Int>, tramos: List<Tramo>, duracionSeg: Int, modifier: Modifier = Modifier,
    normal: Color = c.sobreCampo.copy(alpha = .55f), importante: Color = c.grano, paja: Color = c.sobreCampo.copy(alpha = .3f),
    cabezal: Color = c.sobreCampo, posicion: Float? = null, onIr: ((Float) -> Unit)? = null,
) {
    val gesto = if (onIr == null) Modifier else Modifier
        .pointerInput(onIr) { detectTapGestures { onIr((it.x / size.width).coerceIn(0f, 1f)) } }
        .pointerInput(onIr) { detectHorizontalDragGestures { ch, _ -> ch.consume(); onIr((ch.position.x / size.width).coerceIn(0f, 1f)) } }
    Canvas(modifier.then(gesto)) {
        val paso = 7.dp.toPx()
        val n = (size.width / paso).toInt().coerceAtLeast(1)
        for (i in 0 until n) {
            val nivel = if (onda.isEmpty()) 0f else onda[(i * onda.size / n).coerceAtMost(onda.size - 1)] / 255f
            val t0 = i.toFloat() / n * duracionSeg
            val t1 = (i + 1f) / n * duracionSeg
            val g = clase(tramos, t0, t1)
            val x = paso * (i + .5f) + (size.width - n * paso) / 2
            val h = (size.height * (0.14f + 0.86f * nivel.pow(1.6f))).coerceAtMost(size.height)
            when (g) {
                Grano.PAJA -> drawLine(
                    paja, Offset(x - 1.dp.toPx(), size.height / 2 + h * .36f), Offset(x + 1.dp.toPx(), size.height / 2 - h * .36f),
                    1.3.dp.toPx(), StrokeCap.Round,
                )
                Grano.IMPORTANTE -> grano(x, size.height / 2, 6.dp.toPx(), h, importante)
                Grano.NORMAL -> grano(x, size.height / 2, 4.dp.toPx(), h * .86f, normal)
            }
        }
        if (posicion != null) {
            val x = size.width * posicion
            drawLine(cabezal, Offset(x, -6.dp.toPx()), Offset(x, size.height + 6.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
            drawCircle(cabezal, 4.5.dp.toPx(), Offset(x, -6.dp.toPx()))
        }
    }
}

private fun clase(t: List<Tramo>, a: Float, b: Float): Grano {
    var paja = 0f
    var normal = 0f
    for (x in t) {
        val s = minOf(b, x.fin.toFloat()) - maxOf(a, x.ini.toFloat())
        if (s <= 0) continue
        when (x.grano) {
            Grano.IMPORTANTE -> return Grano.IMPORTANTE
            Grano.PAJA -> paja += s
            Grano.NORMAL -> normal += s
        }
    }
    return if (paja > normal) Grano.PAJA else Grano.NORMAL
}

/** Un grano de maíz: ancho de hombros y con la punta hacia abajo. */
fun DrawScope.grano(x: Float, y: Float, w: Float, h: Float, color: Color) {
    val a = maxOf(h, w * 1.2f)
    val top = y - a / 2
    val p = Path().apply {
        moveTo(x, top)
        cubicTo(x + w * .62f, top, x + w * .56f, top + a * .45f, x + w * .42f, top + a * .68f)
        cubicTo(x + w * .3f, top + a * .88f, x + w * .1f, top + a, x, top + a)
        cubicTo(x - w * .1f, top + a, x - w * .3f, top + a * .88f, x - w * .42f, top + a * .68f)
        cubicTo(x - w * .56f, top + a * .45f, x - w * .62f, top, x, top)
        close()
    }
    drawPath(p, color)
}

@Composable
fun Casilla(hecha: Boolean, modifier: Modifier = Modifier) {
    val f by animateFloatAsState(if (hecha) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 700f), label = "tilde")
    val grano = c.grano
    val borde = c.suave
    val tilde = c.sobreGrano
    Canvas(modifier.size(26.dp)) {
        drawCircle(borde, size.minDimension / 2 - 1.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()), alpha = 1f - f)
        drawCircle(grano, size.minDimension / 2 * f.coerceAtLeast(0f))
        if (f > .3f) {
            val p = Path().apply {
                moveTo(size.width * .28f, size.height * .53f)
                lineTo(size.width * .44f, size.height * .68f)
                lineTo(size.width * .73f, size.height * .36f)
            }
            drawPath(p, tilde, style = androidx.compose.ui.graphics.drawscope.Stroke(2.4.dp.toPx(), cap = StrokeCap.Round), alpha = ((f - .3f) / .7f).coerceIn(0f, 1f))
        }
    }
}

@Composable
fun rotacion(abierto: Boolean): Float {
    val r by animateFloatAsState(if (abierto) 180f else 0f, spring(stiffness = 600f), label = "flecha")
    return r
}

fun Modifier.girar(g: Float) = graphicsLayer { rotationZ = g }
