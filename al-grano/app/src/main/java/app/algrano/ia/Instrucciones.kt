package app.algrano.ia

import app.algrano.datos.Modo
import app.algrano.datos.Segmento
import app.algrano.datos.json
import kotlinx.serialization.json.JsonElement
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Todo lo que se le pide a la IA, en un solo lugar para poder afinarlo. */
object Instrucciones {
    val transcribir = """
        Transcribís grabaciones de audio hechas con un celular apoyado en una mesa: reuniones, clases, charlas.
        Suelen ser en español rioplatense, con gente que se pisa al hablar.

        Reglas:
        - Escribí lo que se dice, en el idioma en que se dice. No traduzcas, no resumas, no completes lo que no se entiende.
        - Si una palabra no se entiende, poné [inaudible]. Si no habla nadie, devolvé la lista vacía. Nunca inventes diálogo.
        - Sacá muletillas repetidas y tartamudeos, pero no cambies las palabras importantes, los números ni los nombres.
        - Armá un segmento por intervención. Si alguien habla mucho rato, cortá un segmento nuevo cada 30 a 60 segundos.
        - "inicio" es el momento en que empieza el segmento dentro de ESTE audio, en formato MM:SS.
        - "quien" es la persona que habla: su nombre si en la charla queda claro, y si no "Persona 1", "Persona 2", etc. Usá siempre la misma etiqueta para la misma voz.
        - "joda" es true si ese segmento no aporta al tema: chistes, cargadas, chismes, fútbol, pedir comida, saludos, ruido. Es false si aporta algo, aunque esté dicho en broma. Ante la duda, false.
    """.trimIndent()

    fun pedidoTranscripcion(parte: Int, partes: Int, previos: List<Segmento>): String = buildString {
        append("Transcribí este audio.")
        if (partes > 1) append(" Es la parte ${parte + 1} de $partes de una misma grabación.")
        if (previos.isNotEmpty()) {
            append("\n\nAsí terminó la parte anterior. Usalo solo para mantener los mismos nombres, no lo repitas:\n")
            previos.forEach { append("${it.quien}: ${it.texto.takeLast(300)}\n") }
        }
    }

    val esquemaTranscripcion: JsonElement = json.parseToJsonElement(
        """
        {"type":"object","required":["segmentos"],"properties":{"segmentos":{"type":"array","items":{
          "type":"object","required":["inicio","quien","texto","joda"],
          "properties":{
            "inicio":{"type":"string","description":"MM:SS desde el comienzo de este audio"},
            "quien":{"type":"string"},
            "texto":{"type":"string"},
            "joda":{"type":"boolean"}}}}}}
        """,
    )

    fun analizar(modo: Modo): String = """
        Separás el grano de la paja. Recibís ${if (modo == Modo.CLASE) "una clase o un material de estudio" else "una conversación o un material"} y te quedás solo con lo que sirve.

        Reglas para todo:
        - Escribí en español claro y directo, tuteando de vos, aunque el original esté en otro idioma.
        - Solo lo que está en el material. Si algo no se dijo, no lo pongas. Una lista vacía es una respuesta correcta.
        - Dejá afuera chistes, cargadas, chismes y charla de relleno. Si entre las jodas hay algo serio (una fecha, un compromiso, un número), rescatalo.
        - Cada punto tiene que entenderse solo, sin haber estado ahí: con nombres, números y fechas concretas.
        - No repitas lo mismo en dos secciones. Una tarea va en tareas, no también en decisiones.
        - "momento" es la marca [MM:SS] o [H:MM:SS] de la línea donde se dice. Si el material no tiene marcas, dejalo vacío.
        - Las fechas relativas ("el viernes", "la semana que viene") pasalas a fecha concreta usando la fecha de la grabación.

        Secciones:
        - titulo: de 3 a 7 palabras, específico. "Presupuesto del local con Lucas", no "Reunión de trabajo".
        - resumen: ${resumen(modo)}
        - participantes: nombres o etiquetas de quienes hablan. Vacío si no hay conversación.
        - tareas: lo que alguien quedó en hacer. "texto" empieza con un verbo en infinitivo. "responsable" y "fecha" solo si se dijeron. "urgente" solo si se dijo que urge o vence en menos de 3 días.
        - decisiones: lo que quedó resuelto.
        - tenerEnCuenta: riesgos, condiciones, datos, precios, advertencias que conviene no olvidar.
        - dudas: preguntas que quedaron sin responder.
        - temas: ${temas(modo)}
        - conceptos: términos con su definición.${if (modo == Modo.CLASE) " Todos los que un profesor podría preguntar." else " Solo si aparece alguno que haga falta explicar."}
        - repaso: ${if (modo == Modo.CLASE) "de 6 a 12 preguntas de examen con su respuesta corta, de lo básico a lo difícil." else "vacío."}
        - descartado: hasta 5 frases cortas que digan qué dejaste afuera, para que el usuario confirme que no era importante. Ejemplo: "Cargadas por el partido del domingo".
        - mapa: mapa mental. "centro" en 1 a 4 palabras. De 3 a 7 ramas, cada una con 2 a 5 ideas, y cada idea con hasta 4 detalles. Textos de 1 a 7 palabras, sin punto final.
    """.trimIndent()

    private fun resumen(m: Modo) = when (m) {
        Modo.REUNION -> "de 2 a 4 oraciones. Primero qué se resolvió, después el contexto."
        Modo.CLASE -> "de 4 a 8 oraciones que expliquen de qué trata y cómo se conectan las ideas."
        Modo.IDEA -> "de 1 a 3 oraciones con la idea central, ordenada mejor de lo que fue dicha."
    }

    private fun temas(m: Modo) = when (m) {
        Modo.CLASE -> "un resumen para estudiar, en el orden de la clase. \"explicacion\" desarrolla el tema en uno o dos párrafos y \"puntos\" lista lo que hay que saber."
        else -> "los temas tratados. \"explicacion\" en una o dos oraciones y \"puntos\" con lo concreto."
    }

    fun pedidoAnalisis(creada: Long, transcripcion: String, marcas: List<Int>, conArchivos: Boolean): String = buildString {
        val f = SimpleDateFormat("EEEE d 'de' MMMM 'de' yyyy, HH:mm", Locale("es", "AR")).format(Date(creada))
        append("Fecha de ${if (conArchivos) "carga" else "la grabación"}: $f\n")
        if (marcas.isNotEmpty()) {
            append("El usuario tocó \"Marcar\" en estos momentos porque le parecieron importantes: ")
            append(marcas.joinToString(", ") { "[${reloj(it)}]" })
            append(". Lo que se dijo en el minuto anterior a cada marca tiene que aparecer sí o sí.\n")
        }
        if (conArchivos) append("El material está en los archivos adjuntos.\n")
        if (transcripcion.isNotBlank()) append("\nMaterial:\n").append(transcripcion)
    }

    /** La transcripción como la lee el modelo. Lo que parece joda va avisado, por si hay algo para rescatar. */
    fun comoTexto(t: List<Segmento>): String =
        t.joinToString("\n") { "[${reloj(it.ini)}] ${it.quien}: ${if (it.joda) "(parece joda) " else ""}${it.texto}" }

    private const val PUNTO = """{"type":"array","items":{"type":"object","required":["texto"],"properties":{"texto":{"type":"string"},"momento":{"type":"string"}}}}"""

    val esquemaAnalisis: JsonElement = json.parseToJsonElement(
        """
        {"type":"object",
         "required":["titulo","resumen","participantes","tareas","decisiones","tenerEnCuenta","dudas","temas","conceptos","repaso","descartado","mapa"],
         "properties":{
          "titulo":{"type":"string"},
          "resumen":{"type":"string"},
          "participantes":{"type":"array","items":{"type":"string"}},
          "tareas":{"type":"array","items":{"type":"object","required":["texto","urgente"],"properties":{
            "texto":{"type":"string"},"responsable":{"type":"string"},"fecha":{"type":"string"},
            "urgente":{"type":"boolean"},"momento":{"type":"string"}}}},
          "decisiones":$PUNTO,
          "tenerEnCuenta":$PUNTO,
          "dudas":$PUNTO,
          "temas":{"type":"array","items":{"type":"object","required":["titulo","explicacion","puntos"],"properties":{
            "titulo":{"type":"string"},"explicacion":{"type":"string"},
            "puntos":{"type":"array","items":{"type":"string"}},"momento":{"type":"string"}}}},
          "conceptos":{"type":"array","items":{"type":"object","required":["termino","definicion"],"properties":{
            "termino":{"type":"string"},"definicion":{"type":"string"}}}},
          "repaso":{"type":"array","items":{"type":"object","required":["pregunta","respuesta"],"properties":{
            "pregunta":{"type":"string"},"respuesta":{"type":"string"}}}},
          "descartado":{"type":"array","items":{"type":"string"}},
          "mapa":{"type":"object","required":["centro","ramas"],"properties":{
            "centro":{"type":"string"},
            "ramas":{"type":"array","items":{"type":"object","required":["texto","ideas"],"properties":{
              "texto":{"type":"string"},
              "ideas":{"type":"array","items":{"type":"object","required":["texto","detalles"],"properties":{
                "texto":{"type":"string"},
                "detalles":{"type":"array","items":{"type":"string"}}}}}}}}}}}}
        """,
    )
}

fun reloj(seg: Int): String {
    val h = seg / 3600
    val m = seg / 60 % 60
    val s = seg % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

/** Lee "MM:SS", "H:MM:SS" o con corchetes. Devuelve null si no es una hora. */
fun segundos(t: String?): Int? {
    val p = t?.trim()?.trim('[', ']')?.split(":")?.map { it.trim().substringBefore('.').toIntOrNull() ?: return null } ?: return null
    return if (p.size in 2..3) p.fold(0) { a, b -> a * 60 + b } else null
}
