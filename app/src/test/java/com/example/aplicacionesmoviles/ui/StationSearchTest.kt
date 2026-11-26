package com.example.aplicacionesmoviles.ui

import com.example.aplicacionesmoviles.data.PublicationOption
import com.example.aplicacionesmoviles.data.StationSearch
import org.junit.Assert.*
import org.junit.Test

class StationSearchTest {
    private val stations = listOf(PublicationOption("1", "Villa El Salvador"), PublicationOption("2", "María Auxiliadora"), PublicationOption("3", "San Juan"))
    @Test fun encuentraFragmentosSinTildesNiMayusculas() {
        assertEquals(listOf(stations[1]), StationSearch.filter(stations, " MARIA aux "))
        assertEquals(listOf(stations[0]), StationSearch.filter(stations, "salv"))
    }
    @Test fun consultaVaciaRecuperaCatalogoEnSuOrden() {
        assertEquals(stations, StationSearch.filter(stations, " "))
    }
    @Test fun textoInexistenteNoSeleccionaUnaEstacion() {
        assertTrue(StationSearch.filter(stations, "estación inexistente").isEmpty())
    }
}
