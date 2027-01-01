package app.algrano.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import app.algrano.BuildConfig
import app.algrano.datos.Sesion
import app.algrano.exportar.Compartir
import app.algrano.exportar.Formato
import kotlinx.coroutines.launch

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

@Composable
fun PantallaClave(tieneClave: Boolean, onVolver: () -> Unit, onProbar: suspend (String) -> String?, onLista: () -> Unit, onPegar: () -> String?) {
    var clave by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var probando by remember { mutableStateOf(false) }
    val alcance = rememberCoroutineScope()
    val web = LocalUriHandler.current

    Column(Modifier.fillMaxSize().background(c.fondo).statusBarsPadding().imePadding()) {
        Encabezado(onVolver)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text("Conectar la IA", style = Letra.titulo, color = c.tinta)
            Text(
                "Para transcribir y resumir, Al Grano usa Gemini, de Google. Necesitás una clave propia: hay una gratis y se hace una sola vez.",
                Modifier.padding(top = 8.dp), style = Letra.texto, color = c.suave,
            )
            Paso(1, "Abrí Google AI Studio y entrá con tu cuenta de Google.")
            Boton("Abrir AI Studio", Modifier.padding(start = 40.dp, top = 10.dp), fondo = c.campo, tinta = c.sobreCampo, alto = 48) { web.openUri("https://aistudio.google.com/apikey") }
            Paso(2, "Tocá \"Create API key\" (o \"Crear clave de API\") y copiala.")
            Paso(3, "Volvé acá y pegala.")
            OutlinedTextField(
                clave, { clave = it; error = null }, Modifier.fillMaxWidth().padding(start = 40.dp, top = 10.dp),
                label = { Text(if (tieneClave) "Clave nueva" else "Tu clave", style = Letra.chica) }, singleLine = true, isError = error != null,
                visualTransformation = PasswordVisualTransformation(), shape = RoundedCornerShape(16.dp), colors = campos(), textStyle = Letra.texto,
                trailingIcon = { BotonIcono(Iconos.Pegar, "Pegar") { onPegar()?.let { clave = it.trim(); error = null } } },
            )
            error?.let { Text(it, Modifier.padding(start = 40.dp, top = 6.dp), style = Letra.chica, color = c.colorado) }
            Text(
                "Ojo con lo confidencial: con la clave gratis, Google puede usar lo que le mandás para mejorar sus productos, y puede revisarlo una persona. Si activás el pago en AI Studio, ya no lo usan para eso.",
                Modifier.padding(top = 24.dp, bottom = 20.dp), style = Letra.chica, color = c.suave,
            )
        }
        Boton(
            if (probando) "Probando la clave" else "Probar y guardar",
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp), activo = clave.isNotBlank() && !probando,
        ) {
            probando = true
            alcance.launch {
                error = onProbar(clave)
                probando = false
                if (error == null) onLista()
            }
        }
    }
}

@Composable
private fun Paso(n: Int, t: String) {
    Row(Modifier.padding(top = 22.dp)) {
        Text("$n", Modifier.size(width = 40.dp, height = 28.dp), style = Letra.seccion, color = c.tostado)
        Text(t, Modifier.padding(top = 2.dp), style = Letra.texto, color = c.tinta)
    }
}

@Composable
fun PantallaAjustes(tieneClave: Boolean, sinLimiteBateria: Boolean, onVolver: () -> Unit, onClave: () -> Unit, onBateria: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().background(c.fondo).statusBarsPadding()) {
        Encabezado(onVolver)
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 8.dp).padding(bottom = 24.dp)) {
            Text("Ajustes", Modifier.padding(horizontal = 12.dp).padding(bottom = 10.dp), style = Letra.titulo, color = c.tinta)
            Renglon(
                "Inteligencia artificial", if (tieneClave) "Conectada. Tocá para cambiar la clave." else "Falta conectarla. Es gratis.", onClick = onClave,
            ) { if (tieneClave) Casilla(true) else Icon(Iconos.Flecha, null, Modifier.size(20.dp), tint = c.suave) }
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
                "Las grabaciones y los resúmenes se guardan solo en este teléfono. Para transcribir y resumir, el audio y los archivos se mandan a Gemini, de Google. Si desinstalás la app, se borra todo.",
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
fun CambiarTitulo(actual: String, onListo: (String) -> Unit, onCerrar: () -> Unit) {
    var t by rememberSaveable { mutableStateOf(actual) }
    AlertDialog(
        onCerrar, containerColor = c.papel, shape = RoundedCornerShape(24.dp),
        title = { Text("Cambiar el título", style = Letra.seccion, color = c.tinta) },
        text = { OutlinedTextField(t, { t = it }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = campos(), textStyle = Letra.texto) },
        confirmButton = { TextButton({ onListo(t) }, enabled = t.isNotBlank()) { Text("Guardar", style = Letra.firme, color = c.tostado) } },
        dismissButton = { TextButton(onCerrar) { Text("Cancelar", style = Letra.firme, color = c.suave) } },
    )
}
