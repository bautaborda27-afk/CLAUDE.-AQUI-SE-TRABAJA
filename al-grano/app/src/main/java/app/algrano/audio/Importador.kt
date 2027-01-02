package app.algrano.audio

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File
import java.io.IOException
import java.nio.ByteOrder

/** Convierte cualquier audio o video del teléfono (WhatsApp, mp3, mp4...) al formato propio. */
object Importador {
    class SinAudio : IOException("Ese archivo no tiene audio")

    fun convertir(origen: File, audio: File, niveles: File, seguir: () -> Boolean) = insistir(3) { intentar(origen, audio, niveles, seguir) }

    private fun intentar(origen: File, audio: File, niveles: File, seguir: () -> Boolean) {
        val ext = MediaExtractor()
        try { ext.setDataSource(origen.path) } catch (e: IOException) { ext.release(); throw e }
        val pista = (0 until ext.trackCount).firstOrNull {
            ext.getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/")
        } ?: throw SinAudio()
        ext.selectTrack(pista)
        val fmt = ext.getTrackFormat(pista)
        val dec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
        try {
            dec.configure(fmt, null, null, 0)
            dec.start()
            EscritorAac(audio, niveles).use { esc -> decodificar(ext, dec, fmt, esc, seguir) }
        } finally {
            dec.release()
            ext.release()
        }
    }

    private fun decodificar(ext: MediaExtractor, dec: MediaCodec, fmt: MediaFormat, esc: EscritorAac, seguir: () -> Boolean) {
        val info = MediaCodec.BufferInfo()
        var canales = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        var re = Remuestreador(fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE), Adts.HZ)
        var flotante = false
        var mono = ShortArray(8192)
        var terminoEntrada = false
        while (true) {
            if (!seguir()) throw InterruptedException()
            if (!terminoEntrada) {
                val i = dec.dequeueInputBuffer(10_000)
                if (i >= 0) {
                    val n = ext.readSampleData(dec.getInputBuffer(i)!!, 0)
                    if (n < 0) {
                        dec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        terminoEntrada = true
                    } else {
                        dec.queueInputBuffer(i, 0, n, ext.sampleTime, 0)
                        ext.advance()
                    }
                }
            }
            val o = dec.dequeueOutputBuffer(info, 10_000)
            if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                val f = dec.outputFormat
                canales = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                re = Remuestreador(f.getInteger(MediaFormat.KEY_SAMPLE_RATE), Adts.HZ)
                flotante = f.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                    f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
            }
            if (o < 0) continue
            if (info.size > 0) {
                val b = dec.getOutputBuffer(o)!!
                b.position(info.offset).limit(info.offset + info.size)
                b.order(ByteOrder.nativeOrder())
                val cuadros = info.size / (if (flotante) 4 else 2) / canales
                if (mono.size < cuadros) mono = ShortArray(cuadros)
                if (flotante) {
                    val f = b.asFloatBuffer()
                    for (k in 0 until cuadros) {
                        var s = 0f
                        repeat(canales) { s += f.get() }
                        mono[k] = (s / canales * 32767).toInt().coerceIn(-32768, 32767).toShort()
                    }
                } else {
                    val f = b.asShortBuffer()
                    for (k in 0 until cuadros) {
                        var s = 0
                        repeat(canales) { s += f.get() }
                        mono[k] = (s / canales).toShort()
                    }
                }
                val r = re.procesar(mono, cuadros)
                if (r > 0) esc.escribir(re.salida, r)
            }
            dec.releaseOutputBuffer(o, false)
            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
        }
    }
}

/** Cambia la frecuencia promediando cada tramo. Para voz alcanza y sobra. */
class Remuestreador(desde: Int, hasta: Int) {
    private val paso = desde.toDouble() / hasta
    private var falta = paso
    private var acum = 0.0
    var salida = ShortArray(8192)
        private set

    fun procesar(e: ShortArray, n: Int): Int {
        val max = (n / paso).toInt() + 2
        if (salida.size < max) salida = ShortArray(max)
        var k = 0
        for (i in 0 until n) {
            var queda = 1.0
            val v = e[i].toDouble()
            while (queda >= falta) {
                acum += v * falta
                queda -= falta
                salida[k++] = (acum / paso).toInt().coerceIn(-32768, 32767).toShort()
                acum = 0.0
                falta = paso
            }
            acum += v * queda
            falta -= queda
        }
        return k
    }
}
