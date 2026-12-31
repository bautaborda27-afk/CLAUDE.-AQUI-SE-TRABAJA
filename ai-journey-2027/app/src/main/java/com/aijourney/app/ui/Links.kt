package com.aijourney.app.ui

import androidx.compose.ui.platform.UriHandler

/** Abre un enlace en el navegador. Acepta direcciones escritas sin "https://". */
fun UriHandler.openLink(url: String) {
    val full = if ("://" in url) url else "https://$url"
    try {
        openUri(full)
    } catch (_: IllegalArgumentException) {
        // Ninguna app puede abrir esa dirección: no hay nada útil para hacer.
    }
}
