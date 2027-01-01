package app.algrano.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Íconos de trazo, todos con el mismo grosor y puntas redondas. */
object Iconos {
    private fun trazo(nombre: String, vararg d: String, lleno: Boolean = false, espejo: Boolean = false): ImageVector =
        ImageVector.Builder(nombre, 24.dp, 24.dp, 24f, 24f, autoMirror = espejo).apply {
            d.forEach {
                addPath(
                    addPathNodes(it), fill = if (lleno) SolidColor(Color.Black) else null, stroke = SolidColor(Color.Black),
                    strokeLineWidth = 2.1f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val Mas = trazo("Mas", "M12 5v14", "M5 12h14")
    val Volver = trazo("Volver", "M19 12H5", "M11 6l-6 6 6 6", espejo = true)
    val Cerrar = trazo("Cerrar", "M6 6l12 12", "M18 6L6 18")
    val Compartir = trazo("Compartir", "M12 15V4", "M7.5 8L12 3.5 16.5 8", "M5 13v5a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-5")
    val Bajar = trazo("Bajar", "M12 4v11", "M7.5 11l4.5 4.5 4.5-4.5", "M5 20h14")
    val Opciones = trazo("Opciones", "M12 4.9a.6.6 0 1 1 0 1.2.6.6 0 0 1 0-1.2z", "M12 11.4a.6.6 0 1 1 0 1.2.6.6 0 0 1 0-1.2z", "M12 17.9a.6.6 0 1 1 0 1.2.6.6 0 0 1 0-1.2z", lleno = true)
    val Ajustes = trazo("Ajustes", "M4 7h9", "M19 7h1", "M16 4.5a2.5 2.5 0 1 1 0 5 2.5 2.5 0 0 1 0-5z", "M4 17h1", "M11 17h9", "M8 14.5a2.5 2.5 0 1 1 0 5 2.5 2.5 0 0 1 0-5z")
    val Seguir = trazo("Seguir", "M8 5.5v13l10.5-6.5z", lleno = true)
    val Pausa = trazo("Pausa", "M8.5 6v12", "M15.5 6v12")
    val Tilde = trazo("Tilde", "M5.5 12.5l4.2 4.2L18.5 8")
    val Marca = trazo("Marca", "M7 4h10v16l-5-3.8L7 20z")
    val Flecha = trazo("Flecha", "M9 6l6 6-6 6", espejo = true)
    val Abajo = trazo("Abajo", "M6 9l6 6 6-6")
    val Pegar = trazo("Pegar", "M9 4h6v3H9z", "M15 5.5h2a1.5 1.5 0 0 1 1.5 1.5v12a1.5 1.5 0 0 1-1.5 1.5H7A1.5 1.5 0 0 1 5.5 19V7A1.5 1.5 0 0 1 7 5.5h2")
    val Archivo = trazo("Archivo", "M13 3.5H7A1.5 1.5 0 0 0 5.5 5v14A1.5 1.5 0 0 0 7 20.5h10a1.5 1.5 0 0 0 1.5-1.5V9z", "M13 3.5V9h5.5")
    val Columna = trazo("Columna", "M6 4v14a2 2 0 0 0 2 2h2", "M6 10h4", "M14 10h5", "M14 20h5")
    val Abierto = trazo("Abierto", "M9.5 12h5", "M5 6.5c3 0 2 5.5 4.5 5.5S2 17.5 5 17.5", "M19 6.5c-3 0-2 5.5-4.5 5.5s2.500 5.500 4.500 5.500")
}
