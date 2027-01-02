package app.algrano

import app.algrano.audio.Niveles
import app.algrano.datos.Grano
import app.algrano.datos.Modo
import app.algrano.datos.Origen
import app.algrano.datos.Punto
import app.algrano.datos.Segmento
import app.algrano.datos.Sesion
import app.algrano.datos.Tarea
import app.algrano.datos.json
import app.algrano.exportar.DocumentoIa
import app.algrano.exportar.Fuente
import app.algrano.ia.Bajador
import app.algrano.ia.Charla
import app.algrano.ia.Cortado
import app.algrano.ia.Cuaderno
import app.algrano.ia.Fechas
import app.algrano.ia.Forma
import app.algrano.ia.Frase
import app.algrano.ia.Instrucciones
import app.algrano.ia.Mente
import app.algrano.ia.NTareas
import app.algrano.ia.NTemas
import app.algrano.ia.Oido
import app.algrano.ia.OidoLocal
import app.algrano.ia.Procesador
import app.algrano.ia.Repetidos
import app.algrano.ia.Voces
import kotlinx.serialization.KSerializer
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okio.Buffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Calendar
import kotlin.random.Random

/** Un cuaderno en memoria. */
class CuadernoDePrueba(val hojas: MutableMap<String, String> = mutableMapOf()) : Cuaderno {
    override fun <T> leer(hoja: String, s: KSerializer<T>): T? = hojas[hoja]?.let { json.decodeFromString(s, it) }
    override fun <T> anotar(hoja: String, s: KSerializer<T>, v: T) { hojas[hoja] = json.encodeToString(s, v) }
}

class PruebasIa {
    private val c = CuadernoDePrueba()

    /** Dice lo que le digan, según qué se le pregunta. Anota todo lo que le preguntaron. */
    private class MenteDePrueba(val falla: String? = null, val responder: (String) -> String = { DICHO[it].orEmpty() }) : Mente {
        val pedidos = mutableListOf<String>()
        var charlas = 0
        var cerrada = false
        override fun charla(sistema: String): Charla {
            charlas++
            return object : Charla {
                override fun preguntar(texto: String, forma: Forma, maximo: Int, foto: File?): String {
                    pedidos += texto
                    val q = when {
                        "¿Qué quedó en hacer" in texto || "¿Qué tienen que hacer" in texto -> "tareas"
                        "\"decisiones\"" in texto || "\"conceptos\"" in texto -> "puntos"
                        "Separá todo el contenido" in texto -> "temas"
                        "Para terminar" in texto -> "cierre"
                        "PENDIENTE" in texto -> "revision"
                        else -> "jodas"
                    }
                    if (q == falla) throw Cortado()
                    return responder(q)
                }
                override fun close() {}
            }
        }
        override fun close() { cerrada = true }
    }

    private val t = listOf(
        Segmento(0, "Persona 1", "¿Vieron qué golazo el del domingo?"), Segmento(20, "Persona 1", "Mandame el plano del depósito antes del viernes."),
        Segmento(30, "Persona 2", "Dale, te lo mando el viernes."), Segmento(40, "Persona 2", "Cerramos en quinientos mil por mes."), Segmento(50, "Persona 1", "Jaja, qué caradura que sos."),
    )
    private val sabado = Calendar.getInstance().apply { set(2027, Calendar.JANUARY, 2, 15, 0) }.timeInMillis
    private fun analizar(m: Mente, l: List<Segmento> = t, modo: Modo = Modo.REUNION, documento: Boolean = false, marcas: List<Int> = emptyList()) =
        Procesador(c).analizar({ m }, modo, sabado, l, marcas, documento) { _, _ -> }

    @Test fun `de la charla a lo importante`() {
        val m = MenteDePrueba()
        val r = analizar(m)
        assertEquals("Presupuesto del local", r.analisis.titulo)
        assertEquals(1, r.tareas.size)
        assertEquals("Mandar el plano del depósito a Ana", r.tareas[0].texto)
        assertEquals("el que la acepta es el que la hace", "Persona 2", r.tareas[0].responsable)
        assertEquals("el viernes (8/1)", r.tareas[0].fecha)
        assertEquals(20, r.tareas[0].seg)
        assertEquals("la tarea no se repite como aviso", listOf("El alquiler es de 500 mil"), r.analisis.tenerEnCuenta.map { it.texto })
        assertEquals("un renglón que no existe no se cita", null, r.analisis.decisiones[0].seg)
        assertEquals(listOf(true, false, false, false, true), r.charla.map { it.joda })
        assertTrue(m.cerrada)
        assertEquals("todo en una sola charla", 1, m.charlas)
        assertTrue("2. Persona 1: Mandame el plano" in m.pedidos[0])
        assertTrue("solo duda de los renglones que no citó", m.pedidos.last().trim().endsWith("Renglones: 1, 5."))

        val tira = Procesador.tramos(r.charla, r.analisis, r.tareas, emptyList(), 60)
        assertEquals(listOf(Grano.PAJA, Grano.IMPORTANTE, Grano.NORMAL, Grano.IMPORTANTE, Grano.PAJA), tira.map { it.grano })
        assertEquals(60, tira.last().fin)

        val s = Sesion("1", sabado, Modo.REUNION, Origen.GRABACION, r.analisis.titulo, 60_000, tareas = r.tareas)
        val md = DocumentoIa.crear(listOf(Fuente(s, r.analisis, r.charla)))
        assertTrue("# Presupuesto del local" in md)
        assertTrue(md, "- [ ] Mandar el plano del depósito a Ana (responsable: Persona 2; fecha: el viernes (8/1)) [00:20]" in md)
        assertTrue("[00:40] Persona 2: Cerramos" in md)
        assertFalse("la joda no va al documento", "golazo" in md)
        val dos = DocumentoIa.crear(List(2) { Fuente(Sesion("$it", 0, Modo.CLASE, Origen.TEXTO, "F$it"), r.analisis, emptyList()) })
        assertTrue("## Fuente 2: F1" in dos && "### Resumen" in dos)
    }

    @Test fun `si se corta sigue desde la pregunta que faltaba`() {
        assertThrows(Cortado::class.java) { analizar(MenteDePrueba(falla = "temas")) }
        val m = MenteDePrueba()
        assertEquals(1, analizar(m).tareas.size)
        assertEquals("temas, cierre y jodas", 3, m.pedidos.size)
        assertTrue("vuelve a leer la charla", "1. Persona 1: ¿Vieron" in m.pedidos[0])
        // Y si ya estaba todo, ni abre la IA.
        val n = MenteDePrueba()
        analizar(n)
        assertEquals(0, n.charlas)
    }

    @Test fun `una charla larga va por bloques y el cierre sale de las notas`() {
        val larga = List(300) { Segmento(it * 10, "Persona ${it % 2 + 1}", "Renglón $it con bastante texto para que la charla sea larga de verdad y no entre.") }
        val m = MenteDePrueba()
        val r = analizar(m, larga)
        val b = Procesador.bloques(larga)
        assertTrue("${b.size}", b.size in 3..5)
        assertEquals(larga.indices.toList(), b.flatten())
        assertEquals(b.size + 1, m.charlas)
        assertTrue(m.pedidos.last().startsWith("1. Precio: Hablaron de plata."))
        assertEquals("los temas de cada bloque apuntan a su lugar", b.map { larga[it.first + 3].ini }, r.analisis.temas.map { it.seg })
    }

    @Test fun `un documento no tiene personas ni horas ni jodas`() {
        val m = MenteDePrueba()
        val r = analizar(m, Procesador.renglones("Causas de la Revolución\n\nLa caída de la Junta\nde Sevilla fue la señal.\nEl 25 de mayo asumió la Primera Junta."), Modo.CLASE, documento = true)
        assertEquals(5, m.pedidos.size)
        assertTrue(m.pedidos[0], "2. La caída de la Junta de Sevilla fue la señal.\n3. El 25" in m.pedidos[0])
        assertTrue(r.tareas.all { it.seg == null } && r.analisis.participantes.isEmpty())
    }

    @Test fun `lo marcado se le avisa a la IA`() {
        val m = MenteDePrueba()
        analizar(m, marcas = listOf(41))
        assertTrue(m.pedidos[2], "marcó como importantes los renglones 1, 2, 3, 4:" in m.pedidos[2])
    }

    @Test fun `si la IA contesta cualquier cosa igual queda algo usable`() {
        val r = analizar(MenteDePrueba { "no sé" })
        assertEquals("Sin título", r.analisis.titulo)
        assertEquals(5, r.charla.size)
    }

    @Test fun `una respuesta cortada se aprovecha hasta donde llego`() {
        val x = """{"tareas":[{"renglon":1,"quien":"Ana","que":"Pagar {algo} \"ya\"","cuando":""},{"renglon":2,"quien":"Lu"""
        assertEquals(listOf("Pagar {algo} \"ya\""), Procesador.leer(x, NTareas.serializer())!!.tareas.map { it.que })
        val y = """{"temas":[{"renglon":1,"titulo":"A","explicacion":"b","puntos":["c","d"]"""
        assertEquals(listOf("c", "d"), Procesador.leer(y, NTemas.serializer())!!.temas[0].puntos)
        assertNull(Procesador.leer("""{"tareas":[{"renglon":1,"qui""", NTareas.serializer()))
    }

    @Test fun `no repite`() {
        val l = Repetidos.tareas(
            listOf(
                Tarea("Pagarle al fotógrafo los 120 mil pesos", "Persona 3", "mañana", true, 64), Tarea("Pagar al fotógrafo", "Persona 3", null, seg = 70),
                Tarea("Firmar el contrato con Andreani", "Persona 1", seg = 130), Tarea("Escribirle a Flor por la propuesta", "Persona 3", seg = 180),
            ),
        )
        assertEquals(listOf("Pagarle al fotógrafo los 120 mil pesos", "Firmar el contrato con Andreani", "Escribirle a Flor por la propuesta"), l.map { it.texto })
        assertEquals("mañana", l[0].fecha)
        val p = Repetidos.puntos(listOf(Punto("Van con Andreani"), Punto("Van con Andreani para los envíos"), Punto("Firmar contrato con Andreani"), Punto("Firmen ese contrato con Andreani", 130)), l.map { Punto(it.texto, it.seg) })
        assertEquals(listOf("Van con Andreani para los envíos"), p.map { it.texto })
    }

    @Test fun `le pone fecha a los dias`() {
        fun f(x: String) = Fechas.concretar(x, sabado)
        assertEquals("mañana (3/1)", f("mañana"))
        assertEquals("pasado mañana (4/1)", f("pasado mañana"))
        assertEquals("el miércoles a la mañana (6/1)", f("el miércoles a la mañana"))
        assertEquals("el sábado (9/1)", f("el sábado"))
        assertEquals("el martes que viene a las diez (5/1)", f("el martes que viene a las diez"))
        assertEquals("hoy a las 18:30 (2/1)", f("hoy a las 18:30"))
        listOf("lunes 15 de marzo", "el jueves catorce", "el martes veintiséis", "a la mañana", "esta semana", "el martes de la semana que viene", "todos los lunes", "antes de salir").forEach { assertEquals(it, f(it)) }
        assertTrue(Fechas.urge("mañana", sabado) && Fechas.urge("cuanto antes", sabado))
        assertFalse(Fechas.urge("el jueves", sabado) || Fechas.urge("esta semana", sabado))
    }

    private fun frase(ini: Double, x: String, voz: Int, seg: Double = 3.0) =
        Frase(ini, ini + seg, x, ByteArray(256) { if (it / 64 == voz) (40 + it % 9).toByte() else (it % 3).toByte() })

    @Test fun `separa quien habla aunque vuelva despues`() {
        val s = Voces.repartir(listOf(frase(0.0, "Hola.", 2), frase(4.0, "¿Qué tal?", 2), frase(8.0, "Bien, ¿y vos?", 0, 5.0), frase(14.0, "Arranquemos.", 2), frase(18.0, "Dale.", 1, 5.0)))
        assertEquals(listOf("Persona 1", "Persona 2", "Persona 1", "Persona 3"), s.map { it.quien })
        assertEquals("Hola. ¿Qué tal?", s[0].texto)
        assertEquals(listOf(0, 8, 14, 18), s.map { it.ini })
    }

    private class OidoDePrueba(val corta: Int = -1) : Oido {
        var veces = 0
        override fun escuchar(pcm: FloatArray): List<Frase> {
            if (veces == corta) throw Cortado()
            veces++
            return listOf(Frase(1.0, 4.0, "Pedazo.", ByteArray(256) { 20 }))
        }
        override fun close() {}
    }

    @Test fun `transcribe por partes saltea el silencio y retoma`() {
        val n = ByteArray(600 * 10) { if (it in 1000..3000) 5 else 120 } // 10 minutos, con más de tres callados
        fun pasar(o: Oido) = Procesador(c).transcribir({ o }, { a, b -> FloatArray(((b - a) * 16_000).toInt()) }, n, 600.0) { _, _ -> }
        val total = Niveles.cortes(n, 600.0).count { (a, b) -> !Niveles.callado(n, a, b) }
        assertThrows(Cortado::class.java) { pasar(OidoDePrueba(corta = 12)) }
        val resto = OidoDePrueba()
        val s = pasar(resto)
        assertTrue("no repite lo ya escuchado: ${resto.veces} de $total", resto.veces < total && resto.veces > 0)
        assertEquals(total, s.sumOf { Regex("Pedazo").findAll(it.texto).count() })
        assertTrue("nada en el silencio", s.none { it.ini in 125..280 })
        assertEquals(s.map { it.ini }.sorted(), s.map { it.ini })
    }

    @Test fun `arma oraciones con los pedacitos del modelo`() {
        val p = arrayOf(" Ho", "la", ".", " Son", " 3", ".", "500", " pe", "sos", " y", " ya")
        val x = floatArrayOf(0f, .1f, .2f, .5f, .7f, .8f, .9f, 1f, 1.1f, 3f, 3.2f)
        val o = OidoLocal.oraciones(p, x, 4.0)
        assertEquals(listOf("Hola.", "Son 3.500 pesos", "y ya"), o.map { it.texto })
        assertEquals(3.0, o[2].ini, .01)
    }

    @Test fun `baja de a pedazos y sigue si se corta`() {
        val datos = Random(1).nextBytes(900_000)
        val sha = MessageDigest.getInstance("SHA-256").digest(datos).joinToString("") { "%02x".format(it) }
        MockWebServer().use { s ->
            s.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val desde = request.headers["Range"]?.removePrefix("bytes=")?.removeSuffix("-")?.toInt() ?: 0
                    return MockResponse.Builder().code(if (desde > 0) 206 else 200).body(Buffer().write(datos, desde, datos.size - desde)).build()
                }
            }
            s.start()
            val f = File.createTempFile("parte", "").apply { deleteOnExit() }
            val url = s.url("/m").toString()
            val b = Bajador()
            assertThrows(IOException::class.java) { b.bajar(url, f, datos.size.toLong(), {}) { if (it > 300_000) throw IOException("se cortó") } }
            val iba = f.length()
            assertTrue("$iba", iba in 300_000..899_999)
            b.bajar(url, f, datos.size.toLong(), {}) {}
            s.takeRequest()
            assertEquals("bytes=$iba-", s.takeRequest().headers["Range"])
            assertArrayEquals(datos, f.readBytes())
            assertTrue(b.igual(f, sha) {})
            f.appendBytes(ByteArray(1))
            assertFalse(b.igual(f, sha) {})
        }
    }

    @Test fun `las formas piden solo lo que definen`() {
        listOf(Instrucciones.formaTareas, Instrucciones.formaTareasClase, Instrucciones.formaPuntos, Instrucciones.formaEstudio(3), Instrucciones.formaTemas, Instrucciones.formaCierre)
            .forEach { assertTrue("object" in json.parseToJsonElement(it.esquema).toString()) }
        assertTrue(Regex(Instrucciones.formaJodas(listOf(1, 5)).regex).matches("1=JODA 5=SERIO"))
    }

    private companion object {
        val DICHO = mapOf(
            "tareas" to """{"tareas":[{"renglon":2,"quien":"Persona 1","que":"mandar el plano del depósito a Ana","cuando":""},{"renglon":3,"quien":"Persona 2","que":"mandar el plano.","cuando":"el viernes"},{"renglon":5,"quien":"Persona 1","que":"ir a comer facturas","cuando":"no se especifica"}]}""",
            "puntos" to """{"decisiones":[{"renglon":77,"texto":"Cierran el alquiler del local"}],"avisos":[{"renglon":4,"texto":"El alquiler es de 500 mil"},{"renglon":3,"texto":"Mandar el plano del depósito"}],"dudas":[]}""",
            "temas" to """{"temas":[{"renglon":4,"titulo":"Precio","explicacion":"Hablaron de plata.","puntos":["500 mil por mes"]}]}""",
            "cierre" to """{"titulo":"Presupuesto del local.","resumen":"Cerraron el precio.","mapa":[{"rama":"Precio","ideas":["500 mil"]},{"rama":"Obra","ideas":["Plano"]}]}""",
            "revision" to "A=PENDIENTE B=PENDIENTE C=CHISTE",
            "jodas" to "1=JODA 5=JODA",
        )
    }
}
