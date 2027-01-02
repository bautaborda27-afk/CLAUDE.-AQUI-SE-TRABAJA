package app.algrano

import app.algrano.audio.Niveles
import app.algrano.datos.Modo
import app.algrano.datos.Segmento
import app.algrano.datos.json
import app.algrano.ia.MenteLocal
import app.algrano.ia.OidoLocal
import app.algrano.ia.Procesador
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * El camino completo con las IA de verdad, en la compu. Solo corre si se le dice dónde están:
 * ./gradlew testDebugUnitTest --tests '*PruebaReal*' -Pmodelos=/carpeta -Pmuestra=charla.wav [-Pmodo=CLASE]
 * En la carpeta van los archivos de Motores.PIEZAS y, para Linux, las librerías de sherpa-onnx.
 */
class PruebaReal {
    private val carpeta = System.getProperty("algrano.modelos").orEmpty()
    private val muestra = File(System.getProperty("algrano.muestra").orEmpty())

    @Test fun `de punta a punta`() {
        assumeTrue(carpeta.isNotEmpty() && muestra.exists())
        val dir = File(carpeta)
        val modo = Modo.valueOf(System.getProperty("algrano.modo")?.ifEmpty { null } ?: "REUNION")
        val cuaderno = CuadernoDePrueba()
        val p = Procesador(cuaderno) { }
        val inicio = System.nanoTime()
        fun hora() = "%5.0f s".format((System.nanoTime() - inicio) / 1e9)
        // Un .txt con "Ana|lo que dijo" en cada renglón es una charla ya transcripta. Si no, es un documento.
        val escrito = if (muestra.extension == "txt") muestra.readText() else ""
        val documento = escrito.isNotEmpty() && '|' !in escrito
        val t = if (documento) Procesador.renglones(escrito) else if (escrito.isNotEmpty()) {
            escrito.trim().lines().mapIndexed { i, l -> Segmento(i * 8, l.substringBefore('|'), l.substringAfter('|')) }
        } else {
            val pcm = wav(muestra)
            p.transcribir({ OidoLocal(dir, 4) }, { a, b -> pcm.copyOfRange((a * HZ).toInt(), minOf(pcm.size, (b * HZ).toInt())) }, niveles(pcm), pcm.size.toDouble() / HZ) { _, _ -> }
        }
        println("${hora()} texto listo: ${t.size} renglones")
        t.forEach { println("  ${it.ini} ${it.quien}: ${it.texto}") }
        val r = p.analizar({ MenteLocal(File(dir, "gemma.litertlm"), File(dir, "cache"), 4) }, modo, System.currentTimeMillis(), t, emptyList(), documento) { n, de -> println("${hora()} paso $n de $de") }
        println("${hora()} listo")
        cuaderno.hojas.filterKeys { it.startsWith("nota") }.forEach { (k, v) -> println("$k $v") }
        r.tareas.forEach { println("TAREA $it") }
        println(json.encodeToString(app.algrano.datos.Analisis.serializer(), r.analisis))
        r.charla.filter { it.joda }.forEach { println("JODA ${it.quien}: ${it.texto}") }
        assertTrue(r.analisis.titulo != "Sin título" && r.analisis.temas.isNotEmpty())
    }

    /** Si empieza una grabación, la IA tiene que soltar el procesador enseguida. */
    @Test fun `suelta rapido`() {
        assumeTrue(carpeta.isNotEmpty() && muestra.extension == "txt")
        val dir = File(carpeta)
        for (espera in listOf(1_000L, 4_000L, 8_000L, 45_000L)) {
            val m = MenteLocal(File(dir, "gemma.litertlm"), File(dir, "cache"), 4)
            val c = m.charla("Sos un asistente.")
            var fin = 0L
            val h = kotlin.concurrent.thread {
                runCatching { c.preguntar("Resumí esta charla, con muchos detalles:\n" + muestra.readText(), app.algrano.ia.Forma.Libre, 900) }.onFailure { println("fue ${it.javaClass.simpleName}") }
                fin = System.nanoTime()
            }
            Thread.sleep(espera)
            val ini = System.nanoTime()
            val vivo = h.isAlive
            m.cortar()
            h.join()
            println("SOLTAR a los $espera ms (trabajando: $vivo): ${(fin - ini) / 1_000_000} ms")
            runCatching { c.close() }
            m.close()
        }
    }

    private fun wav(f: File): FloatArray {
        val b = ByteBuffer.wrap(f.readBytes()).order(ByteOrder.LITTLE_ENDIAN).apply { position(44) }.asShortBuffer()
        return FloatArray(b.remaining()) { b.get() / 32768f }
    }

    private fun niveles(x: FloatArray) = ByteArray(x.size / (HZ / 10)) { i ->
        val rms = sqrt((i * HZ / 10 until (i + 1) * HZ / 10).sumOf { (x[it] * x[it]).toDouble() } / (HZ / 10))
        ((20 * log10(rms + 1e-9) + Niveles.PISO_DB) / Niveles.PISO_DB * 255).toInt().coerceIn(0, 255).toByte()
    }

    private companion object { const val HZ = 16_000 }
}
