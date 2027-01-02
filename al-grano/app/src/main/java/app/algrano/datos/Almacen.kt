package app.algrano.datos

import android.content.Context
import android.util.AtomicFile
import app.algrano.audio.Adts
import app.algrano.ia.Cuaderno
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
    encodeDefaults = true
}

/**
 * Cada grabación es una carpeta con archivos sueltos:
 * sesion.json, audio.aac, niveles.bin, audio.m4a, transcripcion.json, analisis.json, partes/.
 */
class Almacen(ctx: Context) {
    private val raiz = File(ctx.filesDir, "sesiones").apply { mkdirs() }
    private val _sesiones = MutableStateFlow(leerTodas())
    val sesiones: StateFlow<List<Sesion>> = _sesiones

    fun carpeta(id: String) = File(raiz, id).apply { mkdirs() }
    fun audio(id: String) = File(carpeta(id), "audio.aac")
    fun niveles(id: String) = File(carpeta(id), "niveles.bin")
    fun audioFinal(id: String) = File(carpeta(id), "audio.m4a")
    fun carpetaPartes(id: String) = File(carpeta(id), "partes").apply { mkdirs() }

    fun sesion(id: String) = _sesiones.value.firstOrNull { it.id == id }

    fun nueva(modo: Modo, origen: Origen, estado: Estado): Sesion {
        val ahora = System.currentTimeMillis()
        val base = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(ahora))
        var id = base
        var n = 2
        while (File(raiz, id).exists()) id = "$base-${n++}"
        return Sesion(id = id, creada = ahora, modo = modo, origen = origen, estado = estado).also(::guardar)
    }

    @Synchronized
    fun guardar(s: Sesion) {
        escribir(File(carpeta(s.id), "sesion.json"), Sesion.serializer(), s)
        val resto = _sesiones.value.filter { it.id != s.id }
        _sesiones.value = (resto + s).sortedByDescending { it.creada }
    }

    /** Cambia una sesión sin pisar lo que otro hilo haya tocado. Si ya la borraron, no hace nada. */
    @Synchronized
    fun cambiar(id: String, cambio: (Sesion) -> Sesion) {
        sesion(id)?.let { guardar(cambio(it)) }
    }

    @Synchronized
    fun borrar(id: String) {
        _sesiones.value = _sesiones.value.filter { it.id != id }
        File(raiz, id).deleteRecursively()
    }

    fun guardarTranscripcion(id: String, t: List<Segmento>) =
        escribir(File(carpeta(id), "transcripcion.json"), ListSerializer(Segmento.serializer()), t)

    fun transcripcion(id: String): List<Segmento> =
        leer(File(raiz, "$id/transcripcion.json"), ListSerializer(Segmento.serializer())).orEmpty()

    fun guardarAnalisis(id: String, a: Analisis) =
        escribir(File(carpeta(id), "analisis.json"), Analisis.serializer(), a)

    fun analisis(id: String): Analisis? = leer(File(raiz, "$id/analisis.json"), Analisis.serializer())

    /** Las anotaciones de un trabajo a medio hacer. Se borran cuando termina. */
    fun cuaderno(id: String) = object : Cuaderno {
        override fun <T> leer(hoja: String, s: KSerializer<T>): T? = leer(File(carpetaPartes(id), "$hoja.json"), s)
        override fun <T> anotar(hoja: String, s: KSerializer<T>, v: T) = escribir(File(carpetaPartes(id), "$hoja.json"), s, v)
    }

    /** Con [soloAnalisis] conserva lo ya transcripto o leído. */
    fun olvidarPartes(id: String, soloAnalisis: Boolean = false) {
        carpetaPartes(id).listFiles().orEmpty().filter { !soloAnalisis || it.name.startsWith("nota") || it.name.startsWith("cierre") }.forEach { it.delete() }
    }

    /** "Persona 2" pasa a ser "Martín" en todos lados. */
    fun nombrar(id: String, antes: String, ahora: String) {
        val n = Regex("\\b${Regex.escape(antes)}\\b")
        fun String.con() = replace(n, Regex.escapeReplacement(ahora))
        fun Punto.con() = copy(texto = texto.con())
        fun Nodo.con(): Nodo = Nodo(texto.con(), hijos.map { it.con() })
        guardarTranscripcion(id, transcripcion(id).map { it.copy(quien = if (it.quien == antes) ahora else it.quien) })
        analisis(id)?.let { a ->
            guardarAnalisis(
                id,
                a.copy(
                    resumen = a.resumen.con(), participantes = a.participantes.map { it.con() }.distinct(), decisiones = a.decisiones.map { it.con() },
                    tenerEnCuenta = a.tenerEnCuenta.map { it.con() }, dudas = a.dudas.map { it.con() },
                    temas = a.temas.map { t -> t.copy(explicacion = t.explicacion.con(), puntos = t.puntos.map { it.con() }) }, mapa = a.mapa.con(),
                ),
            )
        }
        cambiar(id) { s -> s.copy(tareas = s.tareas.map { it.copy(texto = it.texto.con(), responsable = it.responsable?.con()) }, version = s.version + 1) }
    }

    /**
     * Si el teléfono se apagó o el sistema mató la app en medio de una grabación, el audio ya está
     * en disco. Acá se lo rescata para procesarlo igual. Devuelve los ids rescatados.
     */
    fun rescatar(colgadas: List<Sesion>): List<String> = colgadas.mapNotNull { s ->
        val dur = if (audio(s.id).exists()) Adts.duracionMs(audio(s.id)) else 0
        if (dur < 1000) {
            borrar(s.id)
            null
        } else {
            guardar(s.copy(estado = Estado.EN_COLA, duracionMs = dur, aviso = "La grabación se cortó sola. Rescaté lo que había."))
            s.id
        }
    }

    private fun leerTodas(): List<Sesion> = raiz.listFiles().orEmpty()
        .mapNotNull { leer(File(it, "sesion.json"), Sesion.serializer()) }
        .sortedByDescending { it.creada }

    private fun <T> leer(f: File, s: KSerializer<T>): T? = try {
        if (f.exists()) json.decodeFromString(s, AtomicFile(f).readFully().decodeToString()) else null
    } catch (_: Exception) {
        null
    }

    private fun <T> escribir(f: File, s: KSerializer<T>, v: T) {
        val a = AtomicFile(f)
        val out = a.startWrite()
        try {
            out.write(json.encodeToString(s, v).encodeToByteArray())
            a.finishWrite(out)
        } catch (e: Exception) {
            a.failWrite(out)
            throw e
        }
    }
}
