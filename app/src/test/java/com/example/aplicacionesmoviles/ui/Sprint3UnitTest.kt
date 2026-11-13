package com.example.aplicacionesmoviles.ui

import com.example.aplicacionesmoviles.data.PublicationOption
import com.example.aplicacionesmoviles.data.SearchCatalogs
import com.example.aplicacionesmoviles.data.SearchFilterRules
import com.example.aplicacionesmoviles.data.SearchFilters
import com.example.aplicacionesmoviles.data.SearchStation
import org.junit.Assert.assertEquals
import org.junit.Test

/** U31-U32: reglas locales de los filtros de búsqueda del Sprint 3. */
class Sprint3UnitTest {
    private val catalogs = SearchCatalogs(
        categories = listOf(PublicationOption("documentos", "Documentos")),
        stations = listOf(SearchStation("4", "La Cultura", -12.087, -77.003)),
    )

    @Test fun U31_sprint3_combinaFiltrosValidos() {
        val value = SearchFilterRules.normalize(
            SearchFilters("  mochila azul  ", "documentos", "4", "PERDIDO", "2026-11-01"),
            catalogs,
        )
        assertEquals(SearchFilters("mochila azul", "documentos", "4", "PERDIDO", "2026-11-01"), value)
    }

    @Test fun U32_sprint3_conservaValidosYLimpiaReferenciasInvalidas() {
        val invalid = SearchFilterRules.normalize(
            SearchFilters("  ", "categoria-eliminada", "999", "OTRO", "2026-11-01"),
            catalogs,
        )
        assertEquals(SearchFilters(fromDate = "2026-11-01"), invalid)
        assertEquals(SearchFilters(), SearchFilterRules.normalize(SearchFilters(), catalogs))
    }
}
