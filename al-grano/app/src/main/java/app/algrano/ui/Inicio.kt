package app.algrano.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.algrano.audio.EnCurso
import app.algrano.datos.Estado
import app.algrano.ia.EstadoIa
import app.algrano.ia.FaseIa
import app.algrano.datos.Modo
import app.algrano.datos.Origen
import app.algrano.datos.Sesion
import app.algrano.datos.Tarea
import app.algrano.exportar.duracion
import app.algrano.ia.reloj
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun PantallaInicio(
    sesiones: List<Sesion>, enCurso: EnCurso?, ia: EstadoIa, modoInicial: Modo,
    onGrabar: (Modo) -> Unit, onSumar: (Modo) -> Unit, onAbrir: (String) -> Unit, onTildar: (String, Int) -> Unit,
    onAjustes: () -> Unit, onIa: () -> Unit, onJuntar: (List<String>) -> Unit,
) {
    var pendientes by rememberSaveable { mutableStateOf(false) }
    var modo by rememberSaveable { mutableStateOf(modoInicial) }
    var elegidas by rememberSaveable { mutableStateOf(listOf<String>()) }
    val visibles = sesiones.filter { it.estado != Estado.GRABANDO }
    val porHacer = visibles.sumOf { s -> s.tareas.count { !it.hecha } }

    Column(Modifier.fillMaxSize().background(c.fondo)) {
        Row(
            Modifier.statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Al grano", Modifier.weight(1f), style = Letra.marca, color = c.tinta)
            BotonIcono(Iconos.Ajustes, "Ajustes", onClick = onAjustes)
        }
        Row(Modifier.padding(start = 20.dp, top = 6.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            Solapa("Grabaciones", !pendientes) { pendientes = false }
            Solapa(if (porHacer > 0) "Para hacer ($porHacer)" else "Para hacer", pendientes) { pendientes = true; elegidas = emptyList() }
        }
        Box(Modifier.weight(1f)) {
            AnimatedContent(pendientes, label = "solapa") { p ->
                if (p) Pendientes(visibles, onAbrir, onTildar)
                else if (visibles.isEmpty()) Vacio()
                else Lista(visibles, elegidas, onAbrir) { id -> elegidas = if (id in elegidas) elegidas - id else elegidas + id }
            }
        }
        if (elegidas.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().background(c.campo).navigationBarsPadding().padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BotonIcono(Iconos.Cerrar, "Cancelar selección", tinta = c.sobreCampo) { elegidas = emptyList() }
                Boton("Un documento con ${elegidas.size}", Modifier.weight(1f).padding(start = 4.dp), Iconos.Archivo) {
                    onJuntar(elegidas)
                    elegidas = emptyList()
                }
            }
        } else Tablero(modo, { modo = it }, enCurso, ia, onGrabar, onSumar, onIa)
    }
}

@Composable
private fun Solapa(t: String, activa: Boolean, onClick: () -> Unit) {
    Text(
        t, Modifier.selectable(activa, role = Role.Tab, onClick = onClick).padding(vertical = 10.dp),
        style = Letra.firme, color = if (activa) c.tinta else c.suave,
        textDecoration = if (activa) TextDecoration.Underline else null,
    )
}

/** Lo de abajo, al alcance del pulgar: qué vas a grabar y el botón para empezar. */
@Composable
private fun Tablero(
    modo: Modo, onModo: (Modo) -> Unit, enCurso: EnCurso?, ia: EstadoIa,
    onGrabar: (Modo) -> Unit, onSumar: (Modo) -> Unit, onIa: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(c.campo)
            .navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp).animateContentSize(),
    ) {
        if (enCurso != null) {
            Boton(
                if (enCurso.pausada) "En pausa, ${reloj((enCurso.ms / 1000).toInt())}" else "Grabando, ${reloj((enCurso.ms / 1000).toInt())}",
                Modifier.fillMaxWidth(), if (enCurso.pausada) Iconos.Pausa else null, alto = 64,
            ) { onGrabar(enCurso.modo) }
            return@Column
        }
        if (ia.fase != FaseIa.LISTA) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).tocable(onClick = onIa).padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (ia.fase == FaseIa.FALTA) "Falta bajar la IA al teléfono. Se hace una sola vez. Mientras tanto podés grabar igual."
                    else "Bajando la IA, ${(ia.avance * 100).toInt()}%. Mientras tanto podés grabar igual.",
                    Modifier.weight(1f), style = Letra.chica, color = c.sobreCampo,
                )
                Text(if (ia.fase == FaseIa.FALTA) "Bajar" else "Ver", Modifier.padding(start = 14.dp), style = Letra.firme, color = c.grano)
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Modo.entries.forEach { m ->
                val si = m == modo
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(50)).background(if (si) c.sobreCampo.copy(alpha = .16f) else c.campo)
                        .selectable(si, role = Role.RadioButton) { onModo(m) }.height(44.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(m.nombre, style = Letra.firme, color = if (si) c.sobreCampo else c.sobreCampo.copy(alpha = .72f)) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Boton(modo.accion, Modifier.weight(1f), alto = 64) { onGrabar(modo) }
            Box(
                Modifier.size(64.dp).clip(CircleShape).background(c.sobreCampo.copy(alpha = .16f))
                    .tocable("Sumar archivo o texto") { onSumar(modo) }.semantics { contentDescription = "Sumar archivo o texto" },
                contentAlignment = Alignment.Center,
            ) { Icon(Iconos.Mas, null, Modifier.size(26.dp), tint = c.sobreCampo) }
        }
    }
}

@Composable
private fun Vacio() {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.Center) {
        val onda = remember { List(60) { i -> (70 + 150 * kotlin.math.abs(kotlin.math.sin(i * .9) * kotlin.math.cos(i * .23))).toInt() } }
        val tramos = remember {
            listOf(
                app.algrano.datos.Tramo(0, 14, app.algrano.datos.Grano.PAJA), app.algrano.datos.Tramo(14, 24, app.algrano.datos.Grano.IMPORTANTE),
                app.algrano.datos.Tramo(24, 36, app.algrano.datos.Grano.NORMAL), app.algrano.datos.Tramo(36, 46, app.algrano.datos.Grano.PAJA),
                app.algrano.datos.Tramo(46, 52, app.algrano.datos.Grano.IMPORTANTE), app.algrano.datos.Tramo(52, 60, app.algrano.datos.Grano.NORMAL),
            )
        }
        TiraDeGranos(onda, tramos, 60, Modifier.fillMaxWidth().height(64.dp), normal = c.tinta.copy(alpha = .7f), paja = c.paja)
        Text("Grabá y olvidate del celular", Modifier.padding(top = 26.dp), style = Letra.titulo, color = c.tinta)
        Text(
            "Dejalo en la mesa y apagá la pantalla. Cuando termines, acá te queda lo que hay que hacer, lo que se decidió y lo que conviene recordar. Las jodas quedan afuera.",
            Modifier.padding(top = 10.dp), style = Letra.grande, color = c.suave,
        )
    }
}

@Composable
private fun Lista(l: List<Sesion>, elegidas: List<String>, onAbrir: (String) -> Unit, onElegir: (String) -> Unit) {
    val grupos = remember(l) { l.groupBy { dia(it.creada) }.toList() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
        grupos.forEach { (d, ss) ->
            item(d) { Text(d, Modifier.padding(start = 20.dp, top = 18.dp, bottom = 2.dp), style = Letra.chica, color = c.suave) }
            items(ss, key = { it.id }) { s ->
                Fila(
                    s, s.id in elegidas, Modifier.animateItem(),
                    onLargo = { if (s.estado == Estado.LISTO) onElegir(s.id) },
                ) { if (elegidas.isEmpty()) onAbrir(s.id) else if (s.estado == Estado.LISTO) onElegir(s.id) }
            }
        }
    }
}

@Composable
private fun Fila(s: Sesion, elegida: Boolean, modifier: Modifier, onLargo: () -> Unit, onClick: () -> Unit) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 8.dp).clip(RoundedCornerShape(18.dp))
            .background(if (elegida) c.grano.copy(alpha = .28f) else c.fondo)
            .tocable(onLargo = onLargo, onClick = onClick).padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Text(nombre(s), style = Letra.fila, color = c.tinta, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val n = s.tareas.count { !it.hecha }
        val datos = listOfNotNull(
            SimpleDateFormat("HH:mm", Locale.US).format(Date(s.creada)),
            duracion(s.duracionMs).takeIf { s.duracionMs > 0 },
            if (n == 1) "1 para hacer" else if (n > 1) "$n para hacer" else null,
        ).joinToString(", ")
        Text(datos, Modifier.padding(top = 2.dp), style = Letra.chica, color = c.suave)
        if (s.tieneAudio && s.onda.isNotEmpty()) {
            TiraDeGranos(
                s.onda, s.tramos, (s.duracionMs / 1000).toInt(), Modifier.fillMaxWidth().padding(top = 9.dp).height(26.dp),
                normal = c.tinta.copy(alpha = .55f), paja = c.paja,
            )
        }
        if (s.estado != Estado.LISTO) {
            Text(estado(s), Modifier.padding(top = 7.dp), style = Letra.chica, color = if (s.estado == Estado.ERROR) c.colorado else c.tostado)
        }
    }
}

@Composable
private fun Pendientes(l: List<Sesion>, onAbrir: (String) -> Unit, onTildar: (String, Int) -> Unit) {
    // Lo que se tilda en esta visita queda a la vista, tachado, por si fue sin querer.
    var recien by remember { mutableStateOf(setOf<Pair<String, Int>>()) }
    val grupos = l.mapNotNull { s ->
        val t = s.tareas.withIndex().filter { !it.value.hecha || (s.id to it.index) in recien }.sortedByDescending { it.value.urgente }
        if (t.isEmpty()) null else s to t
    }
    if (grupos.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.Center) {
            Text("No hay nada pendiente", style = Letra.titulo, color = c.tinta)
            Text(
                "Lo que alguien quede en hacer en tus reuniones y clases se junta acá solo.",
                Modifier.padding(top = 8.dp), style = Letra.grande, color = c.suave,
            )
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        grupos.forEach { (s, ts) ->
            item(s.id) {
                Text(
                    nombre(s), Modifier.padding(start = 8.dp, end = 8.dp, top = 16.dp).clip(RoundedCornerShape(12.dp))
                        .tocable { onAbrir(s.id) }.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = Letra.seccion, color = c.tinta,
                )
            }
            items(ts, key = { "${s.id}-${it.index}" }) { (i, t) ->
                FilaTarea(t, Modifier.padding(horizontal = 8.dp).animateItem()) { recien = recien + (s.id to i); onTildar(s.id, i) }
            }
        }
    }
}

@Composable
fun FilaTarea(t: Tarea, modifier: Modifier = Modifier, extra: @Composable () -> Unit = {}, onTildar: () -> Unit) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).tocable(rol = Role.Checkbox, onClick = onTildar).padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Casilla(t.hecha)
        Column(Modifier.weight(1f).padding(start = 14.dp, top = 1.dp)) {
            Text(
                t.texto, style = Letra.texto, color = if (t.hecha) c.suave else c.tinta,
                textDecoration = if (t.hecha) TextDecoration.LineThrough else null,
            )
            val d = listOfNotNull(t.responsable, t.fecha).joinToString(", ")
            if (d.isNotEmpty() || t.urgente) Row(Modifier.padding(top = 2.dp)) {
                if (t.urgente && !t.hecha) Text(if (d.isEmpty()) "Urgente" else "Urgente, ", style = Letra.chica, color = c.colorado)
                Text(d, style = Letra.chica, color = c.suave)
            }
        }
        extra()
    }
}

fun nombre(s: Sesion): String = s.titulo ?: when (s.origen) {
    Origen.GRABACION -> "${s.modo.nombre} sin título"
    else -> s.adjuntos.firstOrNull()?.nombre ?: "Material nuevo"
}

fun estado(s: Sesion): String = when (s.estado) {
    Estado.GRABANDO -> "Grabando"
    Estado.EN_COLA -> s.aviso ?: "Esperando para empezar"
    Estado.PREPARANDO -> "Preparando el audio"
    Estado.LEYENDO -> "Leyendo las fotos" + porciento(s)
    Estado.TRANSCRIBIENDO -> "Transcribiendo" + porciento(s)
    Estado.ANALIZANDO -> "Separando lo importante" + porciento(s)
    Estado.LISTO -> "Listo"
    Estado.SIN_IA -> "Falta bajar la IA"
    Estado.ERROR -> s.aviso ?: "Algo salió mal"
}

private fun porciento(s: Sesion) = if (s.partes > 1) ", ${s.parte * 100 / s.partes}%" else ""

private fun dia(ms: Long): String {
    val hoy = Calendar.getInstance()
    val d = Calendar.getInstance().apply { timeInMillis = ms }
    fun n(x: Calendar) = x.get(Calendar.YEAR) * 1000 + x.get(Calendar.DAY_OF_YEAR)
    if (n(d) == n(hoy)) return "Hoy"
    if (n(d) == n((hoy.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) })) return "Ayer"
    val f = if (d.get(Calendar.YEAR) == hoy.get(Calendar.YEAR)) "EEEE d 'de' MMMM" else "d 'de' MMMM 'de' yyyy"
    return SimpleDateFormat(f, Locale("es", "AR")).format(Date(ms)).replaceFirstChar { it.uppercase() }
}
