package app.algrano.ia

import app.algrano.datos.Modo
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Todo lo que se le pide a la IA, en un solo lugar para poder afinarlo. Es un modelo chico, así que
 * se le hacen preguntas cortas, de a una. Lo de descartar va al final a propósito: si se pregunta
 * antes, después se olvida de tareas que estaban en renglones dudosos.
 */
object Instrucciones {
    fun sistema(modo: Modo, documento: Boolean): String {
        val (oficio, que) = when {
            modo == Modo.CLASE && documento -> "Sos un asistente que arma apuntes para estudiar en Argentina." to "el material"
            modo == Modo.CLASE -> "Sos un asistente que arma apuntes para estudiar a partir de clases grabadas en Argentina." to "la clase"
            documento -> "Sos un asistente que ordena documentos y apuntes en Argentina." to "el material"
            modo == Modo.IDEA -> "Sos un asistente que ordena ideas dichas en voz alta y grabadas en Argentina." to "lo que se dijo"
            else -> "Sos un asistente que ordena charlas de trabajo grabadas en Argentina." to "la charla"
        }
        return "$oficio Te paso $que en renglones numerados y después te hago preguntas de a una. Usá solamente lo que ${if (documento) "dice ahí" else "se dijo"}. " +
            "Copiá bien los números y los nombres. No inventes ni repitas. Escribí en español claro y corto."
    }

    fun tareas(modo: Modo): String = if (modo == Modo.CLASE) """
        ¿Qué tienen que hacer los alumnos para otro día? Solo pruebas, entregas, lecturas, trabajos y cosas para traer. No pongas órdenes del momento, como guardar el celular o sentarse, ni lo que se explica en la clase.
        - "renglon": el número del renglón donde se dice.
        - "que": empezá con un verbo en infinitivo y poné todos los datos: capítulo, páginas, tema. Tiene que entenderse solo.
        - "cuando": para qué día es, tal como se dijo, o vacío.
        Por ejemplo, "para el lunes lean el cuento y traigan la carpeta" son dos cosas: "leer el cuento" y "traer la carpeta", las dos con "cuando": "el lunes". Y "el 8 hay prueba de verbos" es "estudiar los verbos para la prueba", con "cuando": "el 8".
        Si no hay nada para hacer, dejá la lista vacía.
    """.trimIndent() else """
        ¿Qué quedó en hacer cada uno? Recorré todo de principio a fin y anotá cada cosa que alguien dice que va a hacer ("lo pago", "le escribo", "lo pongo", "firmo", "lo termino") o que le piden y acepta.
        - "renglon": el número del renglón donde lo dice.
        - "quien": el que lo va a hacer, tal como figura en el renglón, o vacío si no se sabe.
        - "que": empezá con un verbo en infinitivo y completá a quién, qué y cuánto, mirando los renglones de antes. Tiene que entenderse sin leer lo demás. Mal: "pagarlo". Bien: "pagarle al electricista los 50 mil pesos que faltan".
        - "cuando": el plazo que se dijo, o vacío.
        Cada cosa va una sola vez. No pongas chistes, ni preguntas, ni cosas que ya se decidieron y nadie tiene que hacer. Si no hay nada para hacer, dejá la lista vacía.
    """.trimIndent()

    val puntos = """
        Sin repetir las tareas ni contar los chistes:
        - "decisiones": lo que se acordó o se resolvió, cada cosa una sola vez.
        - "avisos": lo que conviene tener en cuenta: obligaciones, riesgos, fechas, precios y datos importantes.
        - "dudas": lo que quedó sin resolver.
    """.trimIndent()

    val estudio = """
        Para estudiar, sin contar los chistes:
        - "conceptos": cada término, persona o hecho importante, con su definición completa según el material.
        - "avisos": lo que hay que saber para rendir: cuándo es la prueba, qué entra, qué errores evitar. Nada más que eso.
        - "repaso": preguntas como las de un examen, con su respuesta correcta.
    """.trimIndent()

    val temas = """
        Separá todo el contenido, desde el principio hasta el final, en tres a siete temas grandes. Lo que está relacionado va junto en un solo tema. No cuentes los chistes. Para cada tema: el renglón donde empieza, un título corto, una explicación de dos o tres oraciones que se entienda sin haber estado, y los datos puntuales en "puntos".
    """.trimIndent()

    val cierre = """
        Para terminar:
        - "titulo": de tres a siete palabras que digan de qué se trató.
        - "resumen": tres o cuatro oraciones con lo más importante.
        - "mapa": un mapa mental. Cada rama es un tema de una a cuatro palabras, y sus ideas son frases de dos a seis palabras con el dato concreto.
    """.trimIndent()

    val revision = """
        Clasificá cada cosa de esa lista. Es PENDIENTE si alguien la tiene que hacer más adelante. Es RESUELTO si era una pregunta, una opinión o una decisión que ya se tomó y no hay nada más que hacer. Es CHISTE si se dijo en broma.
    """.trimIndent()

    val jodas = """
        Última pregunta. Clasificá cada renglón que te nombro. Es JODA si es solo un chiste, una cargada, una excusa por llegar tarde, charla de tránsito, fútbol, comida o mate, un saludo o una despedida. Es SERIO si tiene algún dato, tarea, fecha, precio, decisión, pregunta o duda del tema, aunque también tenga un chiste.
    """.trimIndent()

    const val LEER_FOTO = "Copiá todo el texto que se ve en la foto, en orden, tal como está escrito. No agregues comentarios. Si además hay un dibujo o un esquema, explicalo en una oración. Si no hay texto, contá en una oración qué se ve."

    fun marcados(renglones: List<Int>) =
        if (renglones.isEmpty()) "" else "\nEl usuario marcó como importantes los renglones ${renglones.joinToString(", ")}: lo que dicen tiene que aparecer sí o sí."

    // Las formas de las respuestas.

    val formaTareas get() = objeto("tareas" to lista(objeto("renglon" to ENTERO, "quien" to TEXTO, "que" to largo(18), "cuando" to TEXTO), 14))
    val formaTareasClase get() = objeto("tareas" to lista(objeto("renglon" to ENTERO, "que" to largo(18), "cuando" to TEXTO), 8))
    val formaPuntos get() = objeto("decisiones" to lista(PUNTO, 8), "avisos" to lista(PUNTO, 9), "dudas" to lista(PUNTO, 5))
    /** [repaso] es lo mínimo que se pide, según el largo: de un parrafito no salen seis preguntas. */
    fun formaEstudio(repaso: Int) = objeto(
        "conceptos" to lista(objeto("termino" to TEXTO, "definicion" to TEXTO), 12, repaso),
        "avisos" to lista(PUNTO, 5),
        "repaso" to lista(objeto("pregunta" to TEXTO, "respuesta" to TEXTO), 8, repaso),
    )
    val formaTemas get() = objeto(
        "temas" to lista(objeto("renglon" to ENTERO, "titulo" to TEXTO, "explicacion" to TEXTO, "puntos" to lista(TEXTO, 6)), 8, 1),
    )
    val formaCierre get() = objeto(
        "titulo" to TEXTO, "resumen" to TEXTO, "mapa" to lista(objeto("rama" to TEXTO, "ideas" to lista(TEXTO, 5, 1)), 7, 2),
    )
    fun formaRevision(cuantas: Int) = Forma.Patron((0 until cuantas).joinToString(" ") { "${letra(it)}=(PENDIENTE|RESUELTO|CHISTE)" })

    /** Las listas van con letras para que no se confundan con los renglones. */
    fun letra(i: Int) = 'A' + i
    fun formaJodas(renglones: List<Int>) = Forma.Patron(renglones.joinToString(" ") { "$it=(SERIO|JODA)" })

    private val TEXTO = JsonObject(mapOf("type" to JsonPrimitive("string")))
    private val ENTERO = JsonObject(mapOf("type" to JsonPrimitive("integer")))
    private val PUNTO = crudo("renglon" to ENTERO, "texto" to TEXTO)

    private fun largo(minimo: Int) = buildJsonObject { put("type", "string"); put("minLength", minimo) }

    private fun crudo(vararg p: Pair<String, JsonObject>) = buildJsonObject {
        put("type", "object")
        put("properties", JsonObject(p.toMap()))
        put("required", buildJsonArray { p.forEach { add(JsonPrimitive(it.first)) } })
        put("additionalProperties", false)
    }

    private fun lista(de: JsonObject, maximo: Int, minimo: Int = 0) = buildJsonObject {
        put("type", "array")
        put("items", de)
        if (minimo > 0) put("minItems", minimo)
        put("maxItems", maximo)
    }

    private fun lista(de: Forma.Json, maximo: Int, minimo: Int = 0) =
        lista(app.algrano.datos.json.parseToJsonElement(de.esquema) as JsonObject, maximo, minimo)

    private fun objeto(vararg p: Pair<String, JsonObject>) = Forma.Json(crudo(*p).toString())
}

fun reloj(seg: Int): String {
    val h = seg / 3600
    val m = seg / 60 % 60
    val s = seg % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
