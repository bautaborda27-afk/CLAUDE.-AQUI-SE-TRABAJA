package app.algrano.exportar

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import app.algrano.R
import app.algrano.datos.Almacen
import java.io.File

enum class Formato(val titulo: String, val detalle: String, val mime: String) {
    DOCUMENTO_IA("Documento para IA", "Para darle como fuente a ChatGPT, Claude, Gemini o NotebookLM", "text/markdown"),
    PDF("Resumen en PDF", "Lo importante y el mapa, listo para imprimir", "application/pdf"),
    MAPA("Mapa mental", "Una imagen para mandar o pegar en un trabajo", "image/png"),
    AUDIO("Audio", "La grabación completa", "audio/mp4"),
}

/** Genera los archivos y los manda a otra app o a Descargas. Usar fuera del hilo principal. */
class Compartir(private val ctx: Context, private val almacen: Almacen) {
    private val salida get() = File(ctx.cacheDir, "compartir").apply { mkdirs() }
    private fun letra(id: Int): Typeface = ResourcesCompat.getFont(ctx, id) ?: Typeface.DEFAULT

    fun fuente(id: String): Fuente? {
        val s = almacen.sesion(id) ?: return null
        return Fuente(s, almacen.analisis(id) ?: return null, almacen.transcripcion(id))
    }

    fun textoIa(ids: List<String>) = DocumentoIa.crear(ids.mapNotNull(::fuente))

    fun generar(id: String, f: Formato): File? {
        salida.listFiles()?.forEach { if (System.currentTimeMillis() - it.lastModified() > 86_400_000) it.delete() }
        val x = fuente(id) ?: return null
        val nombre = nombre(x.sesion.titulo ?: x.analisis.titulo)
        return when (f) {
            Formato.DOCUMENTO_IA -> File(salida, "$nombre (para IA).md").apply { writeText(textoIa(listOf(id))) }
            Formato.PDF -> File(salida, "$nombre.pdf").also {
                ResumenPdf(letra(R.font.sansita_700), letra(R.font.asap_400), letra(R.font.asap_600))
                    .crear(x, mapa(x, true).takeIf { _ -> x.analisis.mapa.hijos.isNotEmpty() }, it)
            }
            Formato.MAPA -> File(salida, "$nombre (mapa).png").also { a ->
                a.outputStream().use { mapa(x, true).imagen().compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            Formato.AUDIO -> almacen.audioFinal(id).takeIf { it.exists() }?.copyTo(File(salida, "$nombre.m4a"), overwrite = true)
        }
    }

    fun generarJuntas(ids: List<String>): File =
        File(salida, "${ids.size} fuentes (para IA).md").apply { writeText(textoIa(ids)) }

    private fun mapa(x: Fuente, abierto: Boolean) =
        MapaMental(x.analisis.mapa, abierto, MAPA_CLARO, letra(R.font.sansita_700), letra(R.font.asap_500))

    fun mandar(f: File, mime: String) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.archivos", f)
        val i = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, f.nameWithoutExtension).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        i.clipData = android.content.ClipData.newRawUri(null, uri)
        ctx.startActivity(Intent.createChooser(i, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    @RequiresApi(29)
    fun aDescargas(f: File, mime: String) {
        val r = ctx.contentResolver
        val uri = r.insert(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, f.name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Al Grano")
            },
        ) ?: error("No pude guardar en Descargas")
        r.openOutputStream(uri)!!.use { o -> f.inputStream().use { it.copyTo(o) } }
    }

    companion object {
        val PUEDE_DESCARGAR = Build.VERSION.SDK_INT >= 29

        private fun nombre(t: String) = t.replace(Regex("[\\\\/:*?\"<>|\\n]"), " ").trim().take(60).ifEmpty { "Al Grano" }

        /** Maíces de colores: amarillo, colorado, morado, chala, azul, anaranjado. */
        val RAMAS = listOf(0xFFF6B800, 0xFFA8321F, 0xFF5B2A5E, 0xFF4C7A3F, 0xFF2F4E7C, 0xFFDD6B1F).map { it.toInt() }
        private val TEXTO_RAMAS = listOf(0xFF16281C, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF16281C).map { it.toInt() }
        val MAPA_CLARO = MapaMental.Colores(
            tinta = 0xFF16281C.toInt(), fondo = 0xFFFAFCF4.toInt(), centro = 0xFF16281C.toInt(),
            textoCentro = 0xFFFFFFFF.toInt(), ramas = RAMAS, textoRama = TEXTO_RAMAS,
        )
        val MAPA_OSCURO = MapaMental.Colores(
            tinta = 0xFFEDF2DF.toInt(), fondo = 0xFF0F1A12.toInt(), centro = 0xFFEDF2DF.toInt(), textoCentro = 0xFF16281C.toInt(),
            ramas = listOf(0xFFFFC933, 0xFFE0705A, 0xFFB98ABF, 0xFF8FBF7D, 0xFF86A6DB, 0xFFF08F4C).map { it.toInt() },
            textoRama = List(6) { 0xFF16281C.toInt() },
        )
    }
}
