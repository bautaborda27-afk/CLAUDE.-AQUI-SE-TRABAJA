package app.algrano.ia

import app.algrano.datos.json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.Base64
import java.util.concurrent.TimeUnit

class Archivo(val mime: String, val datos: ByteArray)

sealed class FallaIa(m: String) : Exception(m) {
    class ClaveInvalida : FallaIa("La clave no funciona. Revisala en Ajustes.")
    /** Se acabó el cupo gratis en todos los modelos. */
    class Cupo : FallaIa("Se acabó el cupo gratis por ahora. Reintento solo más tarde.")
    class Ocupado : FallaIa("El servicio está saturado. Reintento solo en un rato.")
    /** La respuesta no entró: hay que mandar menos de una vez. */
    class MuyLargo : FallaIa("La respuesta salió cortada.")
    class Bloqueado(motivo: String) : FallaIa("El servicio no quiso procesar esto ($motivo).")
    class Rara(detalle: String) : FallaIa("Respuesta inesperada del servicio: $detalle")
}

class Gemini(
    private val base: String,
    private val clave: String,
    private val http: OkHttpClient = cliente,
    private val dormir: (Long) -> Unit = Thread::sleep,
) {
    data class Modelos(val buenos: List<String>, val livianos: List<String>)

    /** Pide la lista de modelos. De paso sirve para comprobar que la clave anda. */
    fun modelos(): Modelos {
        val url = "$base/v1beta/models".toHttpUrl().newBuilder().addQueryParameter("pageSize", "1000").build()
        http.newCall(Request.Builder().url(url).header("x-goog-api-key", clave).build()).execute().use { r ->
            val t = r.body.string()
            if (!r.isSuccessful) throw falla(r.code, t)
            return elegir(
                (json.parseToJsonElement(t).jsonObject["models"] as? JsonArray).orEmpty().mapNotNull { m ->
                    val o = m.jsonObject
                    val sirve = (o["supportedGenerationMethods"] as? JsonArray).orEmpty()
                        .any { it.jsonPrimitive.contentOrNull == "generateContent" }
                    o["name"]?.jsonPrimitive?.contentOrNull?.removePrefix("models/")?.takeIf { sirve }
                },
            )
        }
    }

    /**
     * Manda instrucciones, texto y archivos, y devuelve el JSON que contestó el modelo.
     * Si un modelo no tiene cupo o está saturado pasa al siguiente de la lista.
     */
    fun pedir(
        modelos: List<String>,
        sistema: String,
        texto: String,
        archivos: List<Archivo>,
        esquema: JsonElement,
        pensarPoco: Boolean,
    ): JsonElement {
        var ultima: FallaIa = FallaIa.Cupo()
        for (m in modelos) {
            var variante = 0
            var intentos = 0
            while (true) {
                val cuerpo = cuerpo(sistema, texto, archivos, esquema, pensarPoco, variante)
                try {
                    return leer(llamar(m, cuerpo))
                } catch (e: Respuesta) {
                    val f = falla(e.codigo, e.cuerpo)
                    when {
                        f is FallaIa.ClaveInvalida -> throw f
                        // 400: capaz ese modelo no acepta alguna opción. Se prueba con lo mínimo.
                        e.codigo == 400 && variante < 2 -> variante++
                        e.codigo == 429 -> {
                            ultima = f
                            val espera = esperaCorta(e.cuerpo)
                            if (espera == null || intentos++ >= 2) break
                            dormir(espera)
                        }
                        e.codigo >= 500 -> {
                            ultima = f
                            if (intentos++ >= 2) break
                            dormir(4_000L * intentos)
                        }
                        e.codigo == 404 -> { if (ultima is FallaIa.Cupo) ultima = f; break }
                        else -> throw f
                    }
                }
            }
        }
        throw ultima
    }

    private class Respuesta(val codigo: Int, val cuerpo: String) : Exception()

    private fun llamar(modelo: String, cuerpo: String): String {
        val r = Request.Builder().url("$base/v1beta/models/$modelo:generateContent")
            .header("x-goog-api-key", clave)
            .post(cuerpo.toRequestBody("application/json".toMediaType())).build()
        http.newCall(r).execute().use {
            val t = it.body.string()
            if (!it.isSuccessful) throw Respuesta(it.code, t)
            return t
        }
    }

    private fun cuerpo(
        sistema: String, texto: String, archivos: List<Archivo>, esquema: JsonElement, pensarPoco: Boolean, variante: Int,
    ) = buildJsonObject {
        putJsonObject("systemInstruction") {
            putJsonArray("parts") {
                addJsonObject {
                    put("text", if (variante < 2) sistema else "$sistema\n\nRespondé solo con un JSON que cumpla este esquema:\n$esquema")
                }
            }
        }
        putJsonArray("contents") {
            addJsonObject {
                put("role", "user")
                putJsonArray("parts") {
                    archivos.forEach { a ->
                        addJsonObject {
                            putJsonObject("inlineData") {
                                put("mimeType", a.mime)
                                put("data", Base64.getEncoder().encodeToString(a.datos))
                            }
                        }
                    }
                    addJsonObject { put("text", texto) }
                }
            }
        }
        putJsonObject("generationConfig") {
            put("responseMimeType", "application/json")
            if (variante < 2) put("responseJsonSchema", esquema)
            if (variante < 1) put("maxOutputTokens", 60_000)
            if (variante < 1 && pensarPoco) putJsonObject("thinkingConfig") { put("thinkingLevel", "LOW") }
        }
        // En una reunión se putea. Que eso no corte la transcripción.
        putJsonArray("safetySettings") {
            listOf("HARASSMENT", "HATE_SPEECH", "SEXUALLY_EXPLICIT", "DANGEROUS_CONTENT").forEach { c ->
                addJsonObject {
                    put("category", "HARM_CATEGORY_$c")
                    put("threshold", "BLOCK_NONE")
                }
            }
        }
    }.toString()

    private fun leer(t: String): JsonElement {
        val o = json.parseToJsonElement(t).jsonObject
        o["promptFeedback"]?.jsonObject?.get("blockReason")?.jsonPrimitive?.contentOrNull
            ?.let { throw FallaIa.Bloqueado(it) }
        val c = (o["candidates"] as? JsonArray)?.firstOrNull()?.jsonObject ?: throw FallaIa.Rara("sin respuesta")
        val fin = c["finishReason"]?.jsonPrimitive?.contentOrNull ?: "STOP"
        val texto = c["content"]?.jsonObject?.get("parts")?.jsonArray.orEmpty()
            .map { it.jsonObject }
            .filter { it["thought"]?.jsonPrimitive?.contentOrNull != "true" }
            .mapNotNull { it["text"]?.jsonPrimitive?.contentOrNull }
            .joinToString("")
        when (fin) {
            "STOP" -> Unit
            "MAX_TOKENS" -> throw FallaIa.MuyLargo()
            "SAFETY", "PROHIBITED_CONTENT", "RECITATION", "BLOCKLIST", "SPII" -> throw FallaIa.Bloqueado(fin)
            else -> if (texto.isBlank()) throw FallaIa.Rara(fin)
        }
        return try {
            json.parseToJsonElement(limpiar(texto))
        } catch (_: Exception) {
            throw FallaIa.MuyLargo()
        }
    }

    private fun falla(codigo: Int, cuerpo: String): FallaIa {
        val msj = try {
            json.parseToJsonElement(cuerpo).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
        } catch (_: Exception) {
            null
        }.orEmpty()
        return when {
            codigo == 401 || codigo == 403 || "API_KEY_INVALID" in cuerpo || "API key" in msj -> FallaIa.ClaveInvalida()
            codigo == 429 -> FallaIa.Cupo()
            codigo >= 500 -> FallaIa.Ocupado()
            else -> FallaIa.Rara("$codigo ${msj.take(160)}".trim())
        }
    }

    /** Milisegundos a esperar si el límite es por minuto. Si es por día devuelve null. */
    private fun esperaCorta(cuerpo: String): Long? {
        if ("PerDay" in cuerpo) return null
        val s = Regex("\"retryDelay\"\\s*:\\s*\"(\\d+)(?:\\.\\d+)?s\"").find(cuerpo)?.groupValues?.get(1)?.toLong() ?: 20
        return if (s > 90) null else (s + 1) * 1000
    }

    companion object {
        val cliente: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(3, TimeUnit.MINUTES)
            .readTimeout(6, TimeUnit.MINUTES)
            .build()

        /** Se queda con los Flash de texto, del más nuevo al más viejo, y aparte los Flash-Lite. */
        fun elegir(nombres: List<String>): Modelos {
            val re = Regex("gemini-(\\d+(?:\\.\\d+)?)-flash(-lite)?")
            val exactos = nombres.mapNotNull { re.matchEntire(it) }
                .sortedByDescending { it.groupValues[1].toDouble() }
            val buenos = exactos.filter { it.groupValues[2].isEmpty() }.map { it.value }
            val livianos = exactos.filter { it.groupValues[2].isNotEmpty() }.map { it.value }
            fun con(alias: String, l: List<String>) =
                (listOfNotNull(alias.takeIf { it in nombres }) + l).take(3).ifEmpty { listOf(alias) }
            return Modelos(con("gemini-flash-latest", buenos), con("gemini-flash-lite-latest", livianos))
        }

        fun limpiar(t: String): String {
            val s = t.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            return s.ifEmpty { throw IOException("vacío") }
        }
    }
}
