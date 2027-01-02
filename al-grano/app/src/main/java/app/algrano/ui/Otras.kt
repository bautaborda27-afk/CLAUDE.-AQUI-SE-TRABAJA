package app.algrano.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import app.algrano.BuildConfig
import app.algrano.datos.Grano
import app.algrano.datos.Sesion
import app.algrano.datos.Tramo
import app.algrano.exportar.Compartir
import app.algrano.exportar.Formato
import app.algrano.ia.EstadoIa
import app.algrano.ia.FaseIa
import app.algrano.ia.Motores

@Composable
private fun campos() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = c.tinta, unfocusedBorderColor = c.paja, cursorColor = c.tinta, focusedLabelColor = c.tinta,
    unfocusedLabelColor = c.suave, focusedContainerColor = c.papel, unfocusedContainerColor = c.papel, errorContainerColor = c.papel,
    focusedTextColor = c.tinta, unfocusedTextColor = c.tinta,
)

@Composable
private fun Renglon(titulo: String, detalle: String, icono: ImageVector? = null, onClick: (() -> Unit)?, fin: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).then(if (onClick != null) Modifier.tocable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icono != null) Icon(icono, null, Modifier.padding(end = 16.dp).size(24.dp), tint = c.tinta)
        Column(Modifier.weight(1f)) {
            Text(titulo, style = Letra.fila, color = c.tinta)
            Text(detalle, Modifier.padding(top = 2.dp), style = Letra.chica, color = c.suave)
        }
        fin()
    }
}

/** Dónde se baja, se pausa y se borra la IA. */
@Composable
fun PantallaIa(
    ia: EstadoIa, faltaLugar: Long, pocaMemoria: Boolean, soloWifiInicial: Boolean,
    onVolver: () -> Unit, onBajar: (Boolean) -> Unit, onPausar: () -> Unit, onBorrar: () -> Unit,
) {
    var soloWifi by rememberSaveable { mutableStateOf(soloWifiInicial) }
    val lista = ia.fase == FaseIa.LISTA
    val andando = ia.fase != FaseIa.FALTA && !lista
    Column(Modifier.fillMaxSize().background(c.fondo).statusBarsPadding()) {
        Encabezado(onVolver)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text(if (lista) "La IA vive en tu teléfono" else "Traé la IA a tu teléfono", style = Letra.titulo, color = c.tinta)
            Text(
                if (lista) "Transcribe y resume sin internet. Podés probarla en modo avión: lo que grabás no sale de acá."
                else "Transcribe y resume acá adentro, sin cuentas y sin mandar tu audio a ningún lado. Internet hace falta una sola vez, para bajarla.",
                Modifier.padding(top = 8.dp), style = Letra.grande, color = c.suave,
            )
            Column(Modifier.fillMaxWidth().padding(top = 24.dp).clip(RoundedCornerShape(24.dp)).background(c.campo).padding(horizontal = 18.dp, vertical = 22.dp)) {
                val onda = remember { List(60) { i -> (110 + 130 * kotlin.math.abs(kotlin.math.sin(i * .7) * kotlin.math.cos(i * .19))).toInt() } }
                val llenos = (ia.avance * 100).toInt()
                TiraDeGranos(
                    onda, remember(llenos) { listOf(Tramo(0, llenos, Grano.IMPORTANTE), Tramo(llenos, 100, Grano.NORMAL)) }, 100,
                    Modifier.fillMaxWidth().height(56.dp), normal = c.sobreCampo.copy(alpha = .28f),
                )
                Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when (ia.fase) {
                            FaseIa.LISTA -> "Lista para usar"
                            FaseIa.BAJANDO -> "Bajando"
                            FaseIa.REVISANDO -> "Revisando que llegó bien"
                            FaseIa.ESPERANDO -> "En espera"
                            FaseIa.FALTA -> if (ia.hecho > 0) "En pausa" else "Sin bajar"
                        },
                        Modifier.weight(1f), style = Letra.firme, color = c.sobreCampo,
                    )
                    Text(if (lista) gigas(Motores.TOTAL) else "${gigas(ia.hecho)} de ${gigas(Motores.TOTAL)}", style = Letra.chica, color = c.sobreCampo)
                }
                ia.aviso?.let { Text(it, Modifier.padding(top = 6.dp), style = Letra.chica, color = c.sobreCampo.copy(alpha = .8f)) }
            }
            if (!lista) Row(
                Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(18.dp))
                    .toggleable(soloWifi, role = Role.Switch) { soloWifi = it; if (andando) onBajar(it) }.padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Bajar solo con Wi-Fi", style = Letra.fila, color = c.tinta)
                    Text("Si lo apagás, usa tus datos: son 3,2 GB.", style = Letra.chica, color = c.suave)
                }
                Switch(
                    soloWifi, null,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = c.grano, checkedThumbColor = c.sobreGrano, uncheckedTrackColor = c.fondo, uncheckedThumbColor = c.suave, uncheckedBorderColor = c.suave,
                    ),
                )
            }
            if (faltaLugar > 0 && !lista) Text(
                "Te faltan ${gigas(faltaLugar)} libres en el teléfono. Borrá algo antes de seguir.", Modifier.padding(top = 12.dp), style = Letra.texto, color = c.colorado,
            )
            if (pocaMemoria) Text(
                "Este teléfono tiene poca memoria RAM. La transcripción debería andar, pero el resumen puede no entrar.",
                Modifier.padding(top = 12.dp), style = Letra.texto, color = c.tinta,
            )
            Text(
                "Una charla de una hora puede llevar entre 20 minutos y una hora, según el teléfono. Trabaja de fondo y te avisa.",
                Modifier.padding(top = 18.dp), style = Letra.chica, color = c.suave,
            )
            Text(
                "Escucha con Parakeet, de Nvidia y Moondream. Reconoce las voces con WeSpeaker. Entiende con Gemma 4, de Google. Son modelos abiertos que corren acá adentro.",
                Modifier.padding(top = 10.dp, bottom = 20.dp), style = Letra.chica, color = c.suave,
            )
        }
        val m = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)
        when {
            lista -> Boton("Borrar la IA y liberar espacio", m, fondo = c.fondo, tinta = c.colorado, onClick = onBorrar)
            andando -> Boton("Pausar", m, Iconos.Pausa, fondo = c.campo, tinta = c.sobreCampo, onClick = onPausar)
            else -> Boton(if (ia.hecho > 0) "Seguir bajando" else "Bajar la IA (${gigas(Motores.TOTAL)})", m, Iconos.Bajar, activo = faltaLugar == 0L) { onBajar(soloWifi) }
        }
    }
}

private fun gigas(b: Long): String =
    if (b < 950_000_000) "${b / 1_000_000} MB" else "%.1f GB".format(java.util.Locale("es", "AR"), b / 1e9)

@Composable
fun PantallaAjustes(ia: EstadoIa, sinLimiteBateria: Boolean, onVolver: () -> Unit, onIa: () -> Unit, onBateria: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().background(c.fondo).statusBarsPadding()) {
        Encabezado(onVolver)
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 8.dp).padding(bottom = 24.dp)) {
            Text("Ajustes", Modifier.padding(horizontal = 12.dp).padding(bottom = 10.dp), style = Letra.titulo, color = c.tinta)
            Renglon(
                "Inteligencia artificial",
                when (ia.fase) {
                    FaseIa.LISTA -> "Está en el teléfono y funciona sin internet."
                    FaseIa.FALTA -> "Falta bajarla. Se hace una sola vez."
                    else -> "Bajando, ${(ia.avance * 100).toInt()}%"
                },
                onClick = onIa,
            ) { if (ia.fase == FaseIa.LISTA) Casilla(true) else Icon(Iconos.Flecha, null, Modifier.size(20.dp), tint = c.suave) }
            Renglon(
                "Grabar con la pantalla apagada",
                if (sinLimiteBateria) "Permitido. El ahorro de batería no la va a cortar." else "Permitile a Al Grano saltear el ahorro de batería para que no se corte.",
                onClick = onBateria,
            ) { if (sinLimiteBateria) Casilla(true) else Icon(Iconos.Flecha, null, Modifier.size(20.dp), tint = c.suave) }
            Renglon(
                "¿Se corta igual?",
                "Algunos Xiaomi, Samsung y Motorola cierran apps por su cuenta. Tocá acá, entrá en Batería y elegí Sin restricciones.",
                onClick = {
                    ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${ctx.packageName}".toUri()))
                },
            ) { Icon(Iconos.Flecha, null, Modifier.size(20.dp), tint = c.suave) }
            Renglon(
                "Dónde queda todo",
                "Solo en este teléfono: el audio, lo transcripto y los resúmenes. Nada se manda a internet, salvo lo que compartas vos. Si desinstalás la app, se borra todo.",
                onClick = null,
            )
            Text("Versión ${BuildConfig.VERSION_NAME}", Modifier.padding(horizontal = 12.dp, vertical = 16.dp), style = Letra.chica, color = c.suave)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Hoja(onCerrar: () -> Unit, contenido: @Composable () -> Unit) {
    ModalBottomSheet(
        onCerrar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.papel,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) { Column(Modifier.padding(horizontal = 8.dp).padding(bottom = 20.dp)) { contenido() } }
}

@Composable
fun HojaSumar(onCerrar: () -> Unit, onArchivo: () -> Unit, onTexto: (String) -> Unit, onPegar: () -> String?) {
    var escribiendo by rememberSaveable { mutableStateOf(false) }
    var texto by rememberSaveable { mutableStateOf("") }
    Hoja(onCerrar) {
        Text("Sumar material", Modifier.padding(horizontal = 12.dp).padding(bottom = 8.dp), style = Letra.seccion, color = c.tinta)
        if (!escribiendo) {
            Renglon("Elegir archivos", "PDF, Word, fotos de la carpeta, audios o videos", Iconos.Archivo, onClick = onArchivo)
            Renglon("Pegar un texto", "Un apunte, un chat o un artículo", Iconos.Pegar, onClick = { texto = onPegar().orEmpty(); escribiendo = true })
            Text(
                "También podés usar Compartir desde WhatsApp u otra app y elegir Al Grano.",
                Modifier.padding(horizontal = 12.dp, vertical = 12.dp), style = Letra.chica, color = c.suave,
            )
        } else {
            OutlinedTextField(
                texto, { texto = it }, Modifier.fillMaxWidth().padding(horizontal = 12.dp).heightIn(min = 160.dp, max = 320.dp),
                placeholder = { Text("Pegá o escribí acá", style = Letra.texto, color = c.suave) }, shape = RoundedCornerShape(16.dp), colors = campos(), textStyle = Letra.texto,
            )
            Boton("Resumir", Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 14.dp), activo = texto.isNotBlank()) { onTexto(texto) }
        }
    }
}

@Composable
fun HojaCompartir(s: Sesion, conMapa: Boolean, ocupado: Boolean, onCerrar: () -> Unit, onExportar: (Formato, Boolean) -> Unit, onCopiar: () -> Unit) {
    Hoja(onCerrar) {
        Text("Compartir", Modifier.padding(horizontal = 12.dp).padding(bottom = 8.dp), style = Letra.seccion, color = c.tinta)
        Formato.entries.filter { (it != Formato.AUDIO || s.tieneAudio) && (it != Formato.MAPA || conMapa) }.forEach { f ->
            Renglon(f.titulo, f.detalle, onClick = { if (!ocupado) onExportar(f, false) }) {
                if (Compartir.PUEDE_DESCARGAR) BotonIcono(Iconos.Bajar, "Guardar ${f.titulo} en Descargas") { if (!ocupado) onExportar(f, true) }
            }
        }
        Boton(
            "Copiar el documento para IA", Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 12.dp), Iconos.Pegar,
            fondo = c.campo, tinta = c.sobreCampo, alto = 52, onClick = onCopiar,
        )
    }
}

@Composable
fun Confirmar(titulo: String, texto: String, si: String, no: String, peligro: Boolean = false, onSi: () -> Unit, onNo: () -> Unit, onCerrar: () -> Unit = onNo) {
    AlertDialog(
        onCerrar, containerColor = c.papel, shape = RoundedCornerShape(24.dp),
        title = { Text(titulo, style = Letra.seccion, color = c.tinta) },
        text = { Text(texto, style = Letra.texto, color = c.suave) },
        confirmButton = { TextButton(onSi) { Text(si, style = Letra.firme, color = if (peligro) c.colorado else c.tostado) } },
        dismissButton = { TextButton(onNo) { Text(no, style = Letra.firme, color = c.suave) } },
    )
}

@Composable
fun CambiarTexto(titulo: String, actual: String, onListo: (String) -> Unit, onCerrar: () -> Unit, ayuda: String? = null) {
    var t by rememberSaveable { mutableStateOf(actual) }
    AlertDialog(
        onCerrar, containerColor = c.papel, shape = RoundedCornerShape(24.dp),
        title = { Text(titulo, style = Letra.seccion, color = c.tinta) },
        text = {
            Column {
                OutlinedTextField(t, { t = it }, Modifier.fillMaxWidth(), singleLine = ayuda != null, shape = RoundedCornerShape(16.dp), colors = campos(), textStyle = Letra.texto)
                if (ayuda != null) Text(ayuda, Modifier.padding(top = 10.dp), style = Letra.chica, color = c.suave)
            }
        },
        confirmButton = { TextButton({ onListo(t) }, enabled = t.isNotBlank()) { Text("Guardar", style = Letra.firme, color = c.tostado) } },
        dismissButton = { TextButton(onCerrar) { Text("Cancelar", style = Letra.firme, color = c.suave) } },
    )
}
