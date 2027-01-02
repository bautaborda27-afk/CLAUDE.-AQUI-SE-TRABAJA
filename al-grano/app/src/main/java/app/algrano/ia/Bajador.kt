package app.algrano.ia

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

/** Baja un archivo grande y, si se corta, sigue desde donde quedó. */
class Bajador(private val http: OkHttpClient = OkHttpClient()) {
    class Rota : IOException("El archivo llegó dañado. Lo bajo de nuevo.")

    fun bajar(url: String, parcial: File, bytes: Long, seguir: () -> Unit, avance: (Long) -> Unit) {
        if (parcial.length() > bytes) parcial.delete()
        if (parcial.length() == bytes) return
        val desde = parcial.length()
        val pedido = Request.Builder().url(url).apply { if (desde > 0) header("Range", "bytes=$desde-") }.build()
        http.newCall(pedido).execute().use { r ->
            if (r.code == 416) { parcial.delete(); throw Rota() }
            if (!r.isSuccessful) throw IOException("El servidor respondió ${r.code}")
            // Si el servidor ignoró el pedido de seguir, manda todo de nuevo desde cero.
            var n = if (r.code == 206) desde else 0
            FileOutputStream(parcial, r.code == 206).use { sale ->
                val b = ByteArray(1 shl 17)
                val entra = r.body.byteStream()
                while (true) {
                    seguir()
                    val k = entra.read(b)
                    if (k < 0) break
                    sale.write(b, 0, k)
                    n += k
                    avance(n)
                }
            }
            if (n < bytes) throw IOException("Se cortó la conexión")
        }
    }

    fun igual(f: File, sha256: String, seguir: () -> Unit): Boolean {
        val d = MessageDigest.getInstance("SHA-256")
        val b = ByteArray(1 shl 18)
        f.inputStream().use { e ->
            while (true) {
                seguir()
                val k = e.read(b)
                if (k < 0) break
                d.update(b, 0, k)
            }
        }
        return d.digest().joinToString("") { "%02x".format(it) } == sha256
    }
}
