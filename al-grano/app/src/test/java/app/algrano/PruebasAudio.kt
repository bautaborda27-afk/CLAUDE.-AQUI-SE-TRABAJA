package app.algrano

import app.algrano.audio.Adts
import app.algrano.audio.Niveles
import app.algrano.audio.Remuestreador
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

class PruebasAudio {
    private fun aac(cuadros: Int, cola: ByteArray = ByteArray(0)) = File.createTempFile("prueba", ".aac").apply {
        deleteOnExit()
        outputStream().use { o ->
            repeat(cuadros) { i ->
                val n = 50 + i % 90
                o.write(Adts.cabecera(n))
                o.write(ByteArray(n) { (it + i).toByte() })
            }
            o.write(cola)
        }
    }

    @Test fun `mide la duracion`() {
        // 16.000 muestras por segundo, 1.024 por cuadro: 625 cuadros son 40 segundos justos
        assertEquals(40_000, Adts.duracionMs(aac(625)))
    }

    @Test fun `si se corto a la mitad de un cuadro se rescata lo anterior`() {
        val f = aac(100, Adts.cabecera(80) + ByteArray(30))
        assertEquals(101, Adts.indexar(f).size)
    }

    @Test fun `los recortes pegados dan el original`() {
        val f = aac(300)
        val i = Adts.indexar(f)
        assertArrayEquals(f.readBytes(), Adts.recortar(f, i, 0, 120) + Adts.recortar(f, i, 120, 999))
    }

    @Test fun `un archivo vacio no rompe`() = assertEquals(0, Adts.duracionMs(aac(0)))

    @Test fun `corta en el momento callado`() {
        val n = ByteArray(25 * 60 * 10) { 120 }
        for (i in 170..175) n[i] = 3 // silencio a los 17 segundos
        val c = Niveles.cortes(n, 1500.0)
        assertEquals(17.3, c[0].second, .4)
        assertEquals(0.0, c[0].first, 0.0)
        assertEquals(1500.0, c.last().second, 0.0)
        c.zipWithNext().forEach { (a, b) -> assertEquals(a.second, b.first, 0.0) }
        assertTrue(c.all { it.second - it.first <= 24 })
    }

    @Test fun `una grabacion corta va entera`() = assertEquals(listOf(0.0 to 20.0), Niveles.cortes(ByteArray(200), 20.0))

    @Test fun `reconoce cuando no habla nadie`() {
        val n = ByteArray(6000) { 10 }
        assertTrue(Niveles.callado(n, 0.0, 600.0))
        for (i in 1000..1060) n[i] = 90 // seis segundos de voz en diez minutos
        assertFalse(Niveles.callado(n, 0.0, 600.0))
    }

    @Test fun `remuestrea sin perder duracion ni volumen`() {
        for (hz in listOf(8000, 22050, 44100, 48000)) {
            val r = Remuestreador(hz, 16_000)
            val e = ShortArray(hz) { (10_000 * sin(2 * Math.PI * 300 * it / hz)).toInt().toShort() }
            var n = 0
            var pico = 0
            var d = 0
            while (d < hz) {
                val t = minOf(1111, hz - d)
                val k = r.procesar(e.copyOfRange(d, d + t), t)
                for (i in 0 until k) pico = maxOf(pico, abs(r.salida[i].toInt()))
                n += k
                d += t
            }
            assertEquals("$hz", 16_000.0, n.toDouble(), 2.0)
            assertEquals("$hz", 10_000.0, pico.toDouble(), 400.0)
        }
    }

    @Test fun `insiste si le sacan el decodificador`() {
        var n = 0
        assertEquals("listo", app.algrano.audio.insistir(pausa = 1) { if (++n < 4) throw IllegalStateException("Released") else "listo" })
        assertEquals(4, n)
        n = 0
        assertTrue(runCatching { app.algrano.audio.insistir(3, 1) { n++; throw IllegalStateException() } }.isFailure)
        assertEquals(3, n)
        // Lo que no tiene arreglo no se repite.
        n = 0
        assertTrue(runCatching { app.algrano.audio.insistir(pausa = 1) { n++; throw java.io.IOException() } }.isFailure)
        assertEquals(1, n)
    }
}
