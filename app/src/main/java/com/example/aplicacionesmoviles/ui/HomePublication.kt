package com.example.aplicacionesmoviles.ui

/** Presentation model adapted from LineaUno's Reporte, independent of Room and authentication. */
data class HomePublication(
    val id: String,
    val title: String,
    val description: String,
    val station: String,
    val type: Type,
    val createdAt: Long,
    val imageUri: String? = null,
) {
    enum class Type { PERDIDO, ENCONTRADO }
}
