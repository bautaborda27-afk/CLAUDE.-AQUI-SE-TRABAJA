package app.algrano.ia

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.algrano.App
import app.algrano.BuildConfig
import app.algrano.MainActivity
import app.algrano.R
import app.algrano.audio.Adts
import app.algrano.audio.EscritorAac
import app.algrano.audio.Importador
import app.algrano.audio.Niveles
import app.algrano.datos.Estado
import app.algrano.datos.Sesion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Procesa una sesión en segundo plano. Si se corta, WorkManager lo retoma desde la última parte lista. */
class ProcesarWorker(ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    private val app = ctx.applicationContext as App
    private val almacen = app.almacen
    private val id = p.inputData.getString("id").orEmpty()

    override suspend fun doWork(): Result = turno.withLock {
        val s = almacen.sesion(id) ?: return@withLock Result.success()
        val clave = app.ajustes.clave.value
        if (clave == null) {
            almacen.cambiar(id) { it.copy(estado = Estado.SIN_CLAVE) }
            return@withLock Result.success()
        }
        // Con esto Android deja terminar reuniones largas. Si no lo permite, se sigue igual por partes.
        try { setForeground(getForegroundInfo()) } catch (_: Exception) { }

        withContext(Dispatchers.IO) {
            try {
                trabajar(s, clave)
                Result.success()
            } catch (e: Exception) {
                resolver(e)
            }
        }
    }

    private fun resolver(e: Exception): Result {
        if (isStopped || e is InterruptedException) return Result.retry()
        return when (e) {
            is FallaIa.ClaveInvalida, is FallaIa.Rara, is FallaIa.Bloqueado, is FallaIa.MuyLargo,
            is Importador.SinAudio, is MuyPesado -> fallar(e.message!!)
            is FallaIa.Cupo, is FallaIa.Ocupado -> esperar(e.message!!)
            is IOException -> esperar("Sin conexión. Sigo solo cuando vuelva internet.")
            else -> fallar("No pude procesar esto: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun esperar(m: String): Result {
        almacen.cambiar(id) { it.copy(estado = Estado.EN_COLA, aviso = m) }
        return Result.retry()
    }

    private fun fallar(m: String): Result {
        almacen.cambiar(id) { it.copy(estado = Estado.ERROR, aviso = m) }
        avisar(m, "Tocá para ver qué pasó")
        return Result.success()
    }

    private class MuyPesado : Exception("El archivo es demasiado pesado. Probá con uno de menos de 14 MB.")

    private fun trabajar(s: Sesion, clave: String) {
        val ia = Gemini(BuildConfig.GEMINI_BASE, clave)
        try {
            val m = ia.modelos()
            app.ajustes.modelosBuenos = m.buenos
            app.ajustes.modelosLivianos = m.livianos
        } catch (e: FallaIa.ClaveInvalida) {
            throw e
        } catch (_: FallaIa) {
            // se usan los últimos conocidos
        }
        val p = Procesador(ia, app.ajustes.modelosBuenos, app.ajustes.modelosLivianos)
        val carpeta = almacen.carpeta(id)
        var texto = ""
        var archivos = emptyList<Archivo>()
        var dur = 0
        var t = emptyList<app.algrano.datos.Segmento>()

        if (s.tieneAudio) {
            val audio = almacen.audio(id)
            val original = s.adjuntos.firstOrNull()?.let { File(carpeta, it.archivo) }
            if (original != null && original.exists()) {
                almacen.cambiar(id) { it.copy(estado = Estado.PREPARANDO, aviso = null) }
                Importador.convertir(original, audio, almacen.niveles(id)) { !isStopped }
                original.delete()
            }
            val niveles = Niveles.leer(almacen.niveles(id))
            if (!almacen.audioFinal(id).exists()) EscritorAac.armarM4a(audio, almacen.audioFinal(id))
            val ms = Adts.duracionMs(audio)
            dur = (ms / 1000).toInt()
            almacen.cambiar(id) { it.copy(duracionMs = ms, onda = Niveles.onda(niveles, 240)) }

            t = almacen.transcripcion(id).ifEmpty {
                p.transcribir(
                    audio, niveles,
                    guardada = { almacen.parte(id, it) },
                    guardar = { n, l -> almacen.guardarParte(id, n, l) },
                    avance = { n, total ->
                        if (isStopped) throw InterruptedException()
                        almacen.cambiar(id) { it.copy(estado = Estado.TRANSCRIBIENDO, parte = n + 1, partes = total, aviso = null) }
                    },
                ).also { almacen.guardarTranscripcion(id, it) }
            }
            if (t.isEmpty()) {
                almacen.cambiar(id) {
                    it.copy(estado = Estado.ERROR, aviso = "No se escucha a nadie hablando en esta grabación. El audio quedó guardado.")
                }
                return
            }
            texto = Instrucciones.comoTexto(t)
        } else {
            archivos = s.adjuntos.filter { it.mime != "text/plain" }.map { a ->
                val b = File(carpeta, a.archivo)
                if (a.mime.startsWith("image/")) Archivo("image/jpeg", achicar(b)) else Archivo(a.mime, b.readBytes())
            }
            if (archivos.sumOf { it.datos.size.toLong() } > 14L * 1024 * 1024) throw MuyPesado()
            texto = s.adjuntos.filter { it.mime == "text/plain" }.joinToString("\n\n") { File(carpeta, it.archivo).readText() }
        }

        if (isStopped) throw InterruptedException()
        almacen.cambiar(id) { it.copy(estado = Estado.ANALIZANDO, aviso = null) }
        val (a, tareas) = p.analizar(s.modo, s.creada, texto, archivos, s.marcas, dur)
        almacen.guardarAnalisis(id, a)
        almacen.cambiar(id) {
            it.copy(
                estado = Estado.LISTO, titulo = it.titulo ?: a.titulo, tareas = tareas, aviso = null,
                tramos = Procesador.tramos(t, a, tareas, s.marcas, dur),
            )
        }
        almacen.carpetaPartes(id).deleteRecursively()
        val n = tareas.size
        avisar(a.titulo, if (n == 0) "Ya podés ver el resumen" else if (n == 1) "Hay 1 cosa para hacer" else "Hay $n cosas para hacer")
    }

    private fun achicar(f: File): ByteArray {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        val grande = maxOf(o.outWidth, o.outHeight)
        val b = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply {
            inSampleSize = generateSequence(1) { it * 2 }.first { grande / (it * 2) < 1800 }
        }) ?: throw IllegalStateException("no pude abrir la imagen")
        return ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        canales(app)
        val n: Notification = NotificationCompat.Builder(app, CANAL_TRABAJO)
            .setSmallIcon(R.drawable.ic_aviso)
            .setContentTitle("Separando lo importante")
            .setContentText("Podés seguir usando el teléfono.")
            .setProgress(0, 0, true).setSilent(true).setOngoing(true).build()
        return if (Build.VERSION.SDK_INT >= 29) ForegroundInfo(2, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else ForegroundInfo(2, n)
    }

    private fun avisar(titulo: String, texto: String) {
        canales(app)
        val nm = app.getSystemService(NotificationManager::class.java)
        if (!nm.areNotificationsEnabled()) return
        val abrir = PendingIntent.getActivity(
            app, id.hashCode(),
            Intent(app, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra("sesion", id)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        nm.notify(
            id, 3,
            NotificationCompat.Builder(app, CANAL_LISTO).setSmallIcon(R.drawable.ic_aviso)
                .setContentTitle(titulo).setContentText(texto).setContentIntent(abrir).setAutoCancel(true).build(),
        )
    }

    companion object {
        private const val CANAL_TRABAJO = "trabajando"
        private const val CANAL_LISTO = "listo"
        private val turno = Mutex()

        fun encolar(ctx: Context, id: String) {
            WorkManager.getInstance(ctx).enqueueUniqueWork(
                "procesar-$id", ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<ProcesarWorker>()
                    .setInputData(workDataOf("id" to id))
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 60, TimeUnit.SECONDS)
                    .build(),
            )
        }

        fun cancelar(ctx: Context, id: String) = WorkManager.getInstance(ctx).cancelUniqueWork("procesar-$id")

        private fun canales(ctx: Context) = ctx.getSystemService(NotificationManager::class.java).createNotificationChannels(
            listOf(
                NotificationChannel(CANAL_TRABAJO, "Procesando", NotificationManager.IMPORTANCE_LOW),
                NotificationChannel(CANAL_LISTO, "Resúmenes listos", NotificationManager.IMPORTANCE_DEFAULT),
            ),
        )
    }
}
