package app.algrano

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

/** Las notificaciones de lo que pasa en segundo plano. La de grabar la maneja GrabacionService. */
class Avisos(private val ctx: Context) {
    private val nm = ctx.getSystemService(NotificationManager::class.java).apply {
        createNotificationChannels(
            listOf(
                NotificationChannel(TRABAJO, "Procesando", NotificationManager.IMPORTANCE_LOW),
                NotificationChannel(LISTO, "Resúmenes listos", NotificationManager.IMPORTANCE_DEFAULT),
            ),
        )
    }

    private fun abrir(sesion: String?) = PendingIntent.getActivity(
        ctx, sesion.hashCode(),
        Intent(ctx, MainActivity::class.java).setAction(if (sesion == null) Intent.ACTION_MAIN else Intent.ACTION_VIEW)
            .putExtra("sesion", sesion).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun base(canal: String) = NotificationCompat.Builder(ctx, canal).setSmallIcon(R.drawable.ic_aviso)

    fun procesando(): Notification = base(TRABAJO).setContentTitle("Separando lo importante")
        .setContentText("Todo adentro del teléfono. Podés seguir usándolo.").setContentIntent(abrir(null))
        .setProgress(0, 0, true).setSilent(true).setOngoing(true).build()

    fun avisoBajando(avance: Float): Notification = base(TRABAJO).setContentTitle("Bajando la IA")
        .setContentText("${(avance * 100).toInt()}%").setContentIntent(abrir(null))
        .setProgress(1000, (avance * 1000).toInt(), false).setSilent(true).setOngoing(true).build()

    fun bajando(n: Int, avance: Float) { if (nm.areNotificationsEnabled()) nm.notify(n, avisoBajando(avance)) }

    fun listaLaIa() = mostrar("ia", "La IA ya está en tu teléfono", "Desde ahora funciona sin internet", null)

    fun sobre(sesion: String, titulo: String, texto: String) = mostrar(sesion, titulo, texto, sesion)

    private fun mostrar(etiqueta: String, titulo: String, texto: String, sesion: String?) {
        if (!nm.areNotificationsEnabled()) return
        nm.notify(etiqueta, 3, base(LISTO).setContentTitle(titulo).setContentText(texto).setContentIntent(abrir(sesion)).setAutoCancel(true).build())
    }

    private companion object {
        const val TRABAJO = "trabajando"
        const val LISTO = "listo"
    }
}
