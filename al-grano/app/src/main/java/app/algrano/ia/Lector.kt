package app.algrano.ia

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.io.IOException

/** Saca el texto de los PDF y prepara las fotos para que la IA las lea. Todo en el teléfono. */
class Lector(private val ctx: Context) {
    class NoSePuede(m: String) : IOException(m)

    /** El texto de un PDF, o null si es un escaneo (páginas que son fotos). */
    fun textoPdf(f: File): String? = try {
        PDFBoxResourceLoader.init(ctx)
        PDDocument.load(f).use { d ->
            val t = PDFTextStripper().apply { sortByPosition = true }.getText(d)
            t.takeIf { it.count(Char::isLetter) > 60 * d.numberOfPages }
        }
    } catch (_: Exception) {
        null // dañado, con clave o raro: se prueba mirándolo como fotos
    }

    fun paginas(f: File, carpeta: File): List<File> = try {
        PdfRenderer(ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)).use { r ->
            if (r.pageCount > MAXIMO) throw NoSePuede("Ese PDF está escaneado y tiene ${r.pageCount} páginas. Puedo leer hasta $MAXIMO por vez.")
            List(r.pageCount) { i ->
                r.openPage(i).use { p ->
                    val e = LADO / maxOf(p.width, p.height).toFloat()
                    val b = Bitmap.createBitmap((p.width * e).toInt(), (p.height * e).toInt(), Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
                    p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    guardar(b, File(carpeta, "${f.name}_$i.jpg"))
                }
            }
        }
    } catch (_: SecurityException) {
        throw NoSePuede("Ese PDF tiene clave. Sacásela y probá de nuevo.")
    } catch (e: IOException) {
        throw e as? NoSePuede ?: NoSePuede("Ese PDF está dañado y no lo pude abrir.")
    }

    /** Derecha y de un tamaño razonable. */
    fun foto(f: File, carpeta: File): File {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        val grande = maxOf(o.outWidth, o.outHeight)
        val b = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply {
            inSampleSize = generateSequence(1) { it * 2 }.first { grande / (it * 2) < LADO }
        }) ?: throw NoSePuede("No pude abrir esa imagen.")
        val giro = when (ExifInterface(f.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 0)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        val e = minOf(1f, LADO / maxOf(b.width, b.height).toFloat())
        val m = Matrix().apply { postScale(e, e); postRotate(giro) }
        return guardar(Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true), File(carpeta, "${f.name}.jpg"))
    }

    private fun guardar(b: Bitmap, f: File): File {
        f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return f
    }

    private companion object {
        const val LADO = 1600
        const val MAXIMO = 30
    }
}
