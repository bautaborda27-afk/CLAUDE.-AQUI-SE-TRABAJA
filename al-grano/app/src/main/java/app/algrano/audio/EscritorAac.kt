package app.algrano.audio

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.log10
import kotlin.math.sqrt

/** Recibe PCM de 16 kHz mono y va escribiendo AAC y niveles directo al disco. */
class EscritorAac(audio: File, niveles: File) : Closeable {
    private val salida = FileOutputStream(audio)
    private val salidaNiveles = FileOutputStream(niveles)
    private var codec = arrancarCodec()
    private val info = MediaCodec.BufferInfo()
    /** Muestras recibidas y muestras ya entregadas al compresor. */
    private var recibidas = 0L
    private var muestras = 0L
    /** Se junta medio segundo antes de comprimir: menos idas y vueltas, menos batería. */
    private val tanda = ShortArray(TANDA)
    private var juntadas = 0
    private var suma = 0.0
    private var sumadas = 0
    private var cuadro = ByteArray(2048)

    val duracionMs get() = recibidas * 1000 / Adts.HZ

    /** Último nivel medido, de 0 a 1. */
    @Volatile var nivel = 0f
        private set

    /** Silencio digital: ni ruido de fondo. Pasa cuando Android bloquea el micrófono. */
    @Volatile var nada = false
        private set

    /** El compresor puede tardar o fallar si el teléfono está muy cargado. Se insiste antes de rendirse. */
    private fun arrancarCodec(): MediaCodec {
        val f = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, Adts.HZ, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 32_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, TANDA * 2)
        }
        var ultimo: Exception? = null
        repeat(8) { n ->
            var c: MediaCodec? = null
            try {
                c = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
                c.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                c.start()
                return c
            } catch (e: Exception) {
                ultimo = e
                c?.release()
                Thread.sleep(150L * (n + 1))
            }
        }
        throw IllegalStateException("El teléfono no pudo comprimir el audio. Reinicialo y probá de nuevo.", ultimo)
    }

    fun escribir(pcm: ShortArray, n: Int) {
        medir(pcm, n)
        recibidas += n
        var desde = 0
        while (desde < n) {
            val c = minOf(TANDA - juntadas, n - desde)
            pcm.copyInto(tanda, juntadas, desde, desde + c)
            juntadas += c
            desde += c
            if (juntadas == TANDA) entregar()
        }
    }

    private fun entregar() {
        val antes = muestras
        try {
            comprimir(tanda, juntadas)
        } catch (_: IllegalStateException) {
            // Se cayó en medio de la grabación: levantar otro y seguir en el mismo archivo.
            codec.release()
            codec = arrancarCodec()
            muestras = antes
            comprimir(tanda, juntadas)
        }
        juntadas = 0
    }

    private fun comprimir(pcm: ShortArray, n: Int) {
        var desde = 0
        while (desde < n) {
            val i = codec.dequeueInputBuffer(20_000)
            if (i >= 0) {
                val b = codec.getInputBuffer(i)!!
                b.clear()
                val c = minOf(b.remaining() / 2, n - desde)
                b.order(ByteOrder.nativeOrder()).asShortBuffer().put(pcm, desde, c)
                codec.queueInputBuffer(i, 0, c * 2, muestras * 1_000_000 / Adts.HZ, 0)
                desde += c
                muestras += c
            }
            vaciar(0)
        }
    }

    private fun medir(pcm: ShortArray, n: Int) {
        for (i in 0 until n) {
            val v = pcm[i].toDouble()
            suma += v * v
            if (++sumadas == Adts.HZ / Niveles.POR_SEGUNDO) {
                val db = 20 * log10(sqrt(suma / sumadas) / 32768 + 1e-7)
                val b = ((db + Niveles.PISO_DB) / Niveles.PISO_DB * 255).toInt().coerceIn(0, 255)
                salidaNiveles.write(b)
                nivel = b / 255f
                nada = suma == 0.0
                suma = 0.0
                sumadas = 0
            }
        }
    }

    private fun vaciar(espera: Long): Boolean {
        while (true) {
            val i = codec.dequeueOutputBuffer(info, espera)
            if (i < 0) {
                if (i == MediaCodec.INFO_TRY_AGAIN_LATER) return false
                continue
            }
            val esConfig = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
            if (!esConfig && info.size > 0) {
                val b = codec.getOutputBuffer(i)!!
                b.position(info.offset).limit(info.offset + info.size)
                val t = Adts.CABECERA + info.size
                if (cuadro.size < t) cuadro = ByteArray(t)
                Adts.cabecera(info.size).copyInto(cuadro)
                b.get(cuadro, Adts.CABECERA, info.size)
                salida.write(cuadro, 0, t)
            }
            val fin = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
            codec.releaseOutputBuffer(i, false)
            if (fin) return true
        }
    }

    override fun close() {
        try {
            if (juntadas > 0) entregar()
            val i = codec.dequeueInputBuffer(1_000_000)
            if (i >= 0) {
                codec.queueInputBuffer(i, 0, 0, muestras * 1_000_000 / Adts.HZ, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                var vueltas = 0
                while (!vaciar(50_000) && vueltas++ < 40) Unit
            }
            codec.stop()
        } catch (_: IllegalStateException) {
            // el códec ya se había caído: lo escrito hasta acá sirve igual
        } finally {
            codec.release()
            salida.close()
            salidaNiveles.close()
        }
    }

    companion object {
        private const val TANDA = 8192

        /** Arma un .m4a (para escuchar y compartir) con los mismos cuadros, sin recomprimir. */
        fun armarM4a(aac: File, destino: File) {
            val indice = Adts.indexar(aac)
            if (indice.size < 2) return
            val tmp = File(destino.parentFile, destino.name + ".tmp")
            val mux = MediaMuxer(tmp.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            try {
                val f = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, Adts.HZ, 1).apply {
                    setByteBuffer("csd-0", ByteBuffer.wrap(Adts.CONFIG))
                    setInteger(MediaFormat.KEY_BIT_RATE, 32_000)
                }
                val pista = mux.addTrack(f)
                mux.start()
                val info = MediaCodec.BufferInfo()
                RandomAccessFile(aac, "r").use { r ->
                    var buf = ByteArray(4096)
                    for (i in 0 until indice.size - 1) {
                        val t = (indice[i + 1] - indice[i]).toInt() - Adts.CABECERA
                        if (t <= 0) continue
                        if (buf.size < t) buf = ByteArray(t)
                        r.seek(indice[i] + Adts.CABECERA)
                        r.readFully(buf, 0, t)
                        info.set(0, t, i.toLong() * Adts.MUESTRAS * 1_000_000 / Adts.HZ, MediaCodec.BUFFER_FLAG_KEY_FRAME)
                        mux.writeSampleData(pista, ByteBuffer.wrap(buf, 0, t), info)
                    }
                }
                mux.stop()
            } finally {
                mux.release()
            }
            tmp.renameTo(destino)
        }
    }
}
