package app.algrano

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.algrano.audio.GrabacionService
import app.algrano.datos.Modo
import app.algrano.ui.CambiarTexto
import app.algrano.ui.Confirmar
import app.algrano.ui.HojaCompartir
import app.algrano.ui.HojaSumar
import app.algrano.ui.Letra
import app.algrano.ui.PantallaAjustes
import app.algrano.ui.PantallaIa
import app.algrano.ui.PantallaDetalle
import app.algrano.ui.PantallaGrabando
import app.algrano.ui.PantallaInicio
import app.algrano.ui.Tema
import app.algrano.ui.c
import app.algrano.ui.nombre
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val vista by viewModels<Vista>()
    /** Modo pedido desde un atajo del ícono, para empezar a grabar apenas abre. */
    private val atajo = mutableStateOf<Modo?>(null)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        enableEdgeToEdge()
        if (b == null) atender(intent)
        setContent { Tema { Raiz(vista, atajo) } }
    }

    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i)
        setIntent(i)
        atender(i)
    }

    private fun atender(i: Intent) {
        if (i.action == "app.algrano.GRABAR") atajo.value = Modo.entries.firstOrNull { it.name == i.getStringExtra("modo") }
        else vista.recibir(i)
    }
}

@SuppressLint("BatteryLife")
@Composable
private fun ComponentActivity.Raiz(v: Vista, atajo: androidx.compose.runtime.MutableState<Modo?>) {
    val pila by v.pila.collectAsStateWithLifecycle()
    val sesiones by v.sesiones.collectAsStateWithLifecycle()
    val enCurso by GrabacionService.enCurso.collectAsStateWithLifecycle()
    val ia by v.motores.estado.collectAsStateWithLifecycle()
    val mensaje by v.mensaje.collectAsStateWithLifecycle()
    val ocupado by v.ocupado.collectAsStateWithLifecycle()
    val avisos = remember { SnackbarHostState() }
    val alcance = rememberCoroutineScope()

    var modoPedido by rememberSaveable { mutableStateOf<Modo?>(null) }
    var pedirBateria by rememberSaveable { mutableStateOf(false) }
    var faltaPermiso by rememberSaveable { mutableStateOf(false) }
    var sumar by rememberSaveable { mutableStateOf<Modo?>(null) }
    var compartir by rememberSaveable { mutableStateOf<String?>(null) }
    var borrar by rememberSaveable { mutableStateOf<String?>(null) }
    var renombrar by rememberSaveable { mutableStateOf<String?>(null) }
    var nombrar by rememberSaveable { mutableStateOf<Pair<String, String>?>(null) }
    var borrarIa by rememberSaveable { mutableStateOf(false) }

    val energia = remember { getSystemService(PowerManager::class.java) }
    var libre by remember { mutableStateOf(energia.isIgnoringBatteryOptimizations(packageName)) }
    LifecycleResumeEffect(Unit) {
        libre = energia.isIgnoringBatteryOptimizations(packageName)
        onPauseOrDispose { }
    }
    val bateria = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        libre = energia.isIgnoringBatteryOptimizations(packageName)
        modoPedido?.let { m -> modoPedido = null; v.grabar(m) }
    }
    fun abrirBateria() = try {
        bateria.launch(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:$packageName".toUri()))
    } catch (_: Exception) {
        bateria.launch(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }

    fun conPermiso(m: Modo) {
        if (!libre && !v.ajustes.avisoBateriaVisto) { modoPedido = m; pedirBateria = true } else v.grabar(m)
    }
    val permisos = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        val m = modoPedido
        modoPedido = null
        if (r[Manifest.permission.RECORD_AUDIO] != true) faltaPermiso = true else if (m != null) conPermiso(m)
    }
    fun grabar(m: Modo) {
        val tiene = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (enCurso != null) v.grabar(m)
        else if (tiene) conPermiso(m)
        else {
            modoPedido = m
            permisos.launch(
                if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
                else arrayOf(Manifest.permission.RECORD_AUDIO),
            )
        }
    }
    val archivos = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { u ->
        sumar?.let { v.sumarArchivos(u, it) }
        sumar = null
    }
    LaunchedEffect(atajo.value) { atajo.value?.let { atajo.value = null; grabar(it) } }
    LaunchedEffect(mensaje) { mensaje?.let { avisos.showSnackbar(it); v.mensajeVisto() } }

    val portapapeles = remember { getSystemService(ClipboardManager::class.java) }
    fun pegar(): String? = portapapeles.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()

    val actual = pila.last()
    val oscuro = isSystemInDarkTheme()
    LaunchedEffect(actual, oscuro) {
        // Sobre el amarillo, los íconos de arriba van siempre oscuros.
        val claro = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        val e = if (actual == Pantalla.Grabando || !oscuro) claro else SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(e, if (actual == Pantalla.Inicio) SystemBarStyle.dark(Color.TRANSPARENT) else e)
    }
    BackHandler(pila.size > 1) { v.volver() }

    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            pila, label = "pantallas", contentKey = { it.last() },
            transitionSpec = {
                val sube = targetState.last() == Pantalla.Grabando || initialState.last() == Pantalla.Grabando
                val adelante = targetState.size >= initialState.size
                val t = tween<androidx.compose.ui.unit.IntOffset>(260)
                when {
                    sube && targetState.last() == Pantalla.Grabando -> slideInVertically(t) { it } togetherWith fadeOut(tween(260))
                    sube -> fadeIn(tween(200)) togetherWith slideOutVertically(t) { it }
                    adelante -> (slideInHorizontally(t) { it / 5 } + fadeIn(tween(200))) togetherWith fadeOut(tween(140))
                    else -> fadeIn(tween(180)) togetherWith (slideOutHorizontally(t) { it / 5 } + fadeOut(tween(140)))
                }
            },
        ) { p ->
            when (val x = p.last()) {
                Pantalla.Inicio -> PantallaInicio(
                    sesiones, enCurso, ia, v.ajustes.modo, ::grabar, { sumar = it }, { v.ir(Pantalla.Detalle(it)) }, v::tildar,
                    { v.ir(Pantalla.Ajustes) }, { v.ir(Pantalla.Ia) }, v::exportarJuntas,
                )
                Pantalla.Grabando -> PantallaGrabando(enCurso, v::volver, v::ordenar)
                Pantalla.Ajustes -> PantallaAjustes(ia, libre, v::volver, { v.ir(Pantalla.Ia) }, ::abrirBateria)
                Pantalla.Ia -> PantallaIa(
                    ia, remember(ia.fase) { v.motores.lugarQueFalta() }, v.motores.pocaMemoria, v.ajustes.soloWifi,
                    v::volver, v::bajarIa, v::pausarIa, { borrarIa = true },
                )
                is Pantalla.Detalle -> {
                    val s = sesiones.firstOrNull { it.id == x.id }
                    if (s != null) {
                        val contenido by produceState<Contenido?>(null, s.id, s.estado, s.version) { value = v.contenido(s.id) }
                        PantallaDetalle(
                            s, contenido, v.audio(s.id), v::volver, { v.tildar(s.id, it) }, { compartir = s.id }, { renombrar = s.id }, { borrar = s.id },
                            { v.reintentar(s.id, it) }, { v.ir(Pantalla.Ia) }, { nombrar = s.id to it },
                        )
                    }
                }
            }
        }
        // En el inicio va arriba de la barra, para no tapar el botón de grabar.
        val piso = if (actual == Pantalla.Inicio) 160.dp else 8.dp
        SnackbarHost(avisos, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 8.dp, end = 8.dp, bottom = piso)) {
            Snackbar(shape = RoundedCornerShape(16.dp), containerColor = c.tinta, contentColor = c.fondo) { Text(it.visuals.message, style = Letra.texto) }
        }
    }

    if (pedirBateria) Confirmar(
        "Para que no se corte", "Android a veces cierra las apps cuando apagás la pantalla. Permitile a Al Grano seguir andando y grabá tranquilo.",
        "Permitir", "Ahora no",
        onSi = { pedirBateria = false; v.ajustes.avisoBateriaVisto = true; abrirBateria() },
        onNo = { pedirBateria = false; v.ajustes.avisoBateriaVisto = true; modoPedido?.let { m -> modoPedido = null; v.grabar(m) } },
        onCerrar = { pedirBateria = false; modoPedido = null },
    )
    if (faltaPermiso) Confirmar(
        "Falta el micrófono", "Sin ese permiso no puedo grabar. Abrí los permisos de la app y elegí Micrófono.", "Abrir permisos", "Cancelar",
        onSi = { faltaPermiso = false; startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri())) },
        onNo = { faltaPermiso = false },
    )
    sumar?.let { m ->
        HojaSumar({ sumar = null }, { archivos.launch(Vista.TIPOS) }, { sumar = null; v.sumarTexto(it, m) }, ::pegar)
    }
    compartir?.let { id ->
        val s = sesiones.firstOrNull { it.id == id } ?: return@let
        val cont by produceState<Contenido?>(null, id) { value = v.contenido(id) }
        HojaCompartir(
            s, cont?.analisis?.mapa?.hijos?.isNotEmpty() == true, ocupado, { compartir = null }, { f, bajar -> compartir = null; v.exportar(id, f, bajar) },
        ) {
            compartir = null
            alcance.launch {
                portapapeles.setPrimaryClip(ClipData.newPlainText("Al Grano", v.textoIa(id)))
                if (Build.VERSION.SDK_INT < 33) v.decir("Copiado. Pegalo en el chat de la IA que uses.")
            }
        }
    }
    borrar?.let { id ->
        val s = sesiones.firstOrNull { it.id == id }
        Confirmar(
            "¿Borrar \"${s?.let { nombre(it) }.orEmpty()}\"?", "Se borran el audio, la transcripción y el resumen. No se puede deshacer.", "Borrar", "Cancelar", peligro = true,
            onSi = { borrar = null; v.borrar(id) }, onNo = { borrar = null },
        )
    }
    renombrar?.let { id ->
        CambiarTexto("Cambiar el título", sesiones.firstOrNull { it.id == id }?.let { nombre(it) }.orEmpty(), { renombrar = null; v.renombrar(id, it) }, { renombrar = null })
    }
    nombrar?.let { (id, antes) ->
        CambiarTexto(
            "¿Quién es $antes?", if (antes.startsWith("Persona ")) "" else antes, { nombrar = null; v.nombrar(id, antes, it) }, { nombrar = null },
            "Lo cambio en toda la charla, las tareas y el resumen.",
        )
    }
    if (borrarIa) Confirmar(
        "¿Borrar la IA?", "Liberás unos 4 GB. Tus grabaciones y resúmenes quedan, pero para procesar algo nuevo vas a tener que bajarla otra vez.", "Borrar", "Cancelar", peligro = true,
        onSi = { borrarIa = false; v.borrarIa() }, onNo = { borrarIa = false },
    )
}
