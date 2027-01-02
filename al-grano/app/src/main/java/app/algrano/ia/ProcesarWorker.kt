package app.algrano.ia

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Process
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.algrano.App
import app.algrano.audio.EscritorAac
import app.algrano.audio.GrabacionService
import app.algrano.audio.Importador
import app.algrano.audio.LectorAac
import app.algrano.audio.Niveles
import app.algrano.datos.Estado
import app.algrano.datos.Segmento
import app.algrano.datos.Sesion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Procesa una sesión en segundo plano, sin internet. Cada paso queda anotado: si Android corta el
 * trabajo o empieza una grabación, después sigue desde ahí.
 */
class ProcesarWorker(ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    private val app = ctx.applicationContext as App
    private val almacen = app.almacen
    private val id = p.inputData.getString("id").orEmpty()
    private val intentos get() = File(almacen.carpeta(id), "intentos")

    @Volatile private var cortado = false
    @Volatile private var mente: Mente? = null
    private fun cortar() { cortado = true; mente?.cortar() }

    /**
     * Mientras lee un texto largo, el modelo no se puede frenar: suelta recién al terminar. Hasta entonces
     * se lo manda a los núcleos lentos con la prioridad mínima, para que el micrófono no pierda nada.
     */
    private fun ceder() {
        File("/proc/self/task").list().orEmpty().mapNotNull { it.toIntOrNull() }.forEach { hilo ->
            try {
                if (Process.getThreadPriority(hilo) == SUAVE) Process.setThreadPriority(hilo, Process.THREAD_PRIORITY_LOWEST)
            } catch (_: Exception) { } // Ese hilo ya terminó.
        }
    }

    private fun seguir() { if (cortado || isStopped) throw Cortado() }

    override suspend fun doWork(): Result = turno.withLock {
        val s = almacen.sesion(id)
        if (s == null || !s.trabajando && s.estado != Estado.SIN_IA) return@withLock Result.success()
        if (!app.motores.lista) {
            almacen.cambiar(id) { it.copy(estado = Estado.SIN_IA, aviso = null) }
            return@withLock Result.success()
        }
        if (GrabacionService.enCurso.value != null) return@withLock paraDespues()
        // Con esto Android deja terminar reuniones largas. Si no lo permite, se sigue igual por partes.
        try { setForeground(getForegroundInfo()) } catch (_: Exception) { }

        coroutineScope {
            // Grabar es sagrado: si empieza una grabación, se suelta la memoria y el procesador enseguida.
            val vigia = launch(Dispatchers.Default) {
                try {
                    GrabacionService.enCurso.first { it != null }
                    ceder()
                    // Se insiste, por si el primer pedido cae justo entre dos preguntas.
                    while (true) { cortar(); delay(1000) }
                } finally {
                    cortar()
                }
            }
            val r = withContext(Dispatchers.IO) {
                // Los hilos que abre el modelo heredan esta prioridad: si falta procesador, lo demás pasa primero.
                Process.setThreadPriority(SUAVE)
                try {
                    trabajar(s)
                    Result.success()
                } catch (e: Throwable) {
                    resolver(e)
                } finally {
                    Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT)
                }
            }
            vigia.cancel()
            // Si la borraron mientras trabajaba, que no quede ninguna anotación suelta.
            if (almacen.sesion(id) == null) almacen.borrar(id)
            r
        }
    }

    private fun resolver(e: Throwable): Result = when {
        // Parar a pedido no cuenta como intento fallido.
        isStopped || cortado || e is Cortado -> {
            intentos.delete()
            if (!isStopped && GrabacionService.enCurso.value != null) paraDespues() else Result.retry()
        }
        e is Importador.SinAudio || e is Lector.NoSePuede || e is NoEntra || e is Vacio -> fallar(e.message!!)
        e is OutOfMemoryError -> fallar(NoEntra().message!!)
        almacen.transcripcion(id).isNotEmpty() -> fallar("Quedó todo transcripto, pero no pude armar el resumen. Probá de nuevo. (${detalle(e)})")
        else -> fallar("No pude procesar esto. El original sigue guardado. (${detalle(e)})")
    }

    private fun detalle(e: Throwable) = (e.message ?: e.javaClass.simpleName).lineSequence().first().take(120)

    private fun paraDespues(): Result {
        almacen.cambiar(id) { it.copy(estado = Estado.EN_COLA, aviso = "Sigo cuando termines de grabar.") }
        // Al terminar la grabación se vuelven a encolar las pendientes. Si justo terminó, se reintenta.
        return if (GrabacionService.enCurso.value == null) Result.retry() else Result.success()
    }

    private fun fallar(m: String): Result {
        // Si se pudo avisar, Android no mató la app: no cuenta para el límite de intentos.
        intentos.delete()
        almacen.cambiar(id) { it.copy(estado = Estado.ERROR, aviso = m) }
        app.avisos.sobre(id, "No pude terminar", "Tocá para ver qué pasó")
        return Result.success()
    }

    private class Vacio(m: String) : Exception(m)
    private class NoEntra : Exception("Este teléfono se quedó sin memoria para la IA. Cerrá las otras apps y probá de nuevo. Lo que ya se transcribió queda guardado.")

    /**
     * Si la memoria no alcanza, Android mata la app sin avisar y el trabajo vuelve a empezar, para
     * siempre. Por eso se cuenta cada intento, y la cuenta vuelve a cero con cada paso que sale bien.
     */
    private fun contandoIntentos(): Cuaderno {
        val n = if (intentos.exists()) intentos.readText().toIntOrNull() ?: 0 else 0
        if (n >= 3) { intentos.delete(); throw NoEntra() }
        intentos.writeText("${n + 1}")
        val c = almacen.cuaderno(id)
        return object : Cuaderno by c {
            override fun <T> anotar(hoja: String, s: KSerializer<T>, v: T) { c.anotar(hoja, s, v); intentos.writeText("1") }
        }
    }

    private fun trabajar(s: Sesion) {
        val cuaderno = contandoIntentos()
        val p = Procesador(cuaderno, ::seguir)
        var dur = 0
        val t = if (s.tieneAudio) escuchar(s, p).also { dur = (almacen.sesion(id)!!.duracionMs / 1000).toInt() } else leer(s, cuaderno)
        seguir()

        fun avance(n: Int, total: Int) = almacen.cambiar(id) { it.copy(estado = Estado.ANALIZANDO, parte = n, partes = total, aviso = null) }
        avance(0, 1)
        val r = p.analizar({ app.motores.abrirMente().also { mente = it; if (cortado) it.cortar() } }, s.modo, s.creada, t, s.marcas, !s.tieneAudio, ::avance)
        mente = null
        if (s.tieneAudio) almacen.guardarTranscripcion(id, r.charla)
        almacen.guardarAnalisis(id, r.analisis)
        almacen.cambiar(id) {
            it.copy(
                estado = Estado.LISTO, titulo = it.titulo ?: r.analisis.titulo, tareas = r.tareas, aviso = null,
                tramos = if (s.tieneAudio) Procesador.tramos(r.charla, r.analisis, r.tareas, s.marcas, dur) else emptyList(),
            )
        }
        almacen.olvidarPartes(id)
        intentos.delete()
        val n = r.tareas.size
        app.avisos.sobre(id, almacen.sesion(id)?.titulo ?: r.analisis.titulo, if (n == 0) "Ya podés ver el resumen" else if (n == 1) "Hay 1 cosa para hacer" else "Hay $n cosas para hacer")
    }

    private fun escuchar(s: Sesion, p: Procesador): List<Segmento> {
        val audio = almacen.audio(id)
        val original = s.adjuntos.firstOrNull()?.let { File(almacen.carpeta(id), it.archivo) }
        if (original != null && original.exists()) {
            almacen.cambiar(id) { it.copy(estado = Estado.PREPARANDO, aviso = null) }
            Importador.convertir(original, audio, almacen.niveles(id)) { !cortado && !isStopped }
            original.delete()
        }
        val niveles = Niveles.leer(almacen.niveles(id))
        if (!almacen.audioFinal(id).exists()) EscritorAac.armarM4a(audio, almacen.audioFinal(id))
        val lector = LectorAac(audio)
        almacen.cambiar(id) { it.copy(duracionMs = (lector.duracion * 1000).toLong(), onda = Niveles.onda(niveles, 240)) }
        almacen.transcripcion(id).ifEmpty { null }?.let { return it }
        val t = p.transcribir(app.motores::abrirOido, lector::leer, niveles, lector.duracion) { n, total ->
            almacen.cambiar(id) { it.copy(estado = Estado.TRANSCRIBIENDO, parte = n, partes = total, aviso = null) }
        }
        if (t.isEmpty()) throw Vacio("No se escucha a nadie hablando en esta grabación. El audio quedó guardado.")
        almacen.guardarTranscripcion(id, t)
        return t
    }

    /** Documentos, fotos y textos: todo termina siendo texto. */
    private fun leer(s: Sesion, cuaderno: Cuaderno): List<Segmento> {
        almacen.cambiar(id) { it.copy(estado = Estado.PREPARANDO, aviso = null) }
        val lector = Lector(app)
        val carpeta = almacen.carpeta(id)
        val partes = almacen.carpetaPartes(id)
        val piezas: List<Any> = s.adjuntos.flatMap { a ->
            seguir()
            val f = File(carpeta, a.archivo)
            when {
                a.mime == "text/plain" -> listOf(f.readText())
                a.mime.startsWith("image/") -> listOf(lector.foto(f, partes))
                else -> lector.textoPdf(f)?.let { listOf(it) } ?: lector.paginas(f, partes)
            }
        }
        val fotos = piezas.filterIsInstance<File>()
        var vista: Mente? = null
        val textos = try {
            piezas.map { x ->
                if (x !is File) return@map x as String
                val n = fotos.indexOf(x)
                cuaderno.leer("foto%03d".format(n), String.serializer()) ?: run {
                    seguir()
                    almacen.cambiar(id) { it.copy(estado = Estado.LEYENDO, parte = n, partes = fotos.size, aviso = null) }
                    val m = vista ?: app.motores.abrirMente(conFotos = true).also { vista = it; mente = it; if (cortado) it.cortar() }
                    m.charla("Leés fotos de apuntes, pizarrones y documentos.").use { it.preguntar(Instrucciones.LEER_FOTO, Forma.Libre, 1800, x) }
                        .also { cuaderno.anotar("foto%03d".format(n), String.serializer(), it) }
                }
            }
        } finally {
            mente = null
            vista?.close()
        }
        val largo = textos.sumOf { it.length }
        if (largo > MUCHO) throw Lector.NoSePuede("Son unas ${largo / 2500} páginas de texto, demasiado para el teléfono de una sola vez. Probá con un capítulo por vez.")
        return Procesador.renglones(textos.joinToString("\n\n")).ifEmpty { throw Vacio("No encontré texto para leer ahí.") }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val n = app.avisos.procesando()
        return if (Build.VERSION.SDK_INT >= 29) ForegroundInfo(2, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else ForegroundInfo(2, n)
    }

    companion object {
        /** La más baja que Android todavía deja correr en los núcleos rápidos. */
        private const val SUAVE = Process.THREAD_PRIORITY_BACKGROUND - 1

        private val turno = Mutex()
        /** Letras de un documento: más que esto serían horas de trabajo. */
        private const val MUCHO = 250_000

        fun encolar(ctx: Context, id: String, pisar: Boolean = true) {
            WorkManager.getInstance(ctx).enqueueUniqueWork(
                "procesar-$id", if (pisar) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<ProcesarWorker>()
                    .setInputData(workDataOf("id" to id))
                    .setBackoffCriteria(BackoffPolicy.LINEAR, 30, TimeUnit.SECONDS)
                    .build(),
            )
        }

        /** Las que quedaron esperando: a la IA, o a que terminara una grabación. */
        fun encolarPendientes(ctx: Context) {
            val a = (ctx.applicationContext as App).almacen
            a.sesiones.value.filter { it.trabajando || it.estado == Estado.SIN_IA }.sortedBy { it.creada }.forEach { encolar(ctx, it.id, pisar = false) }
        }

        fun cancelar(ctx: Context, id: String) = WorkManager.getInstance(ctx).cancelUniqueWork("procesar-$id")
    }
}
