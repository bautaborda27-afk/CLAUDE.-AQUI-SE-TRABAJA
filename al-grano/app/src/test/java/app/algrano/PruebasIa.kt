package app.algrano

import app.algrano.audio.Adts
import app.algrano.datos.Grano
import app.algrano.datos.Modo
import app.algrano.datos.Origen
import app.algrano.datos.Segmento
import app.algrano.datos.Sesion
import app.algrano.exportar.DocumentoIa
import app.algrano.exportar.Fuente
import app.algrano.ia.FallaIa
import app.algrano.ia.Gemini
import app.algrano.ia.Instrucciones
import app.algrano.ia.Procesador
import app.algrano.ia.segundos
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.Base64

class PruebasIa {
    private val s = MockWebServer()
    private val esperas = mutableListOf<Long>()
    private lateinit var ia: Gemini

    @Before fun abrir() { s.start(); ia = Gemini(s.url("").toString().trimEnd('/'), "k", dormir = { esperas += it }) }
    @After fun cerrar() = s.close()

    private fun va(codigo: Int, cuerpo: String) = s.enqueue(MockResponse(code = codigo, body = cuerpo))
    private fun ok(t: String, fin: String = "STOP") =
        va(200, """{"candidates":[{"content":{"parts":[{"text":"pensando","thought":true},{"text":${JsonPrimitive(t)}}]},"finishReason":"$fin"}]}""")
    private fun pedir(vararg m: String) = ia.pedir(m.toList(), "s", "t", emptyList(), Instrucciones.esquemaAnalisis, true)
    private fun camino() = s.takeRequest().url.encodedPath

    private fun audio(seg: Int) = File.createTempFile("prueba", ".aac").apply {
        deleteOnExit()
        val c = Adts.cabecera(10) + ByteArray(10)
        outputStream().buffered().use { o -> repeat(Adts.segundosACuadro(seg.toDouble())) { o.write(c) } }
    }
    private fun segs(vararg l: Triple<String, String, Boolean>) =
        """{"segmentos":[${l.joinToString(",") { """{"inicio":"${it.first}","quien":"Ana","texto":"${it.second}","joda":${it.third}}""" }}]}"""
    private fun transcribir(f: File, seg: Int, guardadas: MutableMap<Int, List<Segmento>> = mutableMapOf()) =
        Procesador(ia, listOf("bueno"), listOf("liviano")).transcribir(
            f, ByteArray(seg * 10) { 100 }, { guardadas[it] }, { n, l -> guardadas[n] = l }, { _, _ -> },
        )

    @Test fun `lee la respuesta e ignora lo que penso`() {
        ok("{\"a\":1}")
        assertEquals("1", pedir("m").jsonObject["a"]!!.jsonPrimitive.content)
        assertEquals("/v1beta/models/m:generateContent", camino())
    }

    @Test fun `sin cupo diario pasa al siguiente modelo sin esperar`() {
        va(429, """{"error":{"message":"x","details":[{"quotaId":"GenerateRequestsPerDayPerProjectPerModel-FreeTier"},{"retryDelay":"30s"}]}}""")
        ok("{}")
        pedir("a", "b")
        camino()
        assertTrue("/b:" in camino())
        assertTrue(esperas.isEmpty())
    }

    @Test fun `limite por minuto espera lo que pide y repite`() {
        va(429, """{"error":{"message":"x","details":[{"quotaId":"PerMinute"},{"retryDelay":"12.5s"}]}}""")
        ok("{}")
        pedir("a", "b")
        camino()
        assertTrue("/a:" in camino())
        assertEquals(listOf(13_000L), esperas)
    }

    @Test fun `sin cupo en ninguno avisa`() {
        repeat(2) { va(429, """{"error":{"message":"PerDay"}}""") }
        assertThrows(FallaIa.Cupo::class.java) { pedir("a", "b") }
    }

    @Test fun `clave mala corta enseguida`() {
        va(400, """{"error":{"code":400,"message":"API key not valid. Please pass a valid API key.","details":[{"reason":"API_KEY_INVALID"}]}}""")
        assertThrows(FallaIa.ClaveInvalida::class.java) { pedir("a", "b") }
        assertEquals(1, s.requestCount)
    }

    @Test fun `si el modelo no acepta una opcion se prueba sin ella`() {
        va(400, """{"error":{"message":"Thinking level is not supported"}}""")
        ok("{}")
        pedir("a")
        assertTrue("thinkingConfig" in s.takeRequest().body!!.utf8())
        assertFalse("thinkingConfig" in s.takeRequest().body!!.utf8())
    }

    @Test fun `elige flash y deja afuera los raros`() {
        val m = Gemini.elegir(listOf("gemini-3.5-flash", "gemini-3.8-flash", "gemini-flash-latest", "gemini-3.5-flash-lite", "gemini-3.8-flash-image", "gemini-3.8-flash-tts", "gemini-4-pro"))
        assertEquals(listOf("gemini-flash-latest", "gemini-3.8-flash", "gemini-3.5-flash"), m.buenos)
        assertEquals(listOf("gemini-3.5-flash-lite"), m.livianos)
    }

    @Test fun `transcribe por partes con la hora corrida`() {
        ok(segs(Triple("00:05", "hola", true), Triple("09:00", "el precio es 500", false)))
        ok(segs(Triple("00:10", "cerramos", false)))
        val t = transcribir(audio(1200), 1200)
        assertEquals(3, t.size)
        assertEquals(listOf(5, 540), t.take(2).map { it.ini })
        assertTrue("la segunda parte arranca después de la primera: ${t[2].ini}", t[2].ini in 515..615)
        val p1 = Json.parseToJsonElement(s.takeRequest().body!!.utf8()).jsonObject
        val parte = p1["contents"]!!.jsonArray[0].jsonObject["parts"]!!.jsonArray[0].jsonObject["inlineData"]!!.jsonObject
        assertEquals("audio/aac", parte["mimeType"]!!.jsonPrimitive.content)
        assertEquals(0xFF.toByte(), Base64.getDecoder().decode(parte["data"]!!.jsonPrimitive.content)[0])
        assertTrue("el precio es 500" in s.takeRequest().body!!.utf8())
    }

    @Test fun `retoma desde la parte que faltaba`() {
        ok(segs(Triple("00:10", "cerramos", false)))
        val t = transcribir(audio(1200), 1200, mutableMapOf(0 to listOf(Segmento(1, "Ana", "ya estaba"))))
        assertEquals(listOf("ya estaba", "cerramos"), t.map { it.texto })
        assertEquals(1, s.requestCount)
    }

    @Test fun `si la respuesta sale cortada parte el audio al medio`() {
        ok("{\"segmentos\":[{\"ini", "MAX_TOKENS")
        ok(segs(Triple("00:01", "uno", false)))
        ok(segs(Triple("00:01", "dos", false)))
        assertEquals(listOf(1, 201), transcribir(audio(400), 400).map { it.ini })
    }

    @Test fun `las horas del modelo nunca van para atras ni se pasan`() {
        ok(segs(Triple("01:00", "a", false), Triple("00:30", "b", false), Triple("99:00", "c", false)))
        val t = transcribir(audio(300), 300).map { it.ini }
        assertEquals(listOf(60, 60), t.take(2))
        assertTrue("${t[2]}", t[2] in 299..300)
    }

    private val analisis = """{"titulo":"Presupuesto del local.","resumen":"Cerraron el precio.","participantes":["Ana","Lucas"],
        "tareas":[{"texto":"Mandar el plano","responsable":"Lucas","fecha":"viernes 8 de enero","urgente":true,"momento":"[00:20]"},{"texto":"Llamar","responsable":"","urgente":false}],
        "decisiones":[{"texto":"El precio queda en 500","momento":"00:40"}],"tenerEnCuenta":[],"dudas":[],
        "temas":[{"titulo":"Precio","explicacion":"Hablaron de plata.","puntos":["500 por mes"]}],"conceptos":[],"repaso":[],
        "descartado":["Cargadas por el partido"],"mapa":{"centro":"Local","ramas":[{"texto":"Precio","ideas":[{"texto":"500","detalles":["por mes"]}]}]}}"""

    @Test fun `del analisis a la tira y al documento para IA`() {
        ok(analisis)
        val t = listOf(
            Segmento(0, "Ana", "qué golazo", true), Segmento(20, "Ana", "mandame el plano"), Segmento(30, "Lucas", "dale"),
            Segmento(40, "Lucas", "quinientos"), Segmento(50, "Ana", "jaja", true),
        )
        val (a, tareas) = Procesador(ia, listOf("bueno"), listOf("liviano")).analizar(Modo.REUNION, 0, Instrucciones.comoTexto(t), emptyList(), listOf(45), 60)
        assertEquals("Presupuesto del local", a.titulo)
        assertEquals(20, tareas[0].seg)
        assertNull(tareas[1].responsable)
        assertTrue("/bueno:" in s.takeRequest().url.encodedPath)
        val tira = Procesador.tramos(t, a, tareas, listOf(45), 60)
        assertEquals(listOf(Grano.PAJA, Grano.IMPORTANTE), tira.take(2).map { it.grano })
        assertEquals(60, tira.last().fin)

        val md = DocumentoIa.crear(listOf(Fuente(Sesion("1", 0, Modo.REUNION, Origen.GRABACION, a.titulo, 60_000, tareas = tareas), a, t)))
        assertTrue("# Presupuesto del local" in md)
        assertTrue("- [ ] Mandar el plano (responsable: Lucas; fecha: viernes 8 de enero; urgente) [00:20]" in md)
        assertTrue("[00:40] Lucas: quinientos" in md)
        assertFalse("la joda no va al documento", "golazo" in md)
        val dos = DocumentoIa.crear(List(2) { Fuente(Sesion("$it", 0, Modo.CLASE, Origen.TEXTO, "F$it"), a, emptyList()) })
        assertTrue("## Fuente 2: F1" in dos && "### Resumen" in dos)
    }

    @Test fun `lee horas de todas las formas`() {
        assertEquals(75, segundos("01:15"))
        assertEquals(3675, segundos("[1:01:15]"))
        assertEquals(3, segundos("00:03.5"))
        assertNull(segundos("cerca del final"))
        assertNull(segundos(null))
    }

    @Test fun `los esquemas son validos`() {
        listOf(Instrucciones.esquemaAnalisis, Instrucciones.esquemaTranscripcion).forEach { e ->
            fun ver(o: kotlinx.serialization.json.JsonObject) {
                val p = o["properties"]?.jsonObject
                o["required"]?.jsonArray?.forEach { assertTrue("$it", it.jsonPrimitive.content in p!!) }
                p?.values?.forEach { ver(it.jsonObject) }
                o["items"]?.let { ver(it.jsonObject) }
            }
            ver(e.jsonObject)
        }
    }
}
