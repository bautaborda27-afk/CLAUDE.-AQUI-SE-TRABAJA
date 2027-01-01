package app.algrano

import android.app.Application
import app.algrano.datos.Ajustes
import app.algrano.datos.Almacen
import app.algrano.datos.Estado
import app.algrano.ia.ProcesarWorker
import kotlin.concurrent.thread

class App : Application() {
    val almacen by lazy { Almacen(this) }
    val ajustes by lazy { Ajustes(this) }

    override fun onCreate() {
        super.onCreate()
        // Si el proceso arranca de cero, ninguna grabación puede seguir viva: lo que quedó a medias se rescata.
        val colgadas = almacen.sesiones.value.filter { it.estado == Estado.GRABANDO }
        if (colgadas.isNotEmpty()) thread { almacen.rescatar(colgadas).forEach { ProcesarWorker.encolar(this, it) } }
    }
}
