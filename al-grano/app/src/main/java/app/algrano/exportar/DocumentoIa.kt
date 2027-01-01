package app.algrano.exportar

import app.algrano.datos.Analisis
import app.algrano.datos.Modo
import app.algrano.datos.Nodo
import app.algrano.datos.Punto
import app.algrano.datos.Segmento
import app.algrano.datos.Sesion
import app.algrano.ia.reloj
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class Fuente(val sesion: Sesion, val analisis: Analisis, val charla: List<Segmento>)

/**
 * Arma un documento Markdown pensado para dárselo como fuente a otra IA (ChatGPT, Claude,
 * Gemini, NotebookLM): con contexto, secciones claras y la charla sin las jodas.
 */
object DocumentoIa {
    fun crear(fuentes: List<Fuente>): String = buildString {
        if (fuentes.size == 1) {
            val f = fuentes[0]
            append("# ${titulo(f)}\n\n")
            append(comoLeer(listOf(f)))
            cuerpo(f, "##")
        } else {
            append("# ${fuentes.size} fuentes: ${fuentes.joinToString(", ") { titulo(it) }}\n\n")
            append(comoLeer(fuentes))
            append("## Índice de fuentes\n\n")
            fuentes.forEachIndexed { i, f -> append("${i + 1}. ${titulo(f)} (${fecha(f.sesion.creada)}): ${f.analisis.resumen}\n") }
            append("\n")
            fuentes.forEachIndexed { i, f ->
                append("---\n\n## Fuente ${i + 1}: ${titulo(f)}\n\n")
                cuerpo(f, "###")
            }
        }
    }.trimEnd() + "\n"

    private fun titulo(f: Fuente) = f.sesion.titulo ?: f.analisis.titulo

    private fun comoLeer(f: List<Fuente>) = buildString {
        val audio = f.any { it.charla.isNotEmpty() }
        append("> Documento de contexto para una inteligencia artificial. ")
        append("Respondé usando solo lo que dice acá; si algo no está, decilo.")
        if (audio) {
            append(" La transcripción es automática y puede tener errores en nombres o números.")
            append(" Las marcas [MM:SS] indican el momento de la grabación.")
            append(" Se sacaron los chistes y la charla que no venía al caso.")
        }
        append("\n\n")
    }

    private fun StringBuilder.cuerpo(f: Fuente, h: String) {
        val s = f.sesion
        val a = f.analisis
        append("$h Datos\n\n")
        append("- Tipo: ${if (s.tieneAudio) "${s.modo.nombre} grabada" else if (s.modo == Modo.CLASE) "Material de estudio" else "Documento"}\n")
        append("- Fecha: ${fecha(s.creada)}\n")
        if (s.duracionMs > 0) append("- Duración: ${duracion(s.duracionMs)}\n")
        if (a.participantes.isNotEmpty()) append("- Participantes: ${a.participantes.joinToString(", ")}\n")
        append("\n$h Resumen\n\n${a.resumen}\n\n")
        if (a.temas.isNotEmpty()) {
            append("$h Temas\n\n")
            a.temas.forEach { t ->
                append("$h# ${t.titulo}${marca(t.seg)}\n\n")
                if (t.explicacion.isNotBlank()) append("${t.explicacion}\n\n")
                if (t.puntos.isNotEmpty()) append(t.puntos.joinToString("\n") { "- $it" }).append("\n\n")
            }
        }
        if (s.tareas.isNotEmpty()) {
            append("$h Tareas\n\n")
            s.tareas.forEach { t ->
                val extra = listOfNotNull(
                    t.responsable?.let { "responsable: $it" }, t.fecha?.let { "fecha: $it" }, "urgente".takeIf { t.urgente },
                ).joinToString("; ")
                append("- [${if (t.hecha) "x" else " "}] ${t.texto}${if (extra.isEmpty()) "" else " ($extra)"}${marca(t.seg)}\n")
            }
            append("\n")
        }
        puntos("$h Decisiones", a.decisiones)
        puntos("$h A tener en cuenta", a.tenerEnCuenta)
        puntos("$h Dudas sin resolver", a.dudas)
        if (a.conceptos.isNotEmpty()) {
            append("$h Conceptos\n\n")
            a.conceptos.forEach { append("- **${it.termino}**: ${it.definicion}\n") }
            append("\n")
        }
        if (a.repaso.isNotEmpty()) {
            append("$h Preguntas de repaso\n\n")
            a.repaso.forEach { append("- **${it.pregunta}** ${it.respuesta}\n") }
            append("\n")
        }
        if (a.mapa.hijos.isNotEmpty()) {
            append("$h Mapa de ideas\n\n")
            rama(a.mapa, 0)
            append("\n")
        }
        val seria = f.charla.filter { !it.joda }
        if (seria.isNotEmpty()) {
            append("$h Transcripción\n\n")
            seria.forEach { append("[${reloj(it.ini)}] ${it.quien}: ${it.texto}\n\n") }
        }
    }

    private fun StringBuilder.puntos(t: String, l: List<Punto>) {
        if (l.isEmpty()) return
        append("$t\n\n")
        l.forEach { append("- ${it.texto}${marca(it.seg)}\n") }
        append("\n")
    }

    private fun StringBuilder.rama(n: Nodo, nivel: Int) {
        append("${"  ".repeat(nivel)}- ${n.texto}\n")
        n.hijos.forEach { rama(it, nivel + 1) }
    }

    private fun marca(s: Int?) = if (s == null) "" else " [${reloj(s)}]"
}

private val es = Locale("es", "AR")
fun fecha(ms: Long): String = SimpleDateFormat("d 'de' MMMM 'de' yyyy, HH:mm", es).format(Date(ms))

fun duracion(ms: Long): String {
    val s = ms / 1000
    return when {
        s < 60 -> "$s s"
        s < 3600 -> "${s / 60} min"
        s / 60 % 60 == 0L -> "${s / 3600} h"
        else -> "${s / 3600} h ${s / 60 % 60} min"
    }
}
