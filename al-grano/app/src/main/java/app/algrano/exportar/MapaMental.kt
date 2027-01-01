package app.algrano.exportar

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.text.LineBreaker
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.graphics.createBitmap
import app.algrano.datos.Nodo

/**
 * Ubica y dibuja el mapa. Se usa igual en la pantalla, en la imagen y en el PDF.
 * En columna: el tallo baja y las ramas salen a la derecha, entra en el ancho del teléfono.
 * Abierto: el clásico, con el centro al medio y ramas a los dos lados.
 */
class MapaMental(raiz: Nodo, abierto: Boolean, private val colores: Colores, titulo: Typeface, cuerpo: Typeface) {
    class Colores(val tinta: Int, val fondo: Int, val centro: Int, val textoCentro: Int, val ramas: List<Int>, val textoRama: List<Int>)

    private class Caja(val x: Float, val y: Float, val w: Float, val h: Float, val texto: StaticLayout, val nivel: Int, val rama: Int)
    private class Linea(val x0: Float, val y0: Float, val x1: Float, val y1: Float, val rama: Int, val grosor: Float, val tallo: Boolean = false)

    private val cajas = mutableListOf<Caja>()
    private val lineas = mutableListOf<Linea>()
    var ancho = 0f
        private set
    var alto = 0f
        private set

    private val pCentro = pincel(titulo, 21f, colores.textoCentro)
    private val pRama = colores.textoRama.map { pincel(titulo, 17f, it) }
    private val pIdea = pincel(cuerpo, 15f, colores.tinta).apply { isFakeBoldText = false }
    private val pDetalle = pincel(cuerpo, 13.5f, colores.tinta).apply { alpha = 190 }

    init {
        if (abierto) ubicarAbierto(raiz) else ubicarColumna(raiz)
    }

    private fun pincel(t: Typeface, tam: Float, c: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = t; textSize = tam; color = c }

    private fun texto(s: String, p: TextPaint, max: Float, al: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL): StaticLayout {
        val w = minOf(max, Layout.getDesiredWidth(s, p) + 1).toInt().coerceAtLeast(1)
        val l = StaticLayout.Builder.obtain(s, 0, s.length, p, w).setAlignment(al).setIncludePad(false)
            .setBreakStrategy(LineBreaker.BREAK_STRATEGY_BALANCED).build()
        // Si al partir en renglones sobró ancho, ajustar la caja al texto.
        val real = (0 until l.lineCount).maxOf { l.getLineWidth(it) }.toInt() + 1
        return if (real >= w) l else StaticLayout.Builder.obtain(s, 0, s.length, p, real).setAlignment(al).setIncludePad(false)
            .setBreakStrategy(LineBreaker.BREAK_STRATEGY_BALANCED).build()
    }

    private fun color(i: Int) = i % colores.ramas.size

    private fun ubicarColumna(r: Nodo) {
        val total = 372f
        val m = 16f
        val tc = texto(r.texto, pCentro, total - m * 2 - 36)
        cajas += Caja(m, m, tc.width + 36f, tc.height + 24f, tc, 0, 0)
        val tallo = m + 14f
        var y = m + tc.height + 24f + 26f
        inicioTallo = m + tc.height + 24f
        xTallo = tallo
        r.hijos.forEachIndexed { i, ra ->
            val c = color(i)
            val t = texto(ra.texto, pRama[c], total - 52f - m - 28)
            val caja = Caja(52f, y, t.width + 28f, t.height + 16f, t, 1, c)
            val medio = y + caja.h / 2
            lineas += Linea(tallo, medio - 16f, 52f, medio, c, 5f, tallo = true)
            finTallo = medio - 16f
            cajas += caja
            val nace = y + caja.h
            y += caja.h + 12
            ra.hijos.forEach { idea ->
                val ti = texto(idea.texto, pIdea, total - 92f - m)
                lineas += Linea(70f, nace, 86f, y + ti.getLineBaseline(0) - 5f, c, 2.5f, tallo = true)
                cajas += Caja(92f, y, ti.width.toFloat(), ti.height.toFloat(), ti, 2, c)
                y += ti.height + 4
                idea.hijos.forEach { d ->
                    val td = texto(d.texto, pDetalle, total - 108f - m)
                    cajas += Caja(108f, y, td.width.toFloat(), td.height.toFloat(), td, 3, c)
                    y += td.height + 3
                }
                y += 8
            }
            y += 16
        }
        ancho = total
        alto = y
    }

    private fun ubicarAbierto(r: Nodo) {
        class Medida(val t: StaticLayout, val hijos: List<Medida>) {
            val propio = 0f
            var alto = 0f
        }
        val anchos = listOf(0f, 170f, 180f, 190f)
        fun medir(n: Nodo, nivel: Int, rama: Int): Medida {
            val p = when (nivel) { 1 -> pRama[rama]; 2 -> pIdea; else -> pDetalle }
            val m = Medida(texto(n.texto, p, anchos[nivel]), if (nivel < 3) n.hijos.map { medir(it, nivel + 1, rama) } else emptyList())
            val hueco = when (nivel) { 1 -> 26f; 2 -> 12f; else -> 7f }
            val propio = m.t.height + if (nivel == 1) 16f else 0f
            m.alto = maxOf(propio, m.hijos.sumOf { it.alto.toDouble() }.toFloat()) + hueco
            return m
        }
        val medidas = r.hijos.mapIndexed { i, n -> medir(n, 1, color(i)) }
        // Repartir las ramas en dos lados con alturas parecidas, respetando el orden.
        var corte = medidas.size
        val suma = medidas.sumOf { it.alto.toDouble() }
        var ac = 0.0
        for (i in medidas.indices) { ac += medidas[i].alto; if (ac >= suma / 2) { corte = i + 1; break } }
        if (medidas.size > 1) corte = corte.coerceAtMost(medidas.size - 1)
        val derecha = medidas.take(corte)
        val izquierda = medidas.drop(corte)
        val hd = derecha.sumOf { it.alto.toDouble() }.toFloat()
        val hi = izquierda.sumOf { it.alto.toDouble() }.toFloat()

        val tc = texto(r.texto, pCentro, 190f, Layout.Alignment.ALIGN_CENTER)
        val cw = tc.width + 44f
        val ch = tc.height + 32f
        alto = maxOf(hd, hi, ch) + 48f
        val hueco = 44f
        val lado = hueco + anchos[1] + 28f + hueco + anchos[2] + hueco + anchos[3] + 20f
        val xc = if (izquierda.isEmpty()) 24f + cw / 2 else 24f + lado + cw / 2
        val yc = alto / 2

        fun poner(m: Medida, x: Float, y: Float, nivel: Int, rama: Int, der: Boolean, px: Float, py: Float) {
            val relleno = if (nivel == 1) 28f else 0f
            val w = m.t.width + relleno
            val h = m.t.height + if (nivel == 1) 16f else 0f
            val cy = y + m.alto / 2
            val cx = if (der) x else x - w
            lineas += Linea(px, py, if (der) cx - (if (nivel == 1) 0f else 5f) else cx + w + (if (nivel == 1) 0f else 5f), cy, rama, when (nivel) { 1 -> 5f; 2 -> 2.5f; else -> 1.5f })
            cajas += Caja(cx, cy - h / 2, w, h, m.t, nivel, rama)
            var yh = cy - m.hijos.sumOf { it.alto.toDouble() }.toFloat() / 2
            m.hijos.forEach { k ->
                val sale = if (der) cx + w + (if (nivel == 1) 0f else 4f) else cx - (if (nivel == 1) 0f else 4f)
                poner(k, if (der) cx + w + hueco else cx - hueco, yh, nivel + 1, rama, der, sale, cy)
                yh += k.alto
            }
        }
        var y = yc - hd / 2
        derecha.forEachIndexed { i, m -> poner(m, xc + cw / 2 + hueco, y, 1, color(i), true, xc + cw / 2 - 12, yc); y += m.alto }
        y = yc - hi / 2
        izquierda.forEachIndexed { i, m -> poner(m, xc - cw / 2 - hueco, y, 1, color(corte + i), false, xc - cw / 2 + 12, yc); y += m.alto }
        cajas += Caja(xc - cw / 2, yc - ch / 2, cw, ch, tc, 0, 0)

        // Recortar a lo que realmente se usó.
        val izq = cajas.minOf { it.x } - 24f
        ancho = cajas.maxOf { it.x + it.w } + 24f - izq
        corrimiento = -izq
    }

    private var corrimiento = 0f
    private var xTallo = 0f
    private var inicioTallo = 0f
    private var finTallo = 0f

    fun dibujar(c: Canvas) {
        c.save()
        c.translate(corrimiento, 0f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val trazo = Path()
        if (finTallo > inicioTallo) {
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeWidth = 5f
            p.color = colores.centro
            c.drawLine(xTallo, inicioTallo, xTallo, finTallo, p)
        }
        lineas.forEach { l ->
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeWidth = l.grosor
            p.color = colores.ramas[l.rama]
            trazo.reset()
            trazo.moveTo(l.x0, l.y0)
            if (l.tallo) {
                val r = minOf(16f, l.y1 - l.y0)
                trazo.lineTo(l.x0, l.y1 - r)
                trazo.quadTo(l.x0, l.y1, l.x0 + minOf(16f, l.x1 - l.x0), l.y1)
                trazo.lineTo(l.x1, l.y1)
            } else {
                val mx = (l.x0 + l.x1) / 2
                trazo.cubicTo(mx, l.y0, mx, l.y1, l.x1, l.y1)
            }
            c.drawPath(trazo, p)
        }
        p.style = Paint.Style.FILL
        cajas.forEach { k ->
            val r = RectF(k.x, k.y, k.x + k.w, k.y + k.h)
            when (k.nivel) {
                0 -> { p.color = colores.centro; c.drawRoundRect(r, 22f, 22f, p) }
                1 -> { p.color = colores.ramas[k.rama]; c.drawRoundRect(r, k.h / 2, k.h / 2, p) }
                3 -> if (corrimiento == 0f) {
                    p.color = colores.ramas[k.rama]
                    c.drawOval(RectF(k.x - 11, k.y + 6, k.x - 6, k.y + 13), p)
                }
            }
            c.save()
            c.translate(k.x + (k.w - k.texto.width) / 2, k.y + (k.h - k.texto.height) / 2)
            k.texto.draw(c)
            c.restore()
        }
        c.restore()
    }

    fun imagen(maxLado: Int = 4096): Bitmap {
        val e = minOf(2.5f, maxLado / maxOf(ancho, alto))
        val b = createBitmap((ancho * e).toInt().coerceAtLeast(1), (alto * e).toInt().coerceAtLeast(1))
        Canvas(b).apply { drawColor(colores.fondo); scale(e, e); dibujar(this) }
        return b
    }
}
