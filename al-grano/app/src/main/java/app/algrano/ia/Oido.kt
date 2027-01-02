package app.algrano.ia

import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractor
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractorConfig
import kotlinx.serialization.Serializable
import java.io.File
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Una oración con su lugar en el audio, en segundos, y la huella de la voz que la dijo. */
@Serializable
class Frase(val ini: Double, val fin: Double, val texto: String, val voz: ByteArray = ByteArray(0)) {
    fun corrida(seg: Double) = Frase(ini + seg, fin + seg, texto, voz)
}

interface Oido : AutoCloseable {
    /** Lo que se dice en [pcm] (16 kHz, mono, de -1 a 1). Los tiempos son desde el comienzo de [pcm]. */
    fun escuchar(pcm: FloatArray): List<Frase>
}

/** Pasa voz a texto adentro del teléfono, con Parakeet sobre sherpa-onnx. */
class OidoLocal(carpeta: File, hilos: Int) : Oido {
    private fun File.pieza(n: String) = File(this, n).path

    private val rec = OfflineRecognizer(
        null,
        OfflineRecognizerConfig(
            modelConfig = OfflineModelConfig(
                transducer = OfflineTransducerModelConfig(
                    carpeta.pieza("encoder.int8.onnx"), carpeta.pieza("decoder.int8.onnx"), carpeta.pieza("joiner.int8.onnx"),
                ),
                tokens = carpeta.pieza("tokens.txt"), numThreads = hilos, modelType = "nemo_transducer",
            ),
        ),
    )
    private val voces = SpeakerEmbeddingExtractor(null, SpeakerEmbeddingExtractorConfig(carpeta.pieza("voces.onnx"), hilos))

    override fun escuchar(pcm: FloatArray): List<Frase> {
        val s = rec.createStream()
        val r = try {
            s.acceptWaveform(pcm, Voces.HZ)
            rec.decode(s)
            rec.getResult(s)
        } finally {
            s.release()
        }
        return oraciones(r.tokens, r.timestamps, pcm.size.toDouble() / Voces.HZ).map { f ->
            val a = (f.ini * Voces.HZ).toInt().coerceIn(0, pcm.size)
            val b = (f.fin * Voces.HZ).toInt().coerceIn(a, pcm.size)
            Frase(f.ini, f.fin, f.texto, huella(pcm.copyOfRange(a, b)))
        }
    }

    private fun huella(x: FloatArray): ByteArray {
        val s = voces.createStream()
        try {
            s.acceptWaveform(if (x.size < Voces.HZ / 2) x.copyOf(Voces.HZ / 2) else x, Voces.HZ)
            s.inputFinished()
            if (!voces.isReady(s)) return ByteArray(0)
            val v = voces.compute(s)
            val largo = sqrt(v.sumOf { (it * it).toDouble() }).toFloat()
            if (!(largo > 0)) return ByteArray(0)
            // 256 números en 256 bytes: de sobra para comparar voces, y no llena el disco.
            return ByteArray(v.size) { (v[it] / largo * 400).roundToInt().coerceIn(-127, 127).toByte() }
        } finally {
            s.release()
        }
    }

    override fun close() {
        rec.release()
        voces.release()
    }

    companion object {
        /** Junta los pedacitos que devuelve el modelo en oraciones. Corta en los puntos y en las pausas largas. */
        fun oraciones(piezas: Array<String>, tiempos: FloatArray, largo: Double): List<Frase> {
            val r = mutableListOf<Frase>()
            val t = StringBuilder()
            var ini = 0.0
            val n = minOf(piezas.size, tiempos.size)
            for (i in 0 until n) {
                if (t.isEmpty()) ini = tiempos[i].toDouble()
                t.append(piezas[i])
                val ultima = i == n - 1
                val sigue = if (ultima) largo else tiempos[i + 1].toDouble()
                val arranca = ultima || piezas[i + 1].firstOrNull()?.let { it in " ▁¿¡" } != false
                val pausa = sigue - tiempos[i] > 1.2
                if (ultima || arranca && (pausa || t.trimEnd().lastOrNull()?.let { it in ".?!" } == true)) {
                    val x = t.toString().replace('▁', ' ').trim()
                    if (x.any(Char::isLetterOrDigit)) r += Frase(ini, minOf(sigue, tiempos[i] + .6), x)
                    t.clear()
                }
            }
            return r
        }
    }
}
