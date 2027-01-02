package app.algrano.ia

import android.content.Context
import android.content.pm.ServiceInfo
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
import app.algrano.App
import app.algrano.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Baja la IA en segundo plano. Es lo único para lo que la app usa internet. */
class BajarWorker(ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    private val app = ctx.applicationContext as App
    private val motores = app.motores

    // De a uno: al cambiar la opción de Wi-Fi el nuevo arranca antes de que el viejo suelte el archivo.
    override suspend fun doWork(): Result = turno.withLock { bajar() }

    private suspend fun bajar(): Result {
        if (motores.lista) return Result.success()
        try { setForeground(getForegroundInfo()) } catch (_: Exception) { }
        return withContext(Dispatchers.IO) {
            try {
                bajarTodo()
                motores.cambiar(FaseIa.LISTA)
                app.avisos.listaLaIa()
                ProcesarWorker.encolarPendientes(app)
                Result.success()
            } catch (_: Cortado) {
                // Lo frenó Android (se fue el Wi-Fi) o el usuario. Si fue Android, vuelve solo.
                motores.cambiar(FaseIa.ESPERANDO, aviso = if (motores.pausada) null else ESPERA)
                Result.retry()
            } catch (e: IOException) {
                if (motores.lugarQueFalta() > 0 && "ENOSPC" in e.message.orEmpty()) {
                    motores.cambiar(FaseIa.FALTA, aviso = "Se llenó la memoria del teléfono. Hacé lugar y seguí desde donde quedó.")
                    Result.success()
                } else {
                    motores.cambiar(FaseIa.ESPERANDO, aviso = if (e is Bajador.Rota) e.message else ESPERA)
                    Result.retry()
                }
            }
        }
    }

    private fun bajarTodo() {
        val b = Bajador()
        fun seguir() { if (isStopped) throw Cortado() }
        for (p in Motores.PIEZAS) {
            if (motores.esta(p)) continue
            val parcial = motores.parcial(p)
            val antes = motores.bajado() - parcial.length().coerceAtMost(p.bytes)
            var ultimo = 0L
            b.bajar(p.url, parcial, p.bytes, ::seguir) { n ->
                val ahora = System.nanoTime()
                if (ahora - ultimo > 400_000_000 || n == p.bytes) {
                    ultimo = ahora
                    motores.cambiar(FaseIa.BAJANDO, antes + n)
                    app.avisos.bajando(AVISO, motores.estado.value.avance)
                }
            }
            motores.cambiar(FaseIa.REVISANDO, antes + p.bytes)
            if (!b.igual(parcial, p.sha256, ::seguir)) { parcial.delete(); throw Bajador.Rota() }
            if (!parcial.renameTo(motores.archivo(p))) throw IOException("No pude guardar ${p.archivo}")
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val n = app.avisos.avisoBajando(motores.estado.value.avance)
        return if (Build.VERSION.SDK_INT >= 29) ForegroundInfo(AVISO, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else ForegroundInfo(AVISO, n)
    }

    companion object {
        private val turno = Mutex()
        private const val AVISO = 4
        private const val TRABAJO = "bajar-ia"
        private const val ESPERA = "Esperando conexión. Sigue sola desde donde quedó."

        fun empezar(ctx: Context, soloWifi: Boolean) {
            val m = (ctx.applicationContext as App).motores
            if (m.lista) return
            m.pausada = false
            m.cambiar(FaseIa.ESPERANDO, aviso = if (soloWifi) "Esperando una red Wi-Fi." else "Esperando conexión.")
            WorkManager.getInstance(ctx).enqueueUniqueWork(
                TRABAJO, ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<BajarWorker>()
                    .setConstraints(Constraints(if (soloWifi) NetworkType.UNMETERED else NetworkType.CONNECTED))
                    .setBackoffCriteria(BackoffPolicy.LINEAR, 15, TimeUnit.SECONDS).build(),
            )
        }

        fun pausar(ctx: Context) {
            WorkManager.getInstance(ctx).cancelUniqueWork(TRABAJO)
            (ctx.applicationContext as App).motores.apply { pausada = true; cambiar(FaseIa.FALTA) }
        }
    }
}
