package app.algrano.ui

import android.graphics.Typeface
import android.media.MediaPlayer
import android.media.PlaybackParams
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import app.algrano.Contenido
import app.algrano.R
import app.algrano.datos.Analisis
import app.algrano.datos.Estado
import app.algrano.datos.Modo
import app.algrano.datos.Nodo
import app.algrano.datos.Pregunta
import app.algrano.datos.Punto
import app.algrano.datos.Segmento
import app.algrano.datos.Sesion
import app.algrano.datos.Tema
import app.algrano.exportar.Compartir
import app.algrano.exportar.MapaMental
import app.algrano.exportar.duracion
import app.algrano.exportar.fecha
import app.algrano.ia.reloj
import kotlinx.coroutines.delay
import java.io.File

/** Reproduce la grabación y avisa por dónde va. */
@Stable
class Reproductor {
    private var mp: MediaPlayer? = null
    private var total = 0
    var sonando by mutableStateOf(false)
        private set
    var ms by mutableIntStateOf(0)
        private set
    var velocidad by mutableFloatStateOf(1f)
        private set

    private fun abrir(f: File): MediaPlayer? = mp ?: try {
        MediaPlayer().apply {
            setDataSource(f.path)
            setOnCompletionListener { this@Reproductor.sonando = false; this@Reproductor.ms = 0; seekTo(0) }
            prepare()
            total = duration
        }.also { mp = it }
    } catch (_: Exception) {
        null
    }

    fun alternar(f: File) {
        val m = abrir(f) ?: return
        if (m.isPlaying) { m.pause(); sonando = false } else arrancar(m)
    }

    fun ir(f: File, aMs: Int, tocar: Boolean) {
        val m = abrir(f) ?: return
        ms = aMs.coerceIn(0, maxOf(0, total - 200))
        m.seekTo(ms.toLong(), MediaPlayer.SEEK_CLOSEST)
        if (tocar && !m.isPlaying) arrancar(m)
    }

    fun cambiarVelocidad() {
        velocidad = when (velocidad) { 1f -> 1.5f; 1.5f -> 2f; else -> 1f }
        mp?.let { if (it.isPlaying) it.playbackParams = PlaybackParams().setSpeed(velocidad) }
    }

    private fun arrancar(m: MediaPlayer) {
        m.start()
        m.playbackParams = PlaybackParams().setSpeed(velocidad)
        sonando = true
    }

    fun actualizar() { mp?.let { if (it.isPlaying) ms = it.currentPosition } }
    fun cerrar() { mp?.release(); mp = null; sonando = false }
}

private enum class Solapa(val t: String) { RESUMEN("Lo importante"), REPASO("Repaso"), MAPA("Mapa mental"), CHARLA("Todo lo dicho") }

@Composable
fun PantallaDetalle(
    s: Sesion, contenido: Contenido?, audio: File, onVolver: () -> Unit, onTildar: (Int) -> Unit, onCompartir: () -> Unit,
    onRenombrar: () -> Unit, onBorrar: () -> Unit, onReintentar: (Modo?) -> Unit, onIa: () -> Unit, onNombrar: (String) -> Unit = {},
    solapaInicial: Int = 0,
) {
    val rep = remember(s.id) { Reproductor() }
    DisposableEffect(s.id) { onDispose { rep.cerrar() } }
    LaunchedEffect(rep.sonando) { while (rep.sonando) { rep.actualizar(); delay(100) } }

    val a = contenido?.analisis
    val solapas = buildList {
        if (a != null) { add(Solapa.RESUMEN); if (a.repaso.isNotEmpty()) add(Solapa.REPASO); if (a.mapa.hijos.isNotEmpty()) add(Solapa.MAPA) }
        if (!contenido?.charla.isNullOrEmpty()) add(Solapa.CHARLA)
    }
    var elegida by rememberSaveable(s.id) { mutableIntStateOf(solapaInicial) }
    val actual = solapas.firstOrNull { it.ordinal == elegida } ?: solapas.firstOrNull()
    val irA: ((Int) -> Unit)? = if (s.tieneAudio) { seg -> rep.ir(audio, seg * 1000, true) } else null

    Column(Modifier.fillMaxSize().background(c.fondo).statusBarsPadding()) {
        Encabezado(onVolver) {
            if (a != null) BotonIcono(Iconos.Compartir, "Compartir o descargar", onClick = onCompartir)
            Menu(s, onRenombrar, onBorrar, onReintentar)
        }
        LazyColumn(Modifier.fillMaxSize().weight(1f)) {
            item("cabeza") {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Text(nombre(s), style = Letra.titulo, color = c.tinta)
                    Text(
                        listOfNotNull(fecha(s.creada), duracion(s.duracionMs).takeIf { s.duracionMs > 0 }).joinToString(", "),
                        Modifier.padding(top = 4.dp), style = Letra.chica, color = c.suave,
                    )
                }
                if (s.tieneAudio && s.onda.isNotEmpty()) Tocadiscos(s, rep, audio)
                if (s.estado != Estado.LISTO) Situacion(s, { onReintentar(null) }, onIa)
                if (solapas.size > 1) Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    solapas.forEach { x ->
                        val si = x == actual
                        Text(
                            x.t, Modifier.selectable(si, role = Role.Tab) { elegida = x.ordinal }.padding(vertical = 10.dp), style = Letra.firme,
                            color = if (si) c.tinta else c.suave, textDecoration = if (si) TextDecoration.Underline else null,
                        )
                    }
                }
            }
            when (actual) {
                Solapa.RESUMEN -> importante(s, a!!, onTildar, irA)
                Solapa.REPASO -> itemsIndexed(a!!.repaso) { i, p -> Tarjeta(i, p) }
                Solapa.MAPA -> item("mapa") { Mapa(a!!.mapa, Modifier.fillParentMaxHeight(.82f)) }
                Solapa.CHARLA -> charla(contenido!!.charla, irA, onNombrar)
                null -> Unit
            }
            item("fin") { Box(Modifier.navigationBarsPadding().height(36.dp)) }
        }
    }
}

@Composable
private fun Menu(s: Sesion, onRenombrar: () -> Unit, onBorrar: () -> Unit, onReintentar: (Modo?) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        BotonIcono(Iconos.Opciones, "Más opciones") { abierto = true }
        DropdownMenu(abierto, { abierto = false }, containerColor = c.papel, shape = RoundedCornerShape(18.dp)) {
            @Composable fun opcion(t: String, rojo: Boolean = false, f: () -> Unit) =
                DropdownMenuItem({ Text(t, style = Letra.texto, color = if (rojo) c.colorado else c.tinta) }, { abierto = false; f() })
            opcion("Cambiar el título", f = onRenombrar)
            if (!s.trabajando) Modo.entries.forEach { m ->
                opcion(if (m == s.modo) "Volver a analizar" else "Analizar como ${m.nombre.lowercase()}") { onReintentar(m) }
            }
            opcion("Borrar", rojo = true, f = onBorrar)
        }
    }
}

@Composable
private fun Tocadiscos(s: Sesion, rep: Reproductor, audio: File) {
    val dur = (s.duracionMs / 1000).toInt()
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 16.dp).clip(RoundedCornerShape(24.dp)).background(c.campo).padding(16.dp),
    ) {
        TiraDeGranos(
            s.onda, s.tramos, dur, Modifier.fillMaxWidth().padding(top = 8.dp).height(64.dp),
            posicion = if (rep.sonando || rep.ms > 0) rep.ms / s.duracionMs.toFloat().coerceAtLeast(1f) else null,
            onIr = { rep.ir(audio, (it * s.duracionMs).toInt(), rep.sonando) },
        )
        Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(c.grano).tocable(activo = audio.exists()) { rep.alternar(audio) }
                    .semantics { contentDescription = if (rep.sonando) "Pausar" else "Escuchar" },
                contentAlignment = Alignment.Center,
            ) { Icon(if (rep.sonando) Iconos.Pausa else Iconos.Seguir, null, Modifier.size(22.dp), tint = c.sobreGrano) }
            Text(
                "${reloj(rep.ms / 1000)} de ${reloj(dur)}", Modifier.weight(1f).padding(start = 14.dp), style = Letra.chica, color = c.sobreCampo,
            )
            Text(
                "Velocidad ${if (rep.velocidad == 1.5f) "1,5" else rep.velocidad.toInt().toString()}x",
                Modifier.clip(RoundedCornerShape(50)).tocable { rep.cambiarVelocidad() }.padding(horizontal = 12.dp, vertical = 12.dp),
                style = Letra.chica, color = c.sobreCampo,
            )
        }
        if (s.tramos.isNotEmpty()) Text(
            "En amarillo, lo importante. Los palitos finos son lo que dejé afuera.",
            Modifier.padding(top = 10.dp), style = Letra.chica, color = c.sobreCampo.copy(alpha = .78f),
        )
    }
}

@Composable
private fun Situacion(s: Sesion, onReintentar: () -> Unit, onIa: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp)) {
        Text(
            when (s.estado) {
                Estado.ERROR -> "No pude terminar"
                else -> estado(s.copy(aviso = null, partes = 0))
            },
            style = Letra.seccion, color = if (s.estado == Estado.ERROR) c.colorado else c.tinta,
        )
        val detalle = when {
            s.estado == Estado.SIN_IA -> "Lo que grabaste está a salvo. Cuando la IA termine de bajar, lo proceso solo."
            s.aviso != null -> s.aviso
            s.estado == Estado.EN_COLA -> "Empieza solo, en un momento."
            else -> "Podés apagar la pantalla o usar otra app. Te aviso cuando esté."
        }
        Text(detalle, Modifier.padding(top = 4.dp), style = Letra.texto, color = c.suave)
        if (s.trabajando && s.estado != Estado.EN_COLA) {
            val m = Modifier.fillMaxWidth().padding(top = 16.dp).height(6.dp).clip(CircleShape)
            if (s.partes > 1)
                LinearProgressIndicator({ s.parte.toFloat() / s.partes }, m, color = c.grano, trackColor = c.raya, drawStopIndicator = {})
            else LinearProgressIndicator(m, color = c.grano, trackColor = c.raya)
        }
        if (s.estado == Estado.SIN_IA) Boton("Bajar la IA", Modifier.padding(top = 16.dp), onClick = onIa)
        else if (s.estado == Estado.ERROR || s.estado == Estado.EN_COLA && s.aviso != null)
            Boton("Probar de nuevo", Modifier.padding(top = 16.dp), onClick = onReintentar)
    }
}

@Composable
private fun TituloSeccion(t: String) = Text(t, Modifier.padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 6.dp), style = Letra.seccion, color = c.tinta)

@Composable
private fun Hora(seg: Int?, irA: ((Int) -> Unit)?) {
    if (seg == null || irA == null) return
    Text(
        reloj(seg), Modifier.clip(RoundedCornerShape(50)).tocable("Escuchar desde ${reloj(seg)}") { irA(seg) }.padding(horizontal = 10.dp, vertical = 4.dp),
        style = Letra.chica, color = c.tostado,
    )
}

private fun LazyListScope.importante(s: Sesion, a: Analisis, onTildar: (Int) -> Unit, irA: ((Int) -> Unit)?) {
    item("resumen") {
        SelectionContainer { Text(a.resumen, Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp), style = Letra.grande, color = c.tinta) }
    }
    val tareas: LazyListScope.() -> Unit = {
        if (s.tareas.isNotEmpty()) {
            item("t-tareas") { TituloSeccion("Para hacer") }
            itemsIndexed(s.tareas) { i, t ->
                FilaTarea(t, Modifier.padding(horizontal = 8.dp), { Hora(t.seg, irA) }) { onTildar(i) }
            }
        }
    }
    val temas: LazyListScope.() -> Unit = {
        if (a.temas.isNotEmpty()) {
            item("t-temas") { TituloSeccion(if (s.modo == Modo.CLASE) "Para estudiar" else "Temas") }
            itemsIndexed(a.temas) { i, t -> FilaTema(t, abiertoAlEmpezar = s.modo == Modo.CLASE || i == 0 && a.temas.size == 1, irA = irA) }
        }
        if (a.conceptos.isNotEmpty()) {
            item("t-conceptos") { TituloSeccion("Conceptos") }
            items(a.conceptos) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 7.dp)) {
                    Text(it.termino, style = Letra.firme, color = c.tinta)
                    Text(it.definicion, style = Letra.texto, color = c.suave)
                }
            }
        }
    }
    if (s.modo == Modo.CLASE) { temas(); tareas() } else tareas()
    puntos("Decisiones", a.decisiones, irA)
    puntos("A tener en cuenta", a.tenerEnCuenta, irA)
    puntos("Dudas sin resolver", a.dudas, irA)
    if (s.modo != Modo.CLASE) temas()
    if (a.descartado.isNotEmpty()) {
        item("afuera") {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 30.dp)) {
                Text("Lo que dejé afuera", style = Letra.firme, color = c.suave)
                a.descartado.forEach { Text(it, Modifier.padding(top = 4.dp), style = Letra.chica, color = c.suave) }
            }
        }
    }
}

private fun LazyListScope.puntos(t: String, l: List<Punto>, irA: ((Int) -> Unit)?) {
    if (l.isEmpty()) return
    item("t-$t") { TituloSeccion(t) }
    items(l) { p ->
        Row(Modifier.padding(start = 20.dp, end = 12.dp, top = 7.dp, bottom = 7.dp)) {
            val g = c.grano
            Canvas(Modifier.padding(top = 5.dp).size(9.dp, 13.dp)) { grano(size.width / 2, size.height / 2, size.width, size.height, g) }
            Text(p.texto, Modifier.weight(1f).padding(start = 14.dp, end = 4.dp), style = Letra.texto, color = c.tinta)
            Hora(p.seg, irA)
        }
    }
}

@Composable
private fun FilaTema(t: Tema, abiertoAlEmpezar: Boolean, irA: ((Int) -> Unit)?) {
    var abierto by rememberSaveable(t.titulo) { mutableStateOf(abiertoAlEmpezar) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).tocable { abierto = !abierto }.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(t.titulo, Modifier.weight(1f), style = Letra.firme, color = c.tinta)
            Hora(t.seg, irA)
            Icon(Iconos.Abajo, if (abierto) "Cerrar" else "Abrir", Modifier.size(20.dp).girar(rotacion(abierto)), tint = c.suave)
        }
        AnimatedVisibility(abierto) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp)) {
                if (t.explicacion.isNotBlank()) Text(t.explicacion, style = Letra.texto, color = c.tinta)
                t.puntos.forEach {
                    Row(Modifier.padding(top = 7.dp)) {
                        val g = c.grano
                        Canvas(Modifier.padding(top = 6.dp).size(7.dp, 11.dp)) { grano(size.width / 2, size.height / 2, size.width, size.height, g) }
                        Text(it, Modifier.padding(start = 12.dp), style = Letra.texto, color = c.tinta)
                    }
                }
            }
        }
    }
}

/** Pregunta de repaso: se piensa la respuesta y después se toca para verla. */
@Composable
private fun Tarjeta(i: Int, p: Pregunta) {
    var vista by rememberSaveable(p.pregunta) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = if (i == 0) 12.dp else 8.dp).clip(RoundedCornerShape(20.dp))
            .background(if (vista) c.grano.copy(alpha = if (c.oscuro) .2f else .3f) else c.papel).tocable { vista = !vista }.padding(18.dp),
    ) {
        Text(p.pregunta, style = Letra.fila, color = c.tinta)
        AnimatedVisibility(vista) { Text(p.respuesta, Modifier.padding(top = 10.dp), style = Letra.texto, color = c.tinta) }
        AnimatedVisibility(!vista) { Text("Tocá para ver la respuesta", Modifier.padding(top = 8.dp), style = Letra.chica, color = c.suave) }
    }
}

private fun LazyListScope.charla(l: List<Segmento>, irA: ((Int) -> Unit)?, onNombrar: (String) -> Unit) {
    val varias = l.any { it.quien != l[0].quien }
    // Juntar las jodas seguidas en un solo renglón plegado.
    val bloques = mutableListOf<List<Segmento>>()
    l.forEach { s ->
        val u = bloques.lastOrNull()
        if (s.joda && u != null && u.last().joda) bloques[bloques.size - 1] = u + s else bloques += listOf(s)
    }
    itemsIndexed(bloques) { i, b ->
        if (b[0].joda) Jodas(b, irA, if (varias) onNombrar else null)
        else {
            val previo = bloques.getOrNull(i - 1)?.last()
            Linea(b[0], previo == null || previo.joda || previo.quien != b[0].quien, irA, if (varias) onNombrar else null)
        }
    }
}

@Composable
private fun Linea(s: Segmento, conNombre: Boolean, irA: ((Int) -> Unit)?, onNombrar: ((String) -> Unit)?) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp).clip(RoundedCornerShape(14.dp))
            .tocable("Escuchar desde acá", activo = irA != null) { irA?.invoke(s.ini) }
            .padding(start = 12.dp, end = 12.dp, top = if (conNombre) 12.dp else 3.dp, bottom = 3.dp),
    ) {
        if (conNombre) Row(Modifier.padding(bottom = 2.dp)) {
            if (onNombrar != null) Text(
                s.quien, Modifier.clip(RoundedCornerShape(8.dp)).tocable("Ponerle nombre a ${s.quien}") { onNombrar(s.quien) }, style = Letra.firme, color = c.tinta,
                textDecoration = if (s.quien.startsWith("Persona ")) TextDecoration.Underline else null,
            )
            Text(reloj(s.ini), Modifier.weight(1f), style = Letra.chica, color = c.suave, textAlign = androidx.compose.ui.text.style.TextAlign.End)
        }
        Text(s.texto, style = Letra.texto, color = if (s.joda) c.suave else c.tinta)
    }
}

@Composable
private fun Jodas(l: List<Segmento>, irA: ((Int) -> Unit)?, onNombrar: ((String) -> Unit)?) {
    var abierto by rememberSaveable(l[0].ini) { mutableStateOf(false) }
    Column(Modifier.padding(vertical = 6.dp)) {
        Row(
            Modifier.padding(horizontal = 8.dp).clip(RoundedCornerShape(12.dp)).tocable { abierto = !abierto }.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val p = c.paja
            Canvas(Modifier.size(22.dp, 14.dp)) {
                repeat(3) { drawLine(p, Offset(size.width * (.15f + .3f * it), size.height), Offset(size.width * (.3f + .3f * it), 0f), 2.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round) }
            }
            Text(
                if (abierto) "Ocultar la joda" else if (l.size == 1) "Joda, desde ${reloj(l[0].ini)}" else "${l.size} jodas, desde ${reloj(l[0].ini)}",
                Modifier.padding(start = 10.dp), style = Letra.chica, color = c.suave,
            )
        }
        AnimatedVisibility(abierto) { Column { l.forEachIndexed { i, s -> Linea(s, i == 0 || l[i - 1].quien != s.quien, irA, onNombrar) } } }
    }
}

/** Mapa mental: dos dedos para acercar, uno para mover, doble toque para volver a verlo entero. */
@Composable
fun Mapa(raiz: Nodo, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val d = LocalDensity.current.density
    val colores = if (c.oscuro) Compartir.MAPA_OSCURO else Compartir.MAPA_CLARO
    var abierto by rememberSaveable { mutableStateOf(false) }
    val mapa = remember(raiz, abierto, colores) {
        fun letra(id: Int) = ResourcesCompat.getFont(ctx, id) ?: Typeface.DEFAULT
        MapaMental(raiz, abierto, colores, letra(R.font.sansita_700), letra(R.font.asap_500))
    }
    var caja by remember { mutableStateOf(IntSize.Zero) }
    var escala by remember(mapa) { mutableFloatStateOf(0f) }
    var pos by remember(mapa) { mutableStateOf(Offset.Zero) }

    fun encajar() {
        if (caja.width == 0) return
        val ancho = caja.width / mapa.ancho
        escala = if (abierto) minOf(ancho, caja.height / mapa.alto) else minOf(ancho, d * 1.15f)
        pos = Offset((caja.width - mapa.ancho * escala) / 2, if (abierto) (caja.height - mapa.alto * escala) / 2 else 0f)
    }
    LaunchedEffect(mapa, caja) { encajar() }

    fun limitar(p: Offset, e: Float): Offset {
        val w = mapa.ancho * e
        val h = mapa.alto * e
        val x = if (w <= caja.width) (caja.width - w) / 2 else p.x.coerceIn(caja.width - w, 0f)
        val y = if (h <= caja.height) (if (abierto) (caja.height - h) / 2 else 0f) else p.y.coerceIn(caja.height - h, 0f)
        return Offset(x, y)
    }

    Box(modifier.fillMaxWidth().padding(top = 8.dp)) {
        Canvas(
            Modifier.fillMaxSize().clipToBounds().onSizeChanged { caja = it }
                .pointerInput(mapa) {
                    detectTransformGestures { centro, mover, zoom, _ ->
                        val n = (escala * zoom).coerceIn(.25f * d, 4f * d)
                        pos = limitar(centro - (centro - pos) * (n / escala) + mover, n)
                        escala = n
                    }
                }
                .pointerInput(mapa) { detectTapGestures(onDoubleTap = { encajar() }) }
                .semantics { contentDescription = "Mapa mental de ${raiz.texto}" },
        ) {
            if (escala > 0) drawIntoCanvas {
                val n = it.nativeCanvas
                n.save()
                n.translate(pos.x, pos.y)
                n.scale(escala, escala)
                mapa.dibujar(n)
                n.restore()
            }
        }
        Row(
            Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 12.dp).widthIn(min = 48.dp).clip(RoundedCornerShape(50)).background(c.campo)
                .tocable { abierto = !abierto }.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (abierto) Iconos.Columna else Iconos.Abierto, null, Modifier.size(20.dp), tint = c.sobreCampo)
            Text(if (abierto) "Ver en columna" else "Ver abierto", Modifier.padding(start = 8.dp), style = Letra.chica, color = c.sobreCampo)
        }
    }
}
