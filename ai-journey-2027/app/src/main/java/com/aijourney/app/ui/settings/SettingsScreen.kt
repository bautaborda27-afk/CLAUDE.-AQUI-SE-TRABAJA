package com.aijourney.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aijourney.app.BuildConfig
import com.aijourney.app.R
import com.aijourney.app.data.Accent
import com.aijourney.app.ui.JourneyViewModel
import com.aijourney.app.ui.components.AppIcon
import com.aijourney.app.ui.components.ConfirmDialog
import com.aijourney.app.ui.components.FlushStart
import com.aijourney.app.ui.components.QuietButton
import com.aijourney.app.ui.components.ScreenHeader
import com.aijourney.app.ui.components.ScreenPadding
import com.aijourney.app.ui.components.SectionTitle
import com.aijourney.app.ui.theme.Ink
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(viewModel: JourneyViewModel, onBack: () -> Unit) {
    val accent by viewModel.accent.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var widgetMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var backupMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingImport by rememberSaveable { mutableStateOf<android.net.Uri?>(null) }
    var askReset by rememberSaveable { mutableStateOf(false) }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch { backupMessage = viewModel.exportTo(uri) }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> pendingImport = uri }

    fun addWidget(large: Boolean) {
        widgetMessage = if (viewModel.requestWidget(large)) {
            null
        } else {
            "Tu pantalla de inicio no permite agregarlo desde acá. Mantené presionado un espacio libre, tocá Widgets y buscá AI Journey 2027."
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Configuración", onBack = onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding).padding(bottom = 24.dp).navigationBarsPadding()) {
            SectionTitle("Widget", Modifier.padding(top = 0.dp))
            Body("Mostrá la rutina de hoy en la pantalla de inicio y marcá tareas sin abrir la app. Para pasar de un tamaño al otro, mantenelo presionado y arrastrá los bordes.")
            QuietButton("Agregar widget compacto", FlushStart, icon = R.drawable.ic_add) { addWidget(large = false) }
            QuietButton("Agregar widget grande", FlushStart, icon = R.drawable.ic_add) { addWidget(large = true) }
            widgetMessage?.let { Message(it) }

            SectionTitle("Color de acento")
            Accent.entries.forEach { option ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .selectable(selected = option == accent, role = Role.RadioButton) { viewModel.setAccent(option) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(20.dp).clip(CircleShape).background(Color(option.argb)))
                    Spacer(Modifier.width(14.dp))
                    Text(option.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    if (option == accent) AppIcon(R.drawable.ic_check, tint = Ink.Text)
                }
            }

            SectionTitle("Copia de seguridad")
            Body("Tus datos están solo en este teléfono. Guardá una copia de vez en cuando para no perderlos si lo cambiás.")
            QuietButton("Guardar copia", FlushStart) { export.launch("ai-journey-${LocalDate.now()}.json") }
            QuietButton("Restaurar copia", FlushStart) { import.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }
            backupMessage?.let { Message(it) }

            SectionTitle("Empezar de cero")
            Body("Borra todas las tareas, el historial, los objetivos y los proyectos, y vuelve a cargar el plan inicial.")
            QuietButton("Borrar todos los datos", FlushStart, color = Ink.Danger) { askReset = true }

            Text(
                "AI Journey 2027, versión ${BuildConfig.VERSION_NAME}. Funciona sin conexión y no envía datos.",
                style = MaterialTheme.typography.bodySmall,
                color = Ink.Faint,
                modifier = Modifier.padding(top = 32.dp),
            )
        }
    }

    pendingImport?.let { uri ->
        ConfirmDialog(
            title = "Restaurar esta copia",
            body = "Reemplaza todo lo que hay ahora en la app por lo que contiene el archivo.",
            confirm = "Restaurar",
            onDismiss = { pendingImport = null },
            onConfirm = { scope.launch { backupMessage = viewModel.importFrom(uri) } },
        )
    }
    if (askReset) {
        ConfirmDialog(
            title = "Borrar todos los datos",
            body = "Se pierde todo tu historial. Si querés conservarlo, guardá una copia antes.",
            confirm = "Borrar todo",
            onDismiss = { askReset = false },
            onConfirm = viewModel::reset,
        )
    }
}

@Composable
private fun Body(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = Ink.Soft, modifier = Modifier.padding(bottom = 4.dp))

@Composable
private fun Message(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = Ink.Text, modifier = Modifier.padding(top = 4.dp))
