package app.algrano.ia

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.LogSeverity
import com.google.ai.edge.litertlm.ResponseFormat
import com.google.ai.edge.litertlm.SamplerConfig
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/** Se cortó a propósito: empezó una grabación o Android pidió parar. Lo ya hecho está guardado. */
class Cortado : Exception()

/** Cómo tiene que ser la respuesta, para que el modelo no se vaya por las ramas. */
sealed interface Forma {
    class Json(val esquema: String) : Forma
    class Patron(val regex: String) : Forma
    data object Libre : Forma
}

/** La IA que lee y separa lo importante. */
interface Mente : AutoCloseable {
    /** Una charla recuerda lo anterior: el material se lee una vez y después se le hacen varias preguntas. */
    fun charla(sistema: String): Charla
    /** Frena lo que esté haciendo, desde cualquier hilo. */
    fun cortar() {}
}

interface Charla : AutoCloseable {
    fun preguntar(texto: String, forma: Forma, maximo: Int, foto: File? = null): String
}

/** Gemma corriendo adentro del teléfono, con LiteRT-LM. No usa internet. */
class MenteLocal(modelo: File, cache: File, hilos: Int, conFotos: Boolean = false) : Mente {
    private val cortado = AtomicBoolean()
    @Volatile private var actual: Conversation? = null
    private val motor: Engine

    init {
        cache.mkdirs()
        Engine.setNativeMinLogSeverity(LogSeverity.ERROR)
        motor = Engine(
            EngineConfig(
                modelPath = modelo.path, backend = Backend.CPU(hilos),
                visionBackend = if (conFotos) Backend.CPU(hilos) else null,
                maxNumTokens = if (conFotos) 4096 else 8192, maxNumImages = if (conFotos) 1 else null, cacheDir = cache.path,
            ),
        )
        motor.initialize()
    }

    override fun charla(sistema: String): Charla {
        val c = motor.createConversation(
            ConversationConfig(
                systemInstruction = Contents.of(sistema),
                samplerConfig = SamplerConfig(topK = 40, topP = .95, temperature = .15, seed = 1),
                enableResponseFormat = true,
            ),
        )
        actual = c
        return object : Charla {
            override fun preguntar(texto: String, forma: Forma, maximo: Int, foto: File?): String {
                if (cortado.get()) throw Cortado()
                val partes = listOfNotNull(foto?.let { Content.ImageFile(it.path) }, Content.Text(texto))
                return try {
                    c.sendMessage(
                        Contents.of(partes), maxOutputToken = maximo,
                        responseFormat = when (forma) {
                            is Forma.Json -> ResponseFormat.json(forma.esquema)
                            is Forma.Patron -> ResponseFormat.regex(forma.regex)
                            Forma.Libre -> null
                        },
                    ).toString().also { if (cortado.get()) throw Cortado() }
                } catch (e: Exception) {
                    // Al frenarla, la librería avisa con un error cualquiera.
                    throw if (cortado.get()) Cortado() else e
                }
            }

            override fun close() {
                actual = null
                c.close()
            }
        }
    }

    override fun cortar() {
        cortado.set(true)
        try { actual?.cancelProcess() } catch (_: IllegalStateException) { }
    }

    override fun close() {
        actual?.close()
        motor.close()
    }
}
