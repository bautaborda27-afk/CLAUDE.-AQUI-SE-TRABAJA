package app.algrano

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.core.content.IntentCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.algrano.audio.GrabacionService
import app.algrano.datos.Adjunto
import app.algrano.datos.Analisis
import app.algrano.datos.Estado
import app.algrano.datos.Modo
import app.algrano.datos.Origen
import app.algrano.datos.Segmento
import app.algrano.datos.Sesion
import app.algrano.exportar.Compartir
import app.algrano.exportar.Formato
import app.algrano.ia.FallaIa
import app.algrano.ia.Gemini
import app.algrano.ia.ProcesarWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.zip.ZipInputStream

sealed interface Pantalla {
    data object Inicio : Pantalla
    data object Grabando : Pantalla
    data class Detalle(val id: String) : Pantalla
    data object Ajustes : Pantalla
    data object Clave : Pantalla
}

class Contenido(val analisis: Analisis?, val charla: List<Segmento>)

class Vista(private val app: Application) : AndroidViewModel(app) {
    private val almacen = (app as App).almacen
    val ajustes = (app as App).ajustes
    private val compartir = Compartir(app, almacen)
    val sesiones = almacen.sesiones

    private val _pila = MutableStateFlow<List<Pantalla>>(listOf(Pantalla.Inicio))
    val pila: StateFlow<List<Pantalla>> = _pila
    private val _mensaje = MutableStateFlow<String?>(null)
    val mensaje: StateFlow<String?> = _mensaje
    /** Algo que se está generando: no dejar tocar dos veces. */
    private val _ocupado = MutableStateFlow(false)
    val ocupado: StateFlow<Boolean> = _ocupado

    init {
        viewModelScope.launch {
            GrabacionService.terminada.collect { id ->
                if (id == null) return@collect
                if (_pila.value.last() == Pantalla.Grabando) _pila.value = listOf(Pantalla.Inicio, Pantalla.Detalle(id))
                GrabacionService.vista()
            }
        }
        viewModelScope.launch {
            GrabacionService.error.collect { e ->
                if (e == null) return@collect
                _mensaje.value = e
                if (_pila.value.last() == Pantalla.Grabando) volver()
                GrabacionService.errorVisto()
            }
        }
    }

    fun ir(p: Pantalla) { if (_pila.value.last() != p) _pila.value += p }
    fun volver() { if (_pila.value.size > 1) _pila.value = _pila.value.dropLast(1) }
    fun abrir(id: String) { _pila.value = listOf(Pantalla.Inicio, Pantalla.Detalle(id)) }
    fun decir(m: String) { _mensaje.value = m }
    fun mensajeVisto() { _mensaje.value = null }

    fun grabar(modo: Modo) {
        if (GrabacionService.enCurso.value == null) {
            ajustes.modo = modo
            GrabacionService.iniciar(app, modo)
        }
        ir(Pantalla.Grabando)
    }

    fun ordenar(accion: String) = GrabacionService.ordenar(app, accion)

    suspend fun contenido(id: String) = withContext(Dispatchers.IO) {
        Contenido(almacen.analisis(id), almacen.transcripcion(id))
    }

    fun audio(id: String) = almacen.audioFinal(id)

    fun tildar(id: String, n: Int) = almacen.cambiar(id) { s ->
        s.copy(tareas = s.tareas.mapIndexed { i, t -> if (i == n) t.copy(hecha = !t.hecha) else t })
    }

    fun renombrar(id: String, t: String) = almacen.cambiar(id) { it.copy(titulo = t.trim()) }

    fun borrar(id: String) {
        ProcesarWorker.cancelar(app, id)
        if (_pila.value.any { it == Pantalla.Detalle(id) }) _pila.value = listOf(Pantalla.Inicio)
        viewModelScope.launch(Dispatchers.IO) { almacen.borrar(id) }
    }

    fun reintentar(id: String, modo: Modo? = null) {
        almacen.cambiar(id) {
            it.copy(
                estado = Estado.EN_COLA, aviso = null, modo = modo ?: it.modo,
                titulo = if (modo != null) null else it.titulo,
            )
        }
        ProcesarWorker.encolar(app, id)
    }

    /** Devuelve null si la clave anda, o qué pasó si no. */
    suspend fun probarClave(clave: String): String? = withContext(Dispatchers.IO) {
        val c = clave.trim()
        try {
            val m = Gemini(BuildConfig.GEMINI_BASE, c).modelos()
            ajustes.modelosBuenos = m.buenos
            ajustes.modelosLivianos = m.livianos
            ajustes.guardarClave(c)
            sesiones.value.filter { it.estado == Estado.SIN_CLAVE || it.estado == Estado.ERROR && "clave" in it.aviso.orEmpty() }
                .forEach { reintentar(it.id) }
            null
        } catch (_: FallaIa.ClaveInvalida) {
            "Google dice que esa clave no es válida. Fijate de copiarla entera."
        } catch (e: FallaIa) {
            e.message
        } catch (_: IOException) {
            "No hay conexión. Probá de nuevo cuando tengas internet."
        } catch (_: IllegalArgumentException) {
            "Esa clave tiene caracteres raros. Copiala de nuevo."
        }
    }

    fun sumarTexto(texto: String, modo: Modo) {
        if (texto.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val s = almacen.nueva(modo, Origen.TEXTO, Estado.EN_COLA)
            File(almacen.carpeta(s.id), "original_0").writeText(texto)
            almacen.guardar(s.copy(adjuntos = listOf(Adjunto("original_0", "text/plain", "Texto pegado"))))
            ProcesarWorker.encolar(app, s.id)
            withContext(Dispatchers.Main) { abrir(s.id) }
        }
    }

    fun sumarArchivos(uris: List<Uri>, modo: Modo, mimeAvisado: String? = null) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            var ultima: String? = null
            try {
                val con = uris.map { it to (app.contentResolver.getType(it) ?: mimeAvisado ?: "") }
                val (audios, otros) = con.partition { it.second.startsWith("audio/") || it.second.startsWith("video/") || it.second == "application/ogg" }
                audios.forEach { (u, _) -> ultima = copiar(listOf(u to "audio"), modo, Origen.AUDIO) }
                if (otros.isNotEmpty()) ultima = copiar(otros, modo, Origen.DOCUMENTO)
            } catch (e: NoSePuede) {
                _mensaje.value = e.message
            } catch (_: Exception) {
                _mensaje.value = "No pude abrir ese archivo."
            }
            ultima?.let { withContext(Dispatchers.Main) { abrir(it) } }
        }
    }

    private class NoSePuede(m: String) : Exception(m)

    private fun copiar(l: List<Pair<Uri, String>>, modo: Modo, origen: Origen): String {
        l.firstOrNull { (_, m) -> origen != Origen.AUDIO && !m.startsWith("image/") && !m.startsWith("text/") && m != PDF && m != DOCX }
            ?.let { throw NoSePuede("Ese tipo de archivo no lo puedo leer. Probá con PDF, Word, foto, audio o texto.") }
        val s = almacen.nueva(modo, origen, Estado.EN_COLA)
        try {
            val adj = l.mapIndexed { i, (u, mime) ->
                val f = File(almacen.carpeta(s.id), "original_$i")
                app.contentResolver.openInputStream(u)!!.use { e ->
                    if (mime == DOCX) f.writeText(leerDocx(ZipInputStream(e))) else f.outputStream().use { e.copyTo(it) }
                }
                Adjunto(f.name, if (mime.startsWith("text/") || mime == DOCX) "text/plain" else mime, nombre(u))
            }
            almacen.guardar(s.copy(adjuntos = adj))
        } catch (e: Exception) {
            almacen.borrar(s.id)
            throw e
        }
        ProcesarWorker.encolar(app, s.id)
        return s.id
    }

    private fun leerDocx(z: ZipInputStream): String {
        generateSequence { z.nextEntry }.firstOrNull { it.name == "word/document.xml" }
            ?: throw NoSePuede("Ese Word está dañado o es de un formato viejo. Guardalo como PDF y probá de nuevo.")
        return z.readBytes().decodeToString()
            .replace(Regex("</w:p>|<w:br[^>]*/>"), "\n").replace(Regex("<w:tab[^>]*/>|</w:tc>"), "\t")
            .replace(Regex("<[^>]+>"), "")
            .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")
    }

    private fun nombre(u: Uri): String =
        app.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "Archivo"

    /** Lo que llega desde "Compartir" en otra app. Devuelve true si había algo. */
    fun recibir(i: Intent): Boolean {
        when (i.action) {
            Intent.ACTION_SEND -> {
                val u = IntentCompat.getParcelableExtra(i, Intent.EXTRA_STREAM, Uri::class.java)
                val t = i.getStringExtra(Intent.EXTRA_TEXT)
                if (u != null) sumarArchivos(listOf(u), ajustes.modo, i.type)
                else if (t != null) sumarTexto(t, ajustes.modo)
                else return false
            }
            Intent.ACTION_SEND_MULTIPLE ->
                sumarArchivos(IntentCompat.getParcelableArrayListExtra(i, Intent.EXTRA_STREAM, Uri::class.java).orEmpty(), ajustes.modo, i.type)
            Intent.ACTION_VIEW -> abrir(i.getStringExtra("sesion") ?: return false)
            else -> return false
        }
        return true
    }

    fun exportar(id: String, f: Formato, descargar: Boolean) = ocupar {
        val a = compartir.generar(id, f) ?: error("Todavía no hay nada para compartir.")
        if (descargar && Build.VERSION.SDK_INT >= 29) {
            compartir.aDescargas(a, f.mime)
            _mensaje.value = "Guardado en Descargas, carpeta Al Grano"
        } else compartir.mandar(a, f.mime)
    }

    fun exportarJuntas(ids: List<String>) = ocupar {
        compartir.mandar(compartir.generarJuntas(ids), Formato.DOCUMENTO_IA.mime)
    }

    suspend fun textoIa(id: String) = withContext(Dispatchers.IO) { compartir.textoIa(listOf(id)) }

    private fun ocupar(f: () -> Unit) {
        if (_ocupado.value) return
        _ocupado.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try { f() } catch (e: Exception) { _mensaje.value = e.message ?: "No pude generar el archivo." }
            finally { _ocupado.value = false }
        }
    }

    companion object {
        const val PDF = "application/pdf"
        const val DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        val TIPOS = arrayOf("audio/*", "video/*", "image/*", "text/*", PDF, DOCX)
    }
}
