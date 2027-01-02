package app.algrano

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import app.algrano.audio.EnCurso
import app.algrano.datos.Almacen
import app.algrano.datos.Analisis
import app.algrano.datos.Concepto
import app.algrano.datos.Estado
import app.algrano.datos.Grano
import app.algrano.datos.Modo
import app.algrano.datos.Nodo
import app.algrano.datos.Origen
import app.algrano.datos.Pregunta
import app.algrano.datos.Punto
import app.algrano.datos.Segmento
import app.algrano.datos.Sesion
import app.algrano.datos.Tarea
import app.algrano.datos.Tema
import app.algrano.datos.Tramo
import app.algrano.exportar.Compartir
import app.algrano.exportar.Formato
import app.algrano.ia.EstadoIa
import app.algrano.ia.FaseIa
import app.algrano.ia.Motores
import app.algrano.ui.PantallaAjustes
import app.algrano.ui.PantallaIa
import app.algrano.ui.PantallaDetalle
import app.algrano.ui.PantallaGrabando
import app.algrano.ui.PantallaInicio
import app.algrano.ui.Tema
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

/** Dibuja cada pantalla con datos de ejemplo en build/capturas, para mirar el diseño sin un teléfono. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "es-rAR-w392dp-h850dp-xhdpi", application = Application::class)
class Capturas {
    @get:Rule val r = createComposeRule()

    private fun foto(n: String, oscuro: Boolean = false, ui: @Composable () -> Unit) {
        r.setContent { Tema(oscuro, ui) }
        r.waitForIdle()
        r.onRoot().captureRoboImage("build/capturas/$n.png")
    }

    private val dia = 1_798_810_000_000
    private val lista_ = EstadoIa(FaseIa.LISTA, Motores.TOTAL)
    private val onda = List(240) { i -> (60 + 175 * abs(sin(i * .7) * sin(i * .13 + 1))).toInt() }
    private val tramos = listOf(
        Tramo(0, 260, Grano.PAJA), Tramo(260, 620, Grano.NORMAL), Tramo(620, 800, Grano.IMPORTANTE), Tramo(800, 1300, Grano.NORMAL),
        Tramo(1300, 1420, Grano.IMPORTANTE), Tramo(1420, 1800, Grano.PAJA), Tramo(1800, 2300, Grano.NORMAL), Tramo(2300, 2480, Grano.IMPORTANTE), Tramo(2480, 2880, Grano.NORMAL),
    )
    private val tareas = listOf(
        Tarea("Mandar la contraoferta al dueño con los dos meses de gracia", "Ana", "sábado 2 de enero", true, 640),
        Tarea("Pasar el plano del depósito", "Lucas", "martes 5 de enero", false, 1310),
        Tarea("Preguntar quién paga la conexión trifásica", seg = 2310, hecha = true),
    )
    private val reunion = Sesion("a", dia, Modo.REUNION, Origen.GRABACION, "Alquiler del local de Sarmiento", 2_880_000, Estado.LISTO, tareas = tareas, tramos = tramos, onda = onda)
    private val mapa = Nodo("Local de Sarmiento", listOf(
        Nodo("Alquiler", listOf(Nodo("\$680.000 por mes", listOf(Nodo("Ajuste cada 4 meses"), Nodo("Por IPC"))), Nodo("Dos meses de gracia", listOf(Nodo("Para hacer la obra"))))),
        Nodo("Obra", listOf(Nodo("Plano del depósito", listOf(Nodo("Lo pasa Lucas"))), Nodo("Conexión trifásica", listOf(Nodo("Falta saber quién paga"))))),
        Nodo("Habilitación", listOf(Nodo("Trámite municipal", listOf(Nodo("Unos 40 días"), Nodo("Pedirla al firmar"))))),
        Nodo("Apertura", listOf(Nodo("En marzo", listOf(Nodo("Antes era febrero"))), Nodo("Contraoferta", listOf(Nodo("La manda Ana"))))),
    ))
    private val analisis = Analisis(
        "Alquiler del local de Sarmiento",
        "Van a avanzar con el local de Sarmiento si el dueño acepta dos meses de gracia para la obra. La apertura pasa a marzo. El alquiler pedido es de \$680.000 por mes, con ajuste cada cuatro meses por IPC.",
        listOf("Ana", "Lucas"), listOf(Punto("La apertura es en marzo, no en febrero.", 2400)),
        listOf(Punto("La habilitación municipal tarda unos 40 días. Hay que pedirla apenas se firme.", 1340), Punto("Sin los dos meses de gracia la obra no cierra con el presupuesto.", 760)),
        listOf(Punto("Quién paga la conexión trifásica: el dueño o ellos.", 2310)),
        listOf(Tema("Condiciones del alquiler", "El dueño pide \$680.000 por mes con ajuste por IPC.", listOf("Ajuste cada cuatro meses", "Dos meses de gracia"), 620)),
        listOf(Concepto("Período de gracia", "Meses iniciales en los que no se paga el alquiler.")),
        descartado = listOf("Charla sobre el gol del domingo", "Qué empanadas pedir"), mapa = mapa,
    )
    private val clase = analisis.copy(
        titulo = "La fotosíntesis", resumen = "La fotosíntesis transforma luz en energía química. Primero la luz carga ATP y NADPH; después el ciclo de Calvin usa esa energía para armar azúcares.",
        repaso = listOf(Pregunta("¿Dónde ocurre la etapa luminosa?", "En los tilacoides."), Pregunta("¿Qué produce el ciclo de Calvin?", "Azúcares, a partir de dióxido de carbono, ATP y NADPH."), Pregunta("¿De dónde sale el oxígeno que libera la planta?", "Del agua.")),
    )
    private val charla = listOf(
        Segmento(0, "Lucas", "Che, ¿viste el golazo del domingo?", true), Segmento(8, "Ana", "Callate que vos ni jugás.", true),
        Segmento(620, "Ana", "Bueno, a ver. El dueño del local de Sarmiento nos pide seiscientos ochenta mil por mes, con ajuste cada cuatro meses por IPC."),
        Segmento(660, "Lucas", "Yo cierro si nos deja dos meses de gracia para la obra."), Segmento(690, "Lucas", "Si no, no llegamos."),
        Segmento(1430, "Lucas", "¿Pedimos empanadas?", true), Segmento(2310, "Ana", "Pará, una cosa más: ¿quién paga la conexión trifásica?"),
    )
    private val lista = listOf(
        reunion.copy(id = "n", creada = dia + 9_000_000, titulo = null, estado = Estado.TRANSCRIBIENDO, parte = 2, partes = 5, tramos = emptyList(), tareas = emptyList(), duracionMs = 2_940_000),
        reunion, Sesion("c", dia - 90_000_000, Modo.CLASE, Origen.GRABACION, "La fotosíntesis y sus dos etapas", 5_400_000, Estado.LISTO, onda = onda.reversed(), tramos = tramos.map { it.copy(ini = it.ini * 2, fin = it.fin * 2) }),
        Sesion("d", dia - 300_000_000, Modo.CLASE, Origen.DOCUMENTO, "Causas de la Revolución de Mayo", 0, Estado.LISTO, tareas = listOf(Tarea("Entregar el trabajo práctico", fecha = "lunes 11 de enero"))),
    )

    @Composable private fun inicio(l: List<Sesion>, ia: EstadoIa) = PantallaInicio(l, null, ia, Modo.REUNION, {}, {}, {}, { _, _ -> }, {}, {}, {})
    @Composable private fun detalle(s: Sesion, a: Analisis, solapa: Int) =
        PantallaDetalle(s, Contenido(a, charla), File("no"), {}, {}, {}, {}, {}, {}, {}, {}, solapa)

    @Test fun inicioClaro() = foto("inicio") { inicio(lista, lista_) }
    @Test fun inicioOscuro() = foto("inicio_oscuro", true) { inicio(lista, lista_) }
    @Test fun inicioVacio() = foto("vacio") { inicio(emptyList(), EstadoIa(FaseIa.BAJANDO, Motores.TOTAL / 3)) }
    @Test fun grabando() = foto("grabando") {
        PantallaGrabando(EnCurso("x", Modo.REUNION, 754_000, niveles = List(48) { i -> (.25 + .7 * abs(sin(i * .8) * sin(i * .21 + .6))).toFloat() }), {}, {})
    }
    @Test fun resumen() = foto("resumen") { detalle(reunion, analisis, 0) }
    @Test fun resumenOscuro() = foto("resumen_oscuro", true) { detalle(reunion, analisis, 0) }
    @Test fun repaso() = foto("repaso") { detalle(reunion.copy(titulo = "La fotosíntesis", modo = Modo.CLASE, tareas = emptyList()), clase, 1) }
    @Test fun mapaMental() = foto("mapa") { detalle(reunion, analisis, 2) }
    @Test fun todoLoDicho() = foto("charla") { detalle(reunion, analisis, 3) }
    @Test fun procesando() = foto("procesando") { detalle(lista[0], analisis, 0) }
    @Composable private fun ia(e: EstadoIa, falta: Long = 0, poca: Boolean = false) = PantallaIa(e, falta, poca, true, {}, {}, {}, {})
    @Test fun iaSinBajar() = foto("ia_falta") { ia(EstadoIa(FaseIa.FALTA, 0), 1_300_000_000, true) }
    @Test fun iaBajando() = foto("ia_bajando") { ia(EstadoIa(FaseIa.BAJANDO, Motores.TOTAL * 2 / 5)) }
    @Test fun iaLista() = foto("ia_lista", true) { ia(lista_) }
    @Test fun ajustes() = foto("ajustes") { PantallaAjustes(lista_, false, {}, {}, {}) }

    @Test fun ponerleNombreAAlguien() {
        val al = Almacen(ApplicationProvider.getApplicationContext())
        al.guardar(reunion.copy(tareas = listOf(Tarea("Mandarle el plano a Persona 1", "Persona 2"))))
        al.guardarAnalisis("a", analisis.copy(resumen = "Persona 1 y Persona 12 hablaron."))
        al.guardarTranscripcion("a", listOf(Segmento(0, "Persona 1", "Hola"), Segmento(3, "Persona 12", "Buenas")))
        al.nombrar("a", "Persona 1", "Nico \$ Gómez")
        assertEquals("Mandarle el plano a Nico \$ Gómez", al.sesion("a")!!.tareas[0].texto)
        assertEquals("Nico \$ Gómez y Persona 12 hablaron.", al.analisis("a")!!.resumen)
        assertEquals(listOf("Nico \$ Gómez", "Persona 12"), al.transcripcion("a").map { it.quien })
    }

    @Test fun exportados() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val al = Almacen(ctx)
        al.guardar(reunion); al.guardarAnalisis("a", analisis); al.guardarTranscripcion("a", charla)
        val c = Compartir(ctx, al)
        File("build/capturas").mkdirs()
        listOf(Formato.DOCUMENTO_IA, Formato.MAPA).forEach { f ->
            val a = c.generar("a", f)!!
            assertTrue(a.length() > 500)
            a.copyTo(File("build/capturas/exportado.${a.extension}"), true)
        }
    }
}
