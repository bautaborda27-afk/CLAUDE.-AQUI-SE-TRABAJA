package app.algrano.audio

import java.io.BufferedInputStream
import java.io.File
import java.io.RandomAccessFile

/**
 * El audio se guarda como AAC "crudo" (ADTS): una fila de cuadritos de 64 ms, cada uno con su
 * encabezado. Si el teléfono se apaga de golpe no se pierde nada, y se puede cortar en partes
 * sin volver a comprimir.
 */
object Adts {
    const val HZ = 16_000
    const val MUESTRAS = 1024
    const val CABECERA = 7
    private const val INDICE_HZ = 8 // 16 kHz en la tabla de AAC

    /** AudioSpecificConfig: AAC-LC, 16 kHz, mono. */
    val CONFIG = byteArrayOf(0x14, 0x08)

    fun cabecera(datos: Int): ByteArray {
        val n = datos + CABECERA
        return byteArrayOf(
            0xFF.toByte(),
            0xF1.toByte(),
            ((1 shl 6) or (INDICE_HZ shl 2)).toByte(),
            ((1 shl 6) or (n shr 11)).toByte(),
            ((n shr 3) and 0xFF).toByte(),
            (((n and 7) shl 5) or 0x1F).toByte(),
            0xFC.toByte(),
        )
    }

    fun segundosACuadro(s: Double) = (s * HZ / MUESTRAS).toInt()
    fun cuadroASegundos(c: Int) = c.toDouble() * MUESTRAS / HZ

    /** Posición de cada cuadro en el archivo, más una última entrada con el final. */
    fun indexar(f: File): LongArray {
        var pos = LongArray(4096)
        var n = 0
        var p = 0L
        val largo = f.length()
        BufferedInputStream(f.inputStream(), 1 shl 16).use { e ->
            val c = ByteArray(CABECERA)
            while (p + CABECERA <= largo) {
                if (e.readNBytesCompat(c) < CABECERA) break
                if (c[0] != 0xFF.toByte() || (c[1].toInt() and 0xF6) != 0xF0) break
                val t = ((c[3].toInt() and 3) shl 11) or ((c[4].toInt() and 0xFF) shl 3) or ((c[5].toInt() and 0xFF) shr 5)
                if (t < CABECERA || p + t > largo) break // cuadro a medio escribir
                if (n + 1 >= pos.size) pos = pos.copyOf(pos.size * 2)
                pos[n++] = p
                p += t
                e.saltar((t - CABECERA).toLong())
            }
        }
        pos[n] = p
        return pos.copyOf(n + 1)
    }

    fun duracionMs(f: File): Long = (indexar(f).size - 1).toLong() * MUESTRAS * 1000 / HZ

    /** Bytes de los cuadros [desde, hasta). Es un archivo .aac válido por sí solo. */
    fun recortar(f: File, indice: LongArray, desde: Int, hasta: Int): ByteArray {
        val a = desde.coerceIn(0, indice.size - 1)
        val b = hasta.coerceIn(a, indice.size - 1)
        val r = ByteArray((indice[b] - indice[a]).toInt())
        RandomAccessFile(f, "r").use { it.seek(indice[a]); it.readFully(r) }
        return r
    }

    private fun BufferedInputStream.readNBytesCompat(b: ByteArray): Int {
        var n = 0
        while (n < b.size) {
            val r = read(b, n, b.size - n)
            if (r < 0) break
            n += r
        }
        return n
    }

    private fun BufferedInputStream.saltar(n: Long) {
        var falta = n
        while (falta > 0) {
            val s = skip(falta)
            if (s <= 0) { if (read() < 0) return; falta-- } else falta -= s
        }
    }
}
