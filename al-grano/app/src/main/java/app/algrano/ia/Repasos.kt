package app.algrano.ia

import app.algrano.datos.Punto
import app.algrano.datos.Tarea
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Lo que un modelo chico hace mal y el código hace bien: no repetir, calcular fechas y cerrar llaves.

private fun String.llano() = Normalizer.normalize(lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

object Repetidos {
    private val VACIAS = setOf("para", "que", "los", "las", "una", "uno", "con", "del", "por", "como", "esta", "este", "tiene", "sobre", "hacer", "persona")

    /** "Pagarle" y "pagárselos" son "pagar". */
    private val PEGADO = Regex("(?<=[aei]r)(me|te|se|nos)?(l[aeo]s?)?$")

    private fun palabras(t: String) = Regex("[a-z0-9]{3,}").findAll(t.llano()).map { it.value }.filter { it !in VACIAS }
        .map { it.replace(PEGADO, "").trimEnd('s').take(7) }.toSet()

    fun raiz(t: String) = palabras(t).sorted().joinToString(" ").ifEmpty { t.llano() }

    /** Qué parte de lo que dice el más corto ya está en el otro, de 0 a 1. */
    fun parecido(a: String, b: String): Double {
        val x = palabras(a)
        val y = palabras(b)
        val menor = minOf(x.size, y.size)
        return if (menor < 2) (if (x == y) 1.0 else 0.0) else x.intersect(y).size.toDouble() / menor
    }

    fun tareas(l: List<Tarea>): List<Tarea> = l.fold(mutableListOf()) { r, t ->
        val i = r.indexOfFirst { o ->
            val cerca = o.seg != null && t.seg != null && t.seg - o.seg in -60..60
            parecido(o.texto, t.texto) >= if (cerca) .66 else .85
        }
        if (i < 0) r += t
        else {
            // "¿Lo terminás vos?" y "sí, el viernes" son la misma tarea: vale lo que dijo el que la hace.
            val o = r[i]
            val otro = o.responsable != null && t.responsable != null && o.responsable != t.responsable
            r[i] = Tarea(
                if (t.texto.length > o.texto.length) t.texto else o.texto, if (otro) t.responsable else o.responsable ?: t.responsable,
                if (otro) t.fecha ?: o.fecha else o.fecha ?: t.fecha, o.urgente || t.urgente, o.seg ?: t.seg,
            )
        }
        r
    }

    fun puntos(l: List<Punto>, vistos: List<Punto>): List<Punto> = l.fold(mutableListOf()) { r, p ->
        val i = r.indexOfFirst { parecido(it.texto, p.texto) >= .7 }
        if (i >= 0) { if (p.texto.length > r[i].texto.length) r[i] = Punto(p.texto, r[i].seg ?: p.seg) }
        else if (vistos.none { parecido(it.texto, p.texto) >= if (it.seg != null && it.seg == p.seg) .6 else .8 }) r += p
        r
    }
}

object Fechas {
    /** "El jueves catorce" ya dice qué día es. */
    private val NUMERO = Regex("\\b(primero|uno|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez|once|doce|trece|catorce|quince|dieci\\w+|veint\\w+|treinta)\\b")
    private val HORA = Regex("\\ba las? (\\d[\\d:.]*|\\w+)( y \\w+)?")
    private val DIAS = listOf("domingo", "lunes", "martes", "miercoles", "jueves", "viernes", "sabado")

    /** "El viernes" no dice nada un mes después: le agrega qué día era. */
    fun concretar(cuando: String, creada: Long): String {
        val d = dia(cuando, creada) ?: return cuando
        return "$cuando (${SimpleDateFormat("d/M", Locale("es", "AR")).format(Date(d))})"
    }

    fun urge(cuando: String, creada: Long): Boolean {
        if (Regex("\\b(urgente|ya mismo|cuanto antes|lo antes posible)\\b").containsMatchIn(cuando.llano())) return true
        val d = dia(cuando, creada) ?: return false
        return d - creada < 2 * 86_400_000L
    }

    private fun dia(cuando: String, creada: Long): Long? {
        val t = cuando.llano().replace(HORA, " ")
        if (Regex("\\d|semana|cada|todos|mes|siguiente|apenas|si ").containsMatchIn(t) || NUMERO.containsMatchIn(t)) return null
        val c = Calendar.getInstance().apply { timeInMillis = creada }
        val dia = DIAS.indexOfFirst { Regex("\\b$it\\b").containsMatchIn(t) }
        val suma = when {
            Regex("\\bpasado manana\\b").containsMatchIn(t) -> 2
            dia >= 0 -> ((dia + 1 - c.get(Calendar.DAY_OF_WEEK) + 7) % 7).let { if (it == 0) 7 else it }
            Regex("\\bmanana\\b").containsMatchIn(t) -> 1
            Regex("\\bhoy\\b").containsMatchIn(t) -> 0
            else -> return null
        }
        return c.apply { add(Calendar.DAY_OF_YEAR, suma) }.timeInMillis
    }
}

/** Si la respuesta se cortó por larga, se queda con todo lo que llegó completo y cierra lo que quedó abierto. */
object Roto {
    fun arreglar(x: String): String {
        val abiertos = ArrayDeque<Char>()
        var enTexto = false
        var escape = false
        var corte = -1
        var cierre = ""
        x.forEachIndexed { i, ch ->
            if (enTexto) {
                if (escape) escape = false else if (ch == '\\') escape = true else if (ch == '"') enTexto = false
                return@forEachIndexed
            }
            when (ch) {
                '"' -> enTexto = true
                '{' -> abiertos += '}'
                '[' -> abiertos += ']'
                '}', ']' -> {
                    abiertos.removeLastOrNull()
                    if (abiertos.isEmpty()) return x.substring(x.indexOfFirst { it == '{' || it == '[' }, i + 1)
                    corte = i + 1
                    cierre = abiertos.reversed().joinToString("")
                }
            }
        }
        return if (corte < 0) x else x.substring(x.indexOfFirst { it == '{' || it == '[' }, corte) + cierre
    }
}
