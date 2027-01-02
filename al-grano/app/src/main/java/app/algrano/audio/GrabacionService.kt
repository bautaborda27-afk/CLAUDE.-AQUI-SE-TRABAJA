package app.algrano.audio

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioRecordingConfiguration
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.PowerManager
import android.os.Process
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import app.algrano.App
import app.algrano.MainActivity
import app.algrano.R
import app.algrano.datos.Estado
import app.algrano.datos.Modo
import app.algrano.datos.Origen
import app.algrano.ia.ProcesarWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Lo que la pantalla necesita saber mientras se graba. */
data class EnCurso(
    val id: String,
    val modo: Modo,
    val ms: Long = 0,
    val pausada: Boolean = false,
    val niveles: List<Float> = emptyList(),
    val marcas: Int = 0,
    /** El micrófono está tomado por una llamada o bloqueado: no entra sonido. */
    val sinSonido: Boolean = false,
)

/**
 * Graba en primer plano con el procesador despierto, así sigue aunque se apague la pantalla,
 * se cambie de app o se bloquee el teléfono.
 */
class GrabacionService : Service() {
    private val almacen get() = (application as App).almacen
    private var hilo: Thread? = null
    private var despierto: PowerManager.WakeLock? = null
    @Volatile private var terminar = false
    @Volatile private var pausada = false
    @Volatile private var silenciada = false
    private val marcas = java.util.concurrent.CopyOnWriteArrayList<Int>()

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        when (i?.action) {
            INICIAR -> if (hilo == null) iniciar(Modo.valueOf(i.getStringExtra("modo") ?: Modo.REUNION.name))
            PAUSAR -> ponerPausa(!pausada)
            MARCAR -> marcar()
            TERMINAR -> terminar = true
        }
        if (hilo == null) stopSelf()
        // Android no deja volver a abrir el micrófono desde el fondo, así que no sirve reiniciar
        // solo: si el sistema mata el servicio, la app rescata lo grabado al abrirse.
        return START_NOT_STICKY
    }

    private fun iniciar(modo: Modo) {
        canal(this)
        val ahora = EnCurso(id = "", modo = modo)
        try {
            ServiceCompat.startForeground(
                this, AVISO, notificacion(ahora),
                if (Build.VERSION.SDK_INT >= 30) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0,
            )
        } catch (_: Exception) {
            _error.value = "Android no dejó abrir el micrófono. Revisá el permiso y probá de nuevo."
            return
        }
        val s = almacen.nueva(modo, Origen.GRABACION, Estado.GRABANDO)
        _enCurso.value = ahora.copy(id = s.id)
        despierto = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "algrano:grabando")
            .apply { @SuppressLint("WakelockTimeout") acquire() }
        hilo = Thread({ grabar(s.id) }, "grabando").apply { start() }
    }

    @SuppressLint("MissingPermission")
    private fun abrirMicrofono(): AudioRecord? {
        val minimo = AudioRecord.getMinBufferSize(Adts.HZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        return try {
            // 8 segundos de colchón: si el teléfono se traba un rato, no se pierde nada.
            val r = AudioRecord(
                MediaRecorder.AudioSource.MIC, Adts.HZ, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, maxOf(minimo, Adts.HZ * 2 * 8),
            )
            if (r.state != AudioRecord.STATE_INITIALIZED) { r.release(); return null }
            r.startRecording()
            r
        } catch (_: Exception) {
            null
        }
    }

    private fun grabar(id: String) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val audioManager = getSystemService(AudioManager::class.java)
        var mic = abrirMicrofono()
        var sesionAudio = mic?.audioSessionId ?: 0
        val escucha = object : AudioManager.AudioRecordingCallback() {
            override fun onRecordingConfigChanged(c: MutableList<AudioRecordingConfiguration>) {
                if (Build.VERSION.SDK_INT >= 29) {
                    silenciada = c.any { it.clientAudioSessionId == sesionAudio && it.isClientSilenced }
                }
            }
        }
        audioManager.registerAudioRecordingCallback(escucha, Handler(mainLooper))

        var error: String? = null
        var duracion = 0L
        try {
            if (mic == null) throw IllegalStateException("No pude abrir el micrófono. Puede que otra app lo esté usando.")
            EscritorAac(almacen.audio(id), almacen.niveles(id)).use { esc ->
                val pcm = ShortArray(Adts.HZ / 10)
                val ultimos = ArrayDeque<Float>()
                var vuelta = 0
                var fallas = 0
                var mudo = 0
                while (!terminar) {
                    if (pausada) {
                        mic?.let { it.stop(); it.release() }
                        mic = null
                        emitir { it.copy(pausada = true, sinSonido = false) }
                        while (pausada && !terminar) Thread.sleep(60)
                        if (terminar) break
                        mic = abrirMicrofono()
                        sesionAudio = mic?.audioSessionId ?: 0
                        emitir { it.copy(pausada = false) }
                    }
                    val n = mic?.read(pcm, 0, pcm.size) ?: -1
                    if (n <= 0) {
                        // El micrófono se cayó (pasa al conectar auriculares o con otra app): reabrir.
                        if (++fallas > 120) throw IllegalStateException("El micrófono dejó de responder.")
                        mic?.release()
                        Thread.sleep(500)
                        mic = abrirMicrofono()
                        sesionAudio = mic?.audioSessionId ?: 0
                        if (fallas > 2) emitir { it.copy(sinSonido = true) }
                        continue
                    }
                    fallas = 0
                    esc.escribir(pcm, n)
                    duracion = esc.duracionMs
                    mudo = if (esc.nada) mudo + 1 else 0
                    ultimos.addLast(esc.nivel)
                    while (ultimos.size > BARRAS) ultimos.removeFirst()
                    val sinSonido = silenciada || mudo > 50
                    emitir { it.copy(ms = duracion, niveles = ultimos.toList(), marcas = marcas.size, sinSonido = sinSonido) }
                    // Cada 30 s: guardar duración y cuidar que no se llene el teléfono.
                    if (++vuelta % 300 == 0) {
                        almacen.cambiar(id) { s -> s.copy(duracionMs = duracion, marcas = marcas.toList()) }
                        if (filesDir.usableSpace < 40L * 1024 * 1024) {
                            error = "Corté la grabación porque el teléfono se quedó sin espacio."
                            break
                        }
                    }
                }
            }
        } catch (e: Exception) {
            error = e.message ?: "La grabación se cortó."
        } finally {
            mic?.release()
            audioManager.unregisterAudioRecordingCallback(escucha)
        }
        cerrar(id, duracion, error)
    }

    private fun cerrar(id: String, duracion: Long, error: String?) {
        val sirve = duracion >= 1000
        if (sirve) {
            almacen.cambiar(id) {
                it.copy(estado = Estado.EN_COLA, duracionMs = duracion, marcas = marcas.toList(), aviso = error,
                    onda = Niveles.onda(Niveles.leer(almacen.niveles(id)), 240))
            }
        } else {
            almacen.borrar(id)
        }
        // En el hilo principal, para que no se cruce con una grabación nueva que arranque justo ahora.
        Handler(mainLooper).post {
            if (sirve) _terminada.value = id else if (error != null) _error.value = error
            _enCurso.value = null
            // Antes de soltar el primer plano: así Android deja que el procesamiento también lo use.
            if (sirve) ProcesarWorker.encolar(this, id)
            ProcesarWorker.encolarPendientes(this)
            hilo = null
            terminar = false
            pausada = false
            marcas.clear()
            soltar()
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun soltar() {
        despierto?.let { if (it.isHeld) it.release() }
        despierto = null
    }

    private fun ponerPausa(v: Boolean) {
        if (hilo == null) return
        pausada = v
        emitir { it.copy(pausada = v) }
        avisar()
    }

    private fun marcar() {
        val e = _enCurso.value ?: return
        marcas += (e.ms / 1000).toInt()
        emitir { it.copy(marcas = marcas.size) }
    }

    private var ultimoAviso = false to false
    private fun emitir(f: (EnCurso) -> EnCurso) {
        val e = _enCurso.value ?: return
        val n = f(e)
        _enCurso.value = n
        if (ultimoAviso != (n.pausada to n.sinSonido)) {
            ultimoAviso = n.pausada to n.sinSonido
            avisar()
        }
    }

    private fun avisar() {
        val e = _enCurso.value ?: return
        getSystemService(NotificationManager::class.java).notify(AVISO, notificacion(e))
    }

    private fun notificacion(e: EnCurso): Notification {
        val abrir = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val titulo = when {
            e.sinSonido -> "No me llega sonido"
            e.pausada -> "En pausa"
            else -> "Grabando ${e.modo.nombre.lowercase()}"
        }
        val texto = when {
            e.sinSonido -> "Hay una llamada o el micrófono está bloqueado. Sigo apenas se libere."
            e.pausada -> "Tocá Seguir cuando quieras."
            else -> "Podés apagar la pantalla."
        }
        return NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(R.drawable.ic_aviso)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setContentIntent(abrir)
            .setOngoing(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setUsesChronometer(!e.pausada)
            .setShowWhen(!e.pausada)
            .setWhen(System.currentTimeMillis() - e.ms)
            .addAction(0, if (e.pausada) "Seguir" else "Pausar", orden(PAUSAR))
            .addAction(0, "Marcar", orden(MARCAR))
            .addAction(0, "Terminar", orden(TERMINAR))
            .build()
    }

    private fun orden(accion: String) = PendingIntent.getService(
        this, accion.hashCode(), Intent(this, GrabacionService::class.java).setAction(accion),
        PendingIntent.FLAG_IMMUTABLE,
    )

    override fun onDestroy() {
        terminar = true
        hilo?.join(3000)
        soltar()
        super.onDestroy()
    }

    companion object {
        private const val CANAL = "grabando"
        private const val AVISO = 1
        const val BARRAS = 48
        const val INICIAR = "iniciar"
        const val PAUSAR = "pausar"
        const val MARCAR = "marcar"
        const val TERMINAR = "terminar"

        private val _enCurso = MutableStateFlow<EnCurso?>(null)
        val enCurso: StateFlow<EnCurso?> = _enCurso
        private val _terminada = MutableStateFlow<String?>(null)
        /** Última grabación cerrada, para que la pantalla salte a verla. */
        val terminada: StateFlow<String?> = _terminada
        private val _error = MutableStateFlow<String?>(null)
        val error: StateFlow<String?> = _error

        fun vista() { _terminada.value = null }
        fun errorVisto() { _error.value = null }

        /** Siempre se llama con la app a la vista y el permiso de micrófono ya dado. */
        fun iniciar(ctx: Context, modo: Modo) {
            ctx.startService(Intent(ctx, GrabacionService::class.java).setAction(INICIAR).putExtra("modo", modo.name))
        }

        fun ordenar(ctx: Context, accion: String) {
            if (_enCurso.value != null) ctx.startService(Intent(ctx, GrabacionService::class.java).setAction(accion))
        }

        private fun canal(ctx: Context) = ctx.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(
                NotificationChannel(CANAL, "Grabación en curso", NotificationManager.IMPORTANCE_LOW).apply {
                    setShowBadge(false)
                },
            )
    }
}
