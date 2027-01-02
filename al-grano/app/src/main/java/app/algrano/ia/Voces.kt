package app.algrano.ia

import app.algrano.datos.Segmento
import kotlin.math.sqrt

/** Decide cuántas personas hablan y cuál dijo cada cosa, comparando las huellas de voz. */
object Voces {
    const val HZ = 16_000
    /** Qué tan distintas tienen que ser dos voces para contarlas como dos personas. Medido con voces argentinas. */
    private const val DISTANCIA = .55f
    private const val MUESTRA = 900
    private const val LARGO_SEGMENTO = 260

    /** Número de persona (desde 0, por orden de aparición) de cada frase. */
    fun agrupar(f: List<Frase>): IntArray {
        val buenas = f.indices.filter { f[it].fin - f[it].ini >= 1.5 && f[it].voz.isNotEmpty() }
        if (buenas.isEmpty()) return IntArray(f.size)
        // Con muchas horas se agrupa una muestra pareja, y el resto va a la voz más parecida.
        val paso = (buenas.size + MUESTRA - 1) / MUESTRA
        val l = buenas.filterIndexed { i, _ -> i % paso == 0 }
        val v = l.map { normal(f[it].voz) }

        val grupos = l.indices.associateWithTo(LinkedHashMap()) { mutableListOf(it) }
        val d = Array(l.size) { a -> FloatArray(l.size) { b -> if (a == b) Float.MAX_VALUE else 1 - punto(v[a], v[b]) } }
        while (grupos.size > 1) {
            val vivos = grupos.keys.toIntArray()
            var mejor = Float.MAX_VALUE
            var x = 0
            var y = 0
            for (i in vivos.indices) for (j in i + 1 until vivos.size) {
                val q = d[vivos[i]][vivos[j]]
                if (q < mejor) { mejor = q; x = vivos[i]; y = vivos[j] }
            }
            if (mejor > DISTANCIA) break
            val nx = grupos.getValue(x).size
            val ny = grupos.getValue(y).size
            for (k in vivos) if (k != x && k != y) {
                val q = (nx * d[x][k] + ny * d[y][k]) / (nx + ny)
                d[x][k] = q
                d[k][x] = q
            }
            grupos.getValue(x) += grupos.remove(y)!!
        }

        fun dura(i: Int) = (f[l[i]].fin - f[l[i]].ini).toFloat()
        val todos = grupos.values.map { g -> g.sumOf { dura(it).toDouble() } to g }
        // Una tos o una voz de la tele no es una persona más: hace falta que hable un rato.
        val piso = maxOf(4.0 / paso, todos.sumOf { it.first } * .02)
        val centros = (todos.filter { it.first >= piso }.ifEmpty { listOf(todos.maxBy { it.first }) }).map { (_, g) ->
            val c = FloatArray(v[0].size)
            g.forEach { i -> val p = dura(i); for (k in c.indices) c[k] += v[i][k] * p }
            normal(c)
        }
        var previa = 0
        val crudo = IntArray(f.size) { i ->
            val h = f[i].voz
            if (h.size == centros[0].size) { val n = normal(h); previa = centros.indices.maxBy { punto(n, centros[it]) } }
            previa
        }
        val orden = LinkedHashMap<Int, Int>()
        crudo.forEach { orden.getOrPut(it) { orden.size } }
        return IntArray(f.size) { orden.getValue(crudo[it]) }
    }

    /** Arma las intervenciones: junta las frases seguidas de una misma persona. */
    fun repartir(f: List<Frase>): List<Segmento> {
        val quien = agrupar(f)
        val r = mutableListOf<Segmento>()
        var fin = 0.0
        f.forEachIndexed { i, x ->
            val p = "Persona ${quien[i] + 1}"
            val u = r.lastOrNull()
            if (u != null && u.quien == p && u.texto.length < LARGO_SEGMENTO && x.ini - fin < 20)
                r[r.size - 1] = u.copy(texto = u.texto + " " + x.texto)
            else r += Segmento(x.ini.toInt(), p, x.texto)
            fin = x.fin
        }
        return r
    }

    private fun normal(b: ByteArray) = normal(FloatArray(b.size) { b[it].toFloat() })

    private fun normal(v: FloatArray): FloatArray {
        val n = sqrt(v.sumOf { (it * it).toDouble() }).toFloat().coerceAtLeast(1e-6f)
        return FloatArray(v.size) { v[it] / n }
    }

    private fun punto(a: FloatArray, b: FloatArray): Float {
        var s = 0f
        for (i in a.indices) s += a[i] * b[i]
        return s
    }
}
