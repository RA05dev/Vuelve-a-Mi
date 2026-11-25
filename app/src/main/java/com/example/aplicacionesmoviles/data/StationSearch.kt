package com.example.aplicacionesmoviles.data

import java.text.Normalizer
import java.util.Locale

/** Permite buscar fragmentos sin distinguir mayúsculas ni tildes. */
object StationSearch {
    private fun normalize(value: String) = Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
    fun filter(stations: List<PublicationOption>, query: String): List<PublicationOption> {
        val terms = normalize(query).split(Regex("\\s+")).filter { it.isNotEmpty() }
        return stations.filter { station -> terms.all { normalize(station.name).contains(it) } }
    }
}
