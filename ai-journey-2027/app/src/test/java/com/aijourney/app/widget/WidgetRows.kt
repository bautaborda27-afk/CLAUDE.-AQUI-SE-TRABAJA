package com.aijourney.app.widget

import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

/** Una fila de tarea tal como queda en la pantalla de inicio: la vista que recibe el toque, su texto y su casilla. */
internal class RowView(val view: View, val text: String, val isDone: Boolean)

internal fun View.descendants(): List<View> =
    listOf(this) + ((this as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { g.getChildAt(it).descendants() } } ?: emptyList())

internal fun List<View>.texts(): List<String> = filterIsInstance<TextView>().map { it.text.toString() }

internal fun List<View>.taskRows(): List<RowView> = filterIsInstance<ImageView>()
    .filter { it.contentDescription == "Hecha" || it.contentDescription == "Pendiente" }
    .map { box ->
        val row = generateSequence(box.parent as? View) { it.parent as? View }.first { it.hasOnClickListeners() }
        RowView(row, row.descendants().texts().filter { it.isNotEmpty() }.joinToString(), box.contentDescription == "Hecha")
    }
