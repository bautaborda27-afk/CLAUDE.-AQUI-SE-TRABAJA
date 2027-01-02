package app.algrano.datos

import kotlinx.serialization.Serializable

@Serializable
enum class Modo(val nombre: String, val accion: String) {
    REUNION("Reunión", "Grabar reunión"),
    CLASE("Clase", "Grabar clase"),
    IDEA("Idea", "Grabar idea"),
}

@Serializable
enum class Origen { GRABACION, AUDIO, DOCUMENTO, TEXTO }

@Serializable
enum class Estado { GRABANDO, EN_COLA, PREPARANDO, LEYENDO, TRANSCRIBIENDO, ANALIZANDO, LISTO, SIN_IA, ERROR }

/** Cómo se ve un tramo en la tira: lo importante, la charla normal o la joda. */
@Serializable
enum class Grano { IMPORTANTE, NORMAL, PAJA }

@Serializable
data class Tramo(val ini: Int, val fin: Int, val grano: Grano)

@Serializable
data class Tarea(
    val texto: String,
    val responsable: String? = null,
    val fecha: String? = null,
    val urgente: Boolean = false,
    val seg: Int? = null,
    val hecha: Boolean = false,
)

@Serializable
data class Adjunto(val archivo: String, val mime: String, val nombre: String)

/** Lo liviano de cada grabación. Alcanza para pintar la lista y los pendientes. */
@Serializable
data class Sesion(
    val id: String,
    val creada: Long,
    val modo: Modo,
    val origen: Origen,
    val titulo: String? = null,
    val duracionMs: Long = 0,
    val estado: Estado = Estado.EN_COLA,
    val parte: Int = 0,
    val partes: Int = 0,
    val aviso: String? = null,
    val marcas: List<Int> = emptyList(),
    val tareas: List<Tarea> = emptyList(),
    val tramos: List<Tramo> = emptyList(),
    val onda: List<Int> = emptyList(),
    val adjuntos: List<Adjunto> = emptyList(),
    /** Sube cuando cambia algo del contenido, para que la pantalla lo vuelva a leer. */
    val version: Int = 0,
) {
    val tieneAudio get() = origen == Origen.GRABACION || origen == Origen.AUDIO
    val trabajando get() = estado == Estado.EN_COLA || estado == Estado.PREPARANDO || estado == Estado.LEYENDO ||
        estado == Estado.TRANSCRIBIENDO || estado == Estado.ANALIZANDO
}

@Serializable
data class Segmento(val ini: Int, val quien: String, val texto: String, val joda: Boolean = false)

@Serializable
data class Punto(val texto: String, val seg: Int? = null)

@Serializable
data class Tema(
    val titulo: String,
    val explicacion: String = "",
    val puntos: List<String> = emptyList(),
    val seg: Int? = null,
)

@Serializable
data class Concepto(val termino: String, val definicion: String)

@Serializable
data class Pregunta(val pregunta: String, val respuesta: String)

@Serializable
data class Nodo(val texto: String, val hijos: List<Nodo> = emptyList())

/** Lo que queda después de separar el grano de la paja. */
@Serializable
data class Analisis(
    val titulo: String,
    val resumen: String,
    val participantes: List<String> = emptyList(),
    val decisiones: List<Punto> = emptyList(),
    val tenerEnCuenta: List<Punto> = emptyList(),
    val dudas: List<Punto> = emptyList(),
    val temas: List<Tema> = emptyList(),
    val conceptos: List<Concepto> = emptyList(),
    val repaso: List<Pregunta> = emptyList(),
    val descartado: List<String> = emptyList(),
    val mapa: Nodo = Nodo(""),
)
