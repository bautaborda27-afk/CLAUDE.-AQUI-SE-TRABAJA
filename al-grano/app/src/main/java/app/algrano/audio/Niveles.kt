package app.algrano.audio

import java.io.File

/** Volumen del audio, un byte (0..255) cada 100 ms. Sirve para dibujar la tira y elegir dónde cortar. */
object Niveles {
    const val POR_SEGUNDO = 10
    const val PISO_DB = 72
    /** Por debajo de esto (unos -66 dB) no hay nadie hablando, ni lejos del teléfono. */
    const val SILENCIO = 21

    fun leer(f: File): ByteArray = if (f.exists()) f.readBytes() else ByteArray(0)

    /**
     * Parte el audio en tramos de hasta [maximo] segundos, cortando en el momento más callado
     * del último minuto y medio para no partir una frase al medio.
     */
    fun cortes(niveles: ByteArray, duracion: Double, maximo: Int = 600, ventana: Int = 90): List<Pair<Double, Double>> {
        val r = mutableListOf<Pair<Double, Double>>()
        var ini = 0.0
        while (duracion - ini > maximo * 1.2) {
            val fin = masCallado(niveles, ini + maximo - ventana, ini + maximo)
            r += ini to fin
            ini = fin
        }
        if (duracion > ini) r += ini to duracion
        return r
    }

    private fun masCallado(n: ByteArray, desde: Double, hasta: Double): Double {
        val a = (desde * POR_SEGUNDO).toInt()
        val b = (hasta * POR_SEGUNDO).toInt().coerceAtMost(n.size)
        if (b - a < 10) return hasta
        var mejor = b
        var minimo = Int.MAX_VALUE
        for (i in a + 2 until b - 2) {
            var s = 0
            for (k in -2..2) s += n[i + k].toInt() and 0xFF
            if (s <= minimo) { minimo = s; mejor = i }
        }
        return mejor.toDouble() / POR_SEGUNDO
    }

    fun callado(n: ByteArray, ini: Double, fin: Double): Boolean {
        val a = (ini * POR_SEGUNDO).toInt().coerceIn(0, n.size)
        val b = (fin * POR_SEGUNDO).toInt().coerceIn(a, n.size)
        if (b == a) return false
        val fuertes = (a until b).count { (n[it].toInt() and 0xFF) > SILENCIO }
        return fuertes < (b - a) * 0.004
    }

    /** Resume los niveles en [n] valores para dibujar. */
    fun onda(niveles: ByteArray, n: Int): List<Int> {
        if (niveles.isEmpty()) return emptyList()
        return List(n) { i ->
            val a = (i.toLong() * niveles.size / n).toInt()
            val b = ((i + 1L) * niveles.size / n).toInt().coerceIn(a + 1, maxOf(a + 1, niveles.size)).coerceAtMost(niveles.size)
            if (a >= b) 0 else {
                var s = 0L
                var max = 0
                for (k in a until b) { val v = niveles[k].toInt() and 0xFF; s += v; if (v > max) max = v }
                ((s / (b - a)).toInt() + max) / 2
            }
        }
    }
}
