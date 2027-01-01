package app.algrano.exportar

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File

/** Resumen en A4 para imprimir o mandar, con el mapa mental al final en una hoja apaisada. */
class ResumenPdf(private val titulo: Typeface, private val cuerpo: Typeface, private val negrita: Typeface) {
    private val w = 595
    private val h = 842
    private val m = 54f
    private val tinta = 0xFF16281C.toInt()
    private val suave = 0xFF5D6B58.toInt()
    private val doc = PdfDocument()
    private var hoja: PdfDocument.Page? = null
    private var n = 0
    private var y = 0f

    private fun p(t: Typeface, tam: Float, c: Int = tinta) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = t; textSize = tam; color = c }
    private val pTitulo = p(titulo, 26f)
    private val pSeccion = p(titulo, 16f)
    private val pTema = p(negrita, 11.5f)
    private val pTexto = p(cuerpo, 11.5f)
    private val pDato = p(cuerpo, 10f, suave)

    private fun nueva() {
        cerrarHoja()
        hoja = doc.startPage(PdfDocument.PageInfo.Builder(w, h, ++n).create())
        y = m
    }

    private fun cerrarHoja() {
        hoja?.let {
            it.canvas.drawText("$n", w - m, h - 30f, Paint(pDato).apply { textAlign = Paint.Align.RIGHT })
            doc.finishPage(it)
        }
        hoja = null
    }

    private fun escribir(t: String, p: TextPaint, sangria: Float = 0f, antes: Float = 0f, vineta: String? = null, conLoQueSigue: Float = 0f) {
        if (t.isBlank()) return
        val l = StaticLayout.Builder.obtain(t, 0, t.length, p, (w - m * 2 - sangria).toInt())
            .setLineSpacing(0f, 1.3f).setIncludePad(false).setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE).build()
        if (hoja == null) nueva()
        if (y > m) y += antes
        if (conLoQueSigue > 0 && y + l.height + conLoQueSigue > h - m) nueva()
        var i = 0
        while (i < l.lineCount) {
            val alto = l.getLineBottom(i) - l.getLineTop(i)
            if (y + alto > h - m) nueva()
            val c = hoja!!.canvas
            if (i == 0 && vineta != null) c.drawText(vineta, m + sangria - 14f, y + l.getLineBaseline(0) - l.getLineTop(0), p)
            c.drawText(t, l.getLineStart(i), l.getLineVisibleEnd(i), m + sangria, y + l.getLineBaseline(i) - l.getLineTop(i), p)
            y += alto
            i++
        }
    }

    private fun seccion(t: String) = escribir(t, pSeccion, antes = 20f, conLoQueSigue = 40f).also { y += 4 }

    fun crear(f: Fuente, mapa: MapaMental?, destino: File) {
        val s = f.sesion
        val a = f.analisis
        escribir(s.titulo ?: a.titulo, pTitulo)
        escribir(
            listOfNotNull(fecha(s.creada), duracion(s.duracionMs).takeIf { s.duracionMs > 0 }, a.participantes.joinToString(", ").ifBlank { null }).joinToString("   "),
            pDato, antes = 4f,
        )
        escribir(a.resumen, pTexto, antes = 14f)
        if (s.tareas.isNotEmpty()) {
            seccion("Para hacer")
            s.tareas.forEach { t ->
                escribir(t.texto, pTexto, 16f, 5f, if (t.hecha) "✓" else "○")
                escribir(listOfNotNull(t.responsable, t.fecha, "Urgente".takeIf { t.urgente }).joinToString(", "), pDato, 16f)
            }
        }
        lista("Decisiones", a.decisiones.map { it.texto })
        lista("A tener en cuenta", a.tenerEnCuenta.map { it.texto })
        lista("Dudas sin resolver", a.dudas.map { it.texto })
        if (a.temas.isNotEmpty()) {
            seccion("Temas")
            a.temas.forEach { t ->
                escribir(t.titulo, pTema, antes = 10f, conLoQueSigue = 30f)
                escribir(t.explicacion, pTexto, antes = 2f)
                t.puntos.forEach { escribir(it, pTexto, 16f, 3f, "•") }
            }
        }
        if (a.conceptos.isNotEmpty()) {
            seccion("Conceptos")
            a.conceptos.forEach {
                escribir(it.termino, pTema, antes = 7f, conLoQueSigue = 20f)
                escribir(it.definicion, pTexto)
            }
        }
        if (a.repaso.isNotEmpty()) {
            seccion("Repaso")
            a.repaso.forEach {
                escribir(it.pregunta, pTema, antes = 7f, conLoQueSigue = 20f)
                escribir(it.respuesta, pTexto)
            }
        }
        cerrarHoja()
        if (mapa != null) {
            val pag = doc.startPage(PdfDocument.PageInfo.Builder(h, w, ++n).create())
            val e = minOf((h - 48f) / mapa.ancho, (w - 48f) / mapa.alto, 1.2f)
            pag.canvas.translate((h - mapa.ancho * e) / 2, (w - mapa.alto * e) / 2)
            pag.canvas.scale(e, e)
            mapa.dibujar(pag.canvas)
            doc.finishPage(pag)
        }
        destino.outputStream().use { doc.writeTo(it) }
        doc.close()
    }

    private fun lista(t: String, l: List<String>) {
        if (l.isEmpty()) return
        seccion(t)
        l.forEach { escribir(it, pTexto, 16f, 5f, "•") }
    }
}
