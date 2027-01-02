package app.algrano.ia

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
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/** Donde se va anotando lo hecho, para seguir desde ahí si el sistema corta la app. */
interface Cuaderno {
    fun <T> leer(hoja: String, s: KSerializer<T>): T?
    fun <T> anotar(hoja: String, s: KSerializer<T>, v: T)
}

@Serializable class NTarea(val renglon: Int = 0, val quien: String = "", val que: String = "", val cuando: String = "")
@Serializable class NPunto(val renglon: Int = 0, val texto: String = "")
@Serializable class NTema(val renglon: Int = 0, val titulo: String = "", val explicacion: String = "", val puntos: List<String> = emptyList())
@Serializable class NRama(val rama: String = "", val ideas: List<String> = emptyList())
@Serializable class NTareas(val tareas: List<NTarea> = emptyList())
@Serializable class NPuntos(
    val decisiones: List<NPunto> = emptyList(), val avisos: List<NPunto> = emptyList(), val dudas: List<NPunto> = emptyList(),
    val conceptos: List<Concepto> = emptyList(), val repaso: List<Pregunta> = emptyList(),
)
@Serializable class NTemas(val temas: List<NTema> = emptyList())
@Serializable class NCierre(val titulo: String = "", val resumen: String = "", val mapa: List<NRama> = emptyList())

/** Lo que se sacó de cada bloque de la charla. Lo que está en null todavía no se preguntó. */
@Serializable
data class Notas(
    val tareas: NTareas? = null, val puntos: NPuntos? = null, val temas: NTemas? = null, val cierre: NCierre? = null,
    /** Cuáles de las tareas, contando desde 0, son tareas de verdad. */
    val pendientes: List<Int>? = null, val jodas: List<Int>? = null,
)

class Resultado(val analisis: Analisis, val tareas: List<Tarea>, val charla: List<Segmento>)

/** El trabajo de verdad: del audio al texto y del texto a lo importante. No sabe nada de Android. */
class Procesador(private val cuaderno: Cuaderno, private val seguir: () -> Unit = {}) {

    /**
     * Transcribe todo. El audio se corta en los momentos callados, en pedazos de hasta 24 segundos,
     * y no se descarta nada: el modelo se pierde menos que con un detector de voz.
     */
    fun transcribir(
        abrir: () -> Oido, audio: (Double, Double) -> FloatArray, niveles: ByteArray, duracion: Double, avance: (Int, Int) -> Unit,
    ): List<Segmento> {
        val cortes = Niveles.cortes(niveles, duracion)
        val hoja = ListSerializer(Frase.serializer())
        var oido: Oido? = null
        try {
            val frases = cortes.chunked(TANDA).flatMapIndexed { n, tanda ->
                val nombre = "voz%03d".format(n)
                cuaderno.leer(nombre, hoja) ?: tanda.flatMapIndexed { i, (ini, fin) ->
                    seguir()
                    avance(n * TANDA + i, cortes.size)
                    if (Niveles.callado(niveles, ini, fin)) emptyList()
                    else (oido ?: abrir().also { oido = it }).escuchar(audio(ini, fin)).map { it.corrida(ini) }
                }.also { cuaderno.anotar(nombre, hoja, it) }
            }
            return Voces.repartir(frases)
        } finally {
            oido?.close()
        }
    }

    /** Separa lo importante. Con [documento] los renglones no tienen hora, ni persona, ni jodas. */
    fun analizar(
        abrir: () -> Mente, modo: Modo, creada: Long, t: List<Segmento>, marcas: List<Int>, documento: Boolean, avance: (Int, Int) -> Unit,
    ): Resultado {
        var mente: Mente? = null
        fun abierta() = mente ?: abrir().also { mente = it }
        try {
            val bloques = bloques(t)
            val porBloque = (if (documento) 4 else 5) + if (bloques.size == 1) 1 else 0
            val total = bloques.size * porBloque + if (bloques.size == 1) 0 else 1
            val notas = bloques.mapIndexed { b, r ->
                seguir()
                bloque(b, r, t, modo, marcas, documento, bloques.size == 1, ::abierta) { avance(b * porBloque + it, total) }
            }
            avance(total - 1, total)
            val cierre = notas.singleOrNull()?.cierre ?: unir(notas, modo, documento, ::abierta)
            return armar(modo, creada, t, bloques, notas, cierre, documento)
        } finally {
            mente?.close()
        }
    }

    private fun bloque(
        b: Int, r: IntRange, t: List<Segmento>, modo: Modo, marcas: List<Int>, documento: Boolean, unico: Boolean, mente: () -> Mente, avance: (Int) -> Unit,
    ): Notas {
        val hoja = "nota%03d".format(b)
        var n = cuaderno.leer(hoja, Notas.serializer()) ?: Notas()
        var charla: Charla? = null
        var hechas = 0
        val conVoces = !documento && t.distinctBy { it.quien }.size > 1

        fun preguntar(p: String, forma: Forma, maximo: Int): String {
            seguir()
            val c = charla
            if (c != null) return c.preguntar(p, forma, maximo)
            val nueva = mente().charla(Instrucciones.sistema(modo, documento)).also { charla = it }
            val texto = r.joinToString("\n") { i -> "${i - r.first + 1}. ${if (conVoces) t[i].quien + ": " else ""}${t[i].texto}" }
            return nueva.preguntar("$texto\n\n$p", forma, maximo)
        }
        fun paso(falta: Boolean, hacer: () -> Notas) {
            avance(hechas++)
            if (falta) { n = hacer(); cuaderno.anotar(hoja, Notas.serializer(), n) }
        }

        try {
            val marcados = r.filter { i ->
                val fin = t.getOrNull(i + 1)?.ini ?: Int.MAX_VALUE
                marcas.any { m -> t[i].ini <= m + 2 && fin > m - 30 }
            }.map { it - r.first + 1 }
            val forma = if (modo == Modo.CLASE) Instrucciones.formaTareasClase else Instrucciones.formaTareas
            paso(n.tareas == null) {
                n.copy(tareas = leer(preguntar(Instrucciones.tareas(modo), forma, 900), NTareas.serializer()) ?: NTareas())
            }
            paso(n.pendientes == null) {
                val l = n.tareas?.tareas.orEmpty()
                val x = if (l.isEmpty()) "" else preguntar(
                    Instrucciones.revision + l.mapIndexed { i, x -> "\n${Instrucciones.letra(i)}. ${x.que}${if (x.quien.isBlank()) "" else " (${x.quien})"}" }.joinToString(""),
                    Instrucciones.formaRevision(l.size), l.size * 10 + 20,
                )
                val malas = DESCARTE.findAll(x).map { it.groupValues[1][0] - 'A' }.toSet()
                // Si no le gusta ninguna, lo más probable es que se haya confundido: mejor que sobre.
                n.copy(pendientes = l.indices.filter { it !in malas }.ifEmpty { l.indices.toList() })
            }
            paso(n.puntos == null) {
                val repaso = (r.sumOf { t[it].texto.length } / 700).coerceIn(1, 6)
                val x = if (modo == Modo.CLASE) preguntar(Instrucciones.estudio + Instrucciones.marcados(marcados), Instrucciones.formaEstudio(repaso), 1400)
                else preguntar(Instrucciones.puntos + Instrucciones.marcados(marcados), Instrucciones.formaPuntos, 1100)
                n.copy(puntos = leer(x, NPuntos.serializer()) ?: NPuntos())
            }
            paso(n.temas == null) { n.copy(temas = leer(preguntar(Instrucciones.temas, Instrucciones.formaTemas, 1500), NTemas.serializer()) ?: NTemas()) }
            if (unico) paso(n.cierre == null) {
                n.copy(cierre = leer(preguntar(Instrucciones.cierre, Instrucciones.formaCierre, 800), NCierre.serializer()) ?: NCierre())
            }
            if (!documento) paso(n.jodas == null) {
                val serios = citados(n)
                val dudosos = r.map { it - r.first + 1 }.filter { it !in serios }
                val x = if (dudosos.isEmpty()) "" else preguntar(
                    "${Instrucciones.jodas}\nRenglones: ${dudosos.joinToString(", ")}.", Instrucciones.formaJodas(dudosos), dudosos.size * 8 + 20,
                )
                n.copy(jodas = JODA.findAll(x).map { it.groupValues[1].toInt() }.filter { it in dudosos }.toList())
            }
        } finally {
            charla?.close()
        }
        return n
    }

    /** Con varios bloques, el título, el resumen y el mapa salen de las notas y no de la charla entera, que no entra. */
    private fun unir(notas: List<Notas>, modo: Modo, documento: Boolean, mente: () -> Mente): NCierre {
        cuaderno.leer("cierre", NCierre.serializer())?.let { return it }
        seguir()
        val temas = notas.flatMap { it.temas?.temas.orEmpty() }
        val fijos = notas.flatMap { n -> n.puntos?.decisiones.orEmpty().map { "Se decidió: ${it.texto}" } + n.tareas?.tareas.orEmpty().map { "Hay que: ${it.que}" } }
        val versiones = listOf(
            temas.map { "${it.titulo}: ${it.explicacion} ${it.puntos.joinToString(". ")}" } + fijos,
            temas.map { "${it.titulo}: ${it.explicacion}" } + fijos,
            temas.map { "${it.titulo}: ${it.explicacion}" },
            temas.map { it.titulo },
        )
        val l = versiones.firstOrNull { v -> v.sumOf { it.length } < BLOQUE * 1.6 } ?: versiones.last().take(400)
        val texto = l.mapIndexed { i, x -> "${i + 1}. $x" }.joinToString("\n")
        val r = mente().charla(Instrucciones.sistema(modo, documento)).use {
            it.preguntar("$texto\n\n${Instrucciones.cierre}", Instrucciones.formaCierre, 900)
        }
        return (leer(r, NCierre.serializer()) ?: NCierre()).also { cuaderno.anotar("cierre", NCierre.serializer(), it) }
    }

    private fun armar(
        modo: Modo, creada: Long, t: List<Segmento>, bloques: List<IntRange>, notas: List<Notas>, cierre: NCierre, documento: Boolean,
    ): Resultado {
        fun seg(b: Int, renglon: Int) = if (documento) null else (bloques[b].first + renglon - 1).takeIf { it in bloques[b] }?.let { t[it].ini }
        fun <T> cada(f: (Int, Notas) -> List<T>) = notas.flatMapIndexed { b, n -> f(b, n) }
        val personas = t.map { it.quien }.distinct()
        val varias = !documento && personas.size > 1

        val tareas = Repetidos.tareas(
            cada { b, n ->
                n.tareas?.tareas.orEmpty().filterIndexed { i, x -> i in (n.pendientes ?: listOf(i)) && x.que.count(Char::isLetter) > 5 }.map {
                    val cuando = it.cuando.algo()
                    Tarea(
                        it.que.trim().trimEnd('.').replaceFirstChar(Char::uppercase), if (varias) it.quien.algo() else it.quien.algo()?.takeIf { q -> q !in personas },
                        cuando?.let { c -> Fechas.concretar(c, creada) }, cuando != null && Fechas.urge(cuando, creada), seg(b, it.renglon),
                    )
                }
            },
        )
        val vistos = tareas.map { it.texto }.toMutableList()
        fun puntos(f: (NPuntos) -> List<NPunto>): List<Punto> {
            val l = Repetidos.puntos(cada { b, n -> n.puntos?.let(f).orEmpty().filter { it.texto.count(Char::isLetter) > 3 }.map { Punto(it.texto.trim(), seg(b, it.renglon)) } }, vistos)
            vistos += l.map { it.texto }
            return l
        }
        val decisiones = puntos { it.decisiones }
        val avisos = puntos { it.avisos }
        val dudas = puntos { it.dudas }
        val jodas = notas.flatMapIndexed { b, n -> n.jodas.orEmpty().map { bloques[b].first + it - 1 } }.toSet()
        val temas = cada { b, n ->
            val l = n.temas?.temas.orEmpty().filter { it.titulo.isNotBlank() }
            l.filter { x ->
                // Un tema que de punta a punta es casi todo joda no es un tema.
                val ini = bloques[b].first + x.renglon - 1
                val fin = l.map { bloques[b].first + it.renglon - 1 }.filter { it > ini }.minOrNull() ?: (bloques[b].last + 1)
                val suyos = (ini until fin).filter { it in bloques[b] }
                l.size < 3 || suyos.sumOf { if (it in jodas) t[it].texto.length else 0 } <= suyos.sumOf { t[it].texto.length } * .6
            }
                .map { Tema(it.titulo.trim().trimEnd('.'), it.explicacion.trim(), it.puntos.filter(String::isNotBlank).distinct(), seg(b, it.renglon)) }
        }
        val charla = t.mapIndexed { i, s -> s.copy(joda = i in jodas) }
        val titulo = cierre.titulo.trim().trimEnd('.').ifEmpty { temas.firstOrNull()?.titulo ?: "Sin título" }
        val ramas = cierre.mapa.filter { it.rama.isNotBlank() }.map { ra -> Nodo(ra.rama.trim(), ra.ideas.filter(String::isNotBlank).map { Nodo(it.trim().trimEnd('.')) }) }
        return Resultado(
            Analisis(
                titulo = titulo,
                resumen = cierre.resumen.trim().ifEmpty { temas.joinToString(" ") { it.explicacion } },
                participantes = if (varias) personas else emptyList(),
                decisiones = decisiones, tenerEnCuenta = avisos, dudas = dudas, temas = temas,
                conceptos = cada { _, n -> n.puntos?.conceptos.orEmpty() }.filter { it.termino.isNotBlank() && it.definicion.isNotBlank() }
                    .distinctBy { Repetidos.raiz(it.termino) },
                repaso = cada { _, n -> n.puntos?.repaso.orEmpty() }.filter { it.pregunta.isNotBlank() && it.respuesta.isNotBlank() }
                    .distinctBy { Repetidos.raiz(it.pregunta) },
                descartado = charla.filter { it.joda && it.texto.length > 25 }.sortedByDescending { it.texto.length }.take(3).sortedBy { it.ini }
                    .map { "\"${it.texto.corto(80)}\"" },
                mapa = Nodo(titulo, if (ramas.size >= 2) ramas else temas.map { x -> Nodo(x.titulo, x.puntos.map { Nodo(it.corto(60)) }) }),
            ),
            tareas, charla,
        )
    }

    companion object {
        private const val TANDA = 10
        /** Letras de charla por bloque: unos 10 minutos, lo que el modelo lee bien de una vez. */
        private const val BLOQUE = 7500
        private val JODA = Regex("(\\d+)=JODA")
        private val DESCARTE = Regex("([A-Z])=(RESUELTO|CHISTE)")

        fun bloques(t: List<Segmento>): List<IntRange> {
            val total = t.sumOf { it.texto.length + 12 }
            // Repartido parejo, para que no quede un último bloque de dos renglones.
            val meta = total / ((total + BLOQUE - 1) / BLOQUE).coerceAtLeast(1)
            val r = mutableListOf<IntRange>()
            var ini = 0
            var n = 0
            t.forEachIndexed { i, s ->
                n += s.texto.length + 12
                if (n >= meta && i < t.lastIndex && t.size - i > 3) { r += ini..i; ini = i + 1; n = 0 }
            }
            if (ini < t.size) r += ini..t.lastIndex
            return r
        }

        /** Parte un texto en renglones para poder citarlo. */
        fun renglones(texto: String): List<Segmento> = texto.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
            .fold(mutableListOf<String>()) { l, p ->
                // Los renglones cortados de un PDF se vuelven a pegar hasta que cierran la oración.
                val u = l.lastOrNull()
                if (u != null && u.length < 400 && u.last() !in ".:?!" && !p[0].isUpperCase() && !p[0].isDigit() && p[0] !in "-*•") l[l.size - 1] = "$u $p" else l += p
                l
            }
            .flatMap { it.partir(700) }.map { Segmento(0, "", it) }

        private fun String.partir(maximo: Int): List<String> {
            if (length <= maximo) return listOf(this)
            val corte = lastIndexOf(". ", maximo).takeIf { it > maximo / 3 }?.plus(1) ?: lastIndexOf(' ', maximo).takeIf { it > 0 } ?: maximo
            return listOf(substring(0, corte).trim()) + substring(corte).trim().partir(maximo)
        }

        private fun citados(n: Notas): Set<Int> = (
            n.tareas?.tareas.orEmpty().filterIndexed { i, _ -> i in n.pendientes.orEmpty() }.map { it.renglon } +
                n.puntos?.let { it.decisiones + it.avisos + it.dudas }.orEmpty().map { it.renglon }
            ).toSet()

        fun <T> leer(x: String, s: KSerializer<T>): T? = try {
            json.decodeFromString(s, Roto.arreglar(x))
        } catch (_: IllegalArgumentException) {
            null
        }

        private val NADA = Regex("null|-+|n/a|vac[ií]o|desconocido|ningun[oa]|pendiente|sin (especificar|definir|fecha|plazo).*|no (se|está|especific|mencion|defin|hay|aplica).*")

        private fun String.algo() = trim().trimEnd('.').takeIf {
            it.isNotEmpty() && !NADA.matches(it.lowercase())
        }

        private fun String.corto(n: Int) = if (length <= n) this else take(n).substringBeforeLast(' ').trimEnd(',', '.', ' ') + "…"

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
