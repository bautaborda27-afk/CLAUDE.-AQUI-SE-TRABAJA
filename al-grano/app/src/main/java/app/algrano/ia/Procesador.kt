package app.algrano.ia

import app.algrano.audio.Adts
import app.algrano.audio.Niveles
import app.algrano.datos.Analisis
import app.algrano.datos.Concepto
import app.algrano.datos.Grano
import app.algrano.datos.Modo
import app.algrano.datos.Nodo
import app.algrano.datos.Pregunta
import app.algrano.datos.Punto
import app.algrano.datos.Segmento
import app.algrano.datos.Tarea
import app.algrano.datos.Tema
import app.algrano.datos.Tramo
import app.algrano.datos.json
import kotlinx.serialization.Serializable
import java.io.File

/** El trabajo de verdad: del audio al texto y del texto a lo importante. No sabe nada de Android. */
class Procesador(
    private val ia: Gemini,
    private val buenos: List<String>,
    private val livianos: List<String>,
) {
    @Serializable private class RSegmento(val inicio: String = "", val quien: String = "", val texto: String = "", val joda: Boolean = false)
    @Serializable private class RTranscripcion(val segmentos: List<RSegmento> = emptyList())
    @Serializable private class RPunto(val texto: String = "", val momento: String? = null)
    @Serializable private class RTarea(
        val texto: String = "", val responsable: String? = null, val fecha: String? = null,
        val urgente: Boolean = false, val momento: String? = null,
    )
    @Serializable private class RTema(
        val titulo: String = "", val explicacion: String = "", val puntos: List<String> = emptyList(), val momento: String? = null,
    )
    @Serializable private class RIdea(val texto: String = "", val detalles: List<String> = emptyList())
    @Serializable private class RRama(val texto: String = "", val ideas: List<RIdea> = emptyList())
    @Serializable private class RMapa(val centro: String = "", val ramas: List<RRama> = emptyList())
    @Serializable private class RAnalisis(
        val titulo: String = "", val resumen: String = "", val participantes: List<String> = emptyList(),
        val tareas: List<RTarea> = emptyList(), val decisiones: List<RPunto> = emptyList(),
        val tenerEnCuenta: List<RPunto> = emptyList(), val dudas: List<RPunto> = emptyList(),
        val temas: List<RTema> = emptyList(), val conceptos: List<Concepto> = emptyList(),
        val repaso: List<Pregunta> = emptyList(), val descartado: List<String> = emptyList(), val mapa: RMapa = RMapa(),
    )

    /**
     * Transcribe todo el audio por partes de unos 10 minutos. [guardada] y [guardar] permiten
     * retomar donde quedó si se corta internet a la mitad.
     */
    fun transcribir(
        audio: File,
        niveles: ByteArray,
        guardada: (Int) -> List<Segmento>?,
        guardar: (Int, List<Segmento>) -> Unit,
        avance: (Int, Int) -> Unit,
    ): List<Segmento> {
        val indice = Adts.indexar(audio)
        val dur = Adts.cuadroASegundos(indice.size - 1)
        val cortes = Niveles.cortes(niveles, dur)
        val todo = mutableListOf<Segmento>()
        cortes.forEachIndexed { n, (ini, fin) ->
            avance(n, cortes.size)
            val t = guardada(n) ?: run {
                if (Niveles.callado(niveles, ini, fin)) emptyList()
                else tramo(audio, indice, ini, fin, n, cortes.size, todo.takeLast(6))
            }.also { guardar(n, it) }
            todo += t
        }
        return todo
    }

    private fun tramo(
        audio: File, indice: LongArray, ini: Double, fin: Double, n: Int, total: Int, previos: List<Segmento>,
    ): List<Segmento> {
        val datos = Adts.recortar(audio, indice, Adts.segundosACuadro(ini), Adts.segundosACuadro(fin) + 1)
        return try {
            // Flash-Lite primero: tiene mucho más cupo gratis. Flash queda para el análisis.
            val r = ia.pedir(
                livianos + buenos, Instrucciones.transcribir, Instrucciones.pedidoTranscripcion(n, total, previos),
                listOf(Archivo("audio/aac", datos)), Instrucciones.esquemaTranscripcion, pensarPoco = true,
            )
            ordenar(json.decodeFromJsonElement(RTranscripcion.serializer(), r).segmentos, ini, fin)
        } catch (e: FallaIa) {
            val cortable = e is FallaIa.MuyLargo || e is FallaIa.Bloqueado
            when {
                // Se trabó o lo bloqueó: probar con dos mitades.
                cortable && fin - ini > 120 -> {
                    val medio = (ini + fin) / 2
                    val a = tramo(audio, indice, ini, medio, n, total, previos)
                    a + tramo(audio, indice, medio, fin, n, total, (previos + a).takeLast(6))
                }
                cortable -> listOf(Segmento(ini.toInt(), "Al Grano", "[Este pedacito no se pudo transcribir. Escuchalo en el audio.]"))
                else -> throw e
            }
        }
    }

    private fun ordenar(l: List<RSegmento>, ini: Double, fin: Double): List<Segmento> {
        var ultimo = ini.toInt()
        return l.filter { it.texto.isNotBlank() }.map {
            val s = segundos(it.inicio)?.plus(ini.toInt()) ?: ultimo
            ultimo = s.coerceIn(ultimo, maxOf(ultimo, fin.toInt()))
            Segmento(ultimo, it.quien.ifBlank { "Persona 1" }, it.texto.trim(), it.joda)
        }
    }

    fun analizar(
        modo: Modo, creada: Long, texto: String, archivos: List<Archivo>, marcas: List<Int>, duracionSeg: Int,
    ): Pair<Analisis, List<Tarea>> {
        val r = json.decodeFromJsonElement(
            RAnalisis.serializer(),
            ia.pedir(
                buenos + livianos, Instrucciones.analizar(modo),
                Instrucciones.pedidoAnalisis(creada, texto, marcas, archivos.isNotEmpty()),
                archivos, Instrucciones.esquemaAnalisis, pensarPoco = false,
            ),
        )
        fun seg(m: String?) = segundos(m)?.takeIf { duracionSeg > 0 }?.coerceIn(0, duracionSeg)
        fun puntos(l: List<RPunto>) = l.filter { it.texto.isNotBlank() }.map { Punto(it.texto.trim(), seg(it.momento)) }
        fun String?.algo() = this?.trim()?.takeIf { it.isNotEmpty() && it.lowercase() !in listOf("null", "-", "n/a", "no especificado", "sin especificar") }

        val a = Analisis(
            titulo = r.titulo.trim().trimEnd('.').ifEmpty { "Sin título" },
            resumen = r.resumen.trim(),
            participantes = r.participantes.filter { it.isNotBlank() },
            decisiones = puntos(r.decisiones),
            tenerEnCuenta = puntos(r.tenerEnCuenta),
            dudas = puntos(r.dudas),
            temas = r.temas.filter { it.titulo.isNotBlank() }
                .map { Tema(it.titulo.trim(), it.explicacion.trim(), it.puntos.filter(String::isNotBlank), seg(it.momento)) },
            conceptos = r.conceptos.filter { it.termino.isNotBlank() },
            repaso = r.repaso.filter { it.pregunta.isNotBlank() },
            descartado = r.descartado.filter { it.isNotBlank() },
            mapa = Nodo(
                r.mapa.centro.ifBlank { r.titulo },
                r.mapa.ramas.filter { it.texto.isNotBlank() }.map { ra ->
                    Nodo(ra.texto.trim(), ra.ideas.filter { it.texto.isNotBlank() }.map { i ->
                        Nodo(i.texto.trim(), i.detalles.filter { it.isNotBlank() }.map { Nodo(it.trim()) })
                    })
                },
            ),
        )
        val tareas = r.tareas.filter { it.texto.isNotBlank() }
            .map { Tarea(it.texto.trim(), it.responsable.algo(), it.fecha.algo(), it.urgente, seg(it.momento)) }
        return a to tareas
    }

    companion object {
        /** Pinta la tira: amarillo donde se dijo algo importante, paja donde hubo joda. */
        fun tramos(t: List<Segmento>, a: Analisis, tareas: List<Tarea>, marcas: List<Int>, duracionSeg: Int): List<Tramo> {
            if (t.isEmpty()) return emptyList()
            val claves = (tareas.mapNotNull { it.seg } + a.decisiones.mapNotNull { it.seg } +
                a.tenerEnCuenta.mapNotNull { it.seg } + a.dudas.mapNotNull { it.seg }).toSet()
            val r = mutableListOf<Tramo>()
            t.forEachIndexed { i, s ->
                val fin = maxOf(s.ini + 1, t.getOrNull(i + 1)?.ini ?: duracionSeg)
                val clave = claves.any { it in s.ini until fin } || marcas.any { it in s.ini..(fin + 15) }
                val g = if (clave) Grano.IMPORTANTE else if (s.joda) Grano.PAJA else Grano.NORMAL
                val u = r.lastOrNull()
                if (u != null && u.grano == g && u.fin >= s.ini) r[r.size - 1] = u.copy(fin = fin) else r += Tramo(s.ini, fin, g)
            }
            return r
        }
    }
}
