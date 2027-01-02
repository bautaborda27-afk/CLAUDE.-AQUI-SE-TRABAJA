package app.algrano.ia

import android.app.ActivityManager
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/** Un archivo de la IA. Está fijado a una versión exacta y se comprueba que haya llegado igual. */
class Pieza(val archivo: String, val bytes: Long, val sha256: String, val url: String)

private const val HF = "https://huggingface.co"
private const val PARAKEET = "$HF/csukuangfj/sherpa-onnx-nemo-parakeet-tdt-0.6b-ultra-int8/resolve/4b0343cafa24552cee726dedd0c36d7aaf97d87d"
private const val VOCES = "$HF/csukuangfj/speaker-embedding-models/resolve/7829dca2f727a909e19d85983779c16db91a8f98"
private const val GEMMA = "$HF/litert-community/gemma-4-E2B-it-litert-lm/resolve/c6a1202a829ddd234650c1adaebfa7215c935c8b"

enum class FaseIa { FALTA, ESPERANDO, BAJANDO, REVISANDO, LISTA }

data class EstadoIa(val fase: FaseIa, val hecho: Long, val aviso: String? = null) {
    val avance get() = (hecho.toDouble() / Motores.TOTAL).coerceIn(0.0, 1.0).toFloat()
}

/** Las dos IA que viven en el teléfono: una que escucha y una que entiende. Se bajan una sola vez. */
class Motores(ctx: Context) {
    private val app = ctx.applicationContext
    val carpeta = File(app.noBackupFilesDir, "ia").apply { mkdirs() }
    private val cache = File(app.cacheDir, "ia")

    private val _estado = MutableStateFlow(EstadoIa(if (completa()) FaseIa.LISTA else FaseIa.FALTA, bajado()))
    val estado: StateFlow<EstadoIa> = _estado
    val lista get() = _estado.value.fase == FaseIa.LISTA

    fun archivo(p: Pieza) = File(carpeta, p.archivo)
    fun parcial(p: Pieza) = File(carpeta, p.archivo + ".parte")
    fun esta(p: Pieza) = archivo(p).length() == p.bytes
    private fun completa() = PIEZAS.all(::esta)
    fun bajado() = PIEZAS.sumOf { if (esta(it)) it.bytes else parcial(it).length().coerceAtMost(it.bytes) }

    /** La pausó el usuario: lo que todavía esté terminando de bajar ya no cambia lo que se ve. */
    @Volatile var pausada = false

    fun cambiar(fase: FaseIa, hecho: Long = bajado(), aviso: String? = null) {
        _estado.value = EstadoIa(if (completa()) FaseIa.LISTA else if (pausada || fase == FaseIa.LISTA) FaseIa.FALTA else fase, hecho, aviso)
    }

    fun borrar() {
        carpeta.listFiles().orEmpty().forEach { it.delete() }
        cache.deleteRecursively()
        cambiar(FaseIa.FALTA)
    }

    /**
     * Cuánto lugar falta, en bytes, o 0 si entra. Además de los archivos, la primera vez que se usa
     * la IA se acomoda en unos 800 MB más, y tiene que quedar resto para grabar.
     */
    fun lugarQueFalta() = (TOTAL - bajado() + 1_400_000_000L - carpeta.usableSpace).coerceAtLeast(0)

    /** Con menos de 4 GB (que Android informa como unos 3,5) el resumen puede no entrar en la memoria. */
    val pocaMemoria: Boolean by lazy {
        val m = ActivityManager.MemoryInfo()
        app.getSystemService(ActivityManager::class.java).getMemoryInfo(m)
        m.totalMem < 3_400_000_000L
    }

    fun abrirOido(): Oido = OidoLocal(carpeta, hilos)
    fun abrirMente(conFotos: Boolean = false): Mente = MenteLocal(archivo(MENTE), cache, hilos, conFotos)

    /** Los núcleos rápidos, hasta 4. Sumar los lentos frena a los otros. */
    private val hilos: Int by lazy {
        val v = (0 until Runtime.getRuntime().availableProcessors()).mapNotNull {
            try {
                File("/sys/devices/system/cpu/cpu$it/cpufreq/cpuinfo_max_freq").readText().trim().toLongOrNull()
            } catch (_: Exception) {
                null
            }
        }
        val rapidos = v.count { it >= v.max() * .7 }
        (if (v.isEmpty()) Runtime.getRuntime().availableProcessors() else rapidos).coerceIn(2, 4)
    }

    companion object {
        private val MENTE = Pieza(
            "gemma.litertlm", 2_481_831_936, "3bbd6af6e175fec302cf1a0ebbbf13a0dd15a446215e20abec980042d9f27415", "$GEMMA/gemma-4-E2B-it.litertlm",
        )
        val PIEZAS = listOf(
            Pieza("tokens.txt", 93_939, "d58544679ea4bc6ac563d1f545eb7d474bd6cfa467f0a6e2c1dc1c7d37e3c35d", "$PARAKEET/tokens.txt"),
            Pieza("joiner.int8.onnx", 6_355_277, "8a71aaccfdba3d451775507a889afd2257d2e754463fd81095a8c8f290f924c2", "$PARAKEET/joiner.int8.onnx"),
            Pieza("decoder.int8.onnx", 11_845_274, "1fab98fe6c12aded87d2da66272cc9e148d0a0044ce3850a12fe56302ec4a922", "$PARAKEET/decoder.int8.onnx"),
            Pieza("voces.onnx", 26_530_589, "ce2c5db3fb2c438f1d58de35577c951bc27ea0d41ef74968de4a480a1a59e39b", "$VOCES/wespeaker_en_voxceleb_resnet34_LM.onnx"),
            Pieza("encoder.int8.onnx", 653_312_951, "11c856ea0e80397aeff33bdb14ff80e7adf67d331da1797626a9c57b16aa1250", "$PARAKEET/encoder.int8.onnx"),
            MENTE,
        )
        val TOTAL = PIEZAS.sumOf { it.bytes }
    }
}
