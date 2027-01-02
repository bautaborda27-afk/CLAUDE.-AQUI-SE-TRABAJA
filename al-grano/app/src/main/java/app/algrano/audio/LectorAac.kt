package app.algrano.audio

import android.media.MediaCodec
import android.media.MediaFormat
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Android le puede sacar el decodificador a la app en cualquier momento, para dárselo a otra, o cortarlo
 * si tarda en arrancar. No es culpa del audio: se espera un poco y se pide otro.
 */
internal fun <T> insistir(veces: Int = 6, pausa: Long = 400, tarea: () -> T): T {
    for (n in 1 until veces) try { return tarea() } catch (_: IllegalStateException) { Thread.sleep(pausa * n) }
    return tarea()
}

/** Devuelve cualquier pedazo de una grabación como sonido crudo, para dárselo al modelo. */
class LectorAac(private val archivo: File) {
    private val indice = Adts.indexar(archivo)
    val duracion = Adts.cuadroASegundos(indice.size - 1)

    fun leer(ini: Double, fin: Double): FloatArray {
        val desde = Adts.segundosACuadro(ini).coerceIn(0, indice.size - 1)
        val hasta = (Adts.segundosACuadro(fin) + 1).coerceIn(desde, indice.size - 1)
        // Un cuadro de más al principio: cada cuadro necesita al anterior para sonar bien.
        val previo = maxOf(0, desde - 1)
        val datos = Adts.recortar(archivo, indice, previo, hasta)
        val sobra = (desde - previo) * Adts.MUESTRAS
        val cortes = IntArray(hasta - previo + 1) { (indice[previo + it] - indice[previo]).toInt() }
        val todo = insistir { decodificar(datos, cortes) }
        return if (sobra >= todo.size) FloatArray(0) else todo.copyOfRange(sobra, todo.size)
    }

    private fun decodificar(d: ByteArray, pos: IntArray): FloatArray {
        val cuadros = pos.size - 1
        val salida = FloatArray((cuadros + 4) * Adts.MUESTRAS)
        var n = 0
        val fmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, Adts.HZ, 1)
        fmt.setByteBuffer("csd-0", ByteBuffer.wrap(Adts.CONFIG))
        val dec = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        try {
            dec.configure(fmt, null, null, 0)
            dec.start()
            val info = MediaCodec.BufferInfo()
            var k = 0
            var quieto = 0
            while (true) {
                if (k <= cuadros) {
                    val i = dec.dequeueInputBuffer(5_000)
                    if (i >= 0) {
                        if (k == cuadros) dec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        else {
                            val a = pos[k] + Adts.CABECERA
                            val b = pos[k + 1]
                            dec.getInputBuffer(i)!!.apply { clear(); put(d, a, b - a) }
                            dec.queueInputBuffer(i, 0, b - a, k * 64_000L, 0)
                        }
                        k++
                    }
                }
                val o = dec.dequeueOutputBuffer(info, 5_000)
                if (o < 0) {
                    if (++quieto > 2000) throw IOException("El teléfono no pudo leer el audio")
                    continue
                }
                quieto = 0
                if (info.size > 0) {
                    val s = dec.getOutputBuffer(o)!!.apply { position(info.offset); limit(info.offset + info.size) }
                        .order(ByteOrder.nativeOrder()).asShortBuffer()
                    while (s.hasRemaining() && n < salida.size) salida[n++] = s.get() / 32768f
                }
                dec.releaseOutputBuffer(o, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return salida.copyOf(n)
            }
        } finally {
            dec.release()
        }
    }
}
