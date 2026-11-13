package com.example.aplicacionesmoviles.integration

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.aplicacionesmoviles.data.SearchFilters
import com.example.aplicacionesmoviles.qa.QaRemoteTestSupport
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** I31-I32: búsqueda paginada y agrupación del mapa con Supabase real. */
@RunWith(AndroidJUnit4::class)
class Sprint3IntegrationTest : QaRemoteTestSupport() {
    @Test fun I31_sprint3_busquedaPaginadaSinDuplicados(): Unit = runBlocking {
        val a=account("i31")
        val catalogs=a.publications.catalogs(); val category=catalogs.categories.first().id; val station=catalogs.stations.first().id.toInt()
        val first=publish(a,input(a,"PERDIDO","$campaign paginacion uno",category,station,date(-1)))
        val second=publish(a,input(a,"PERDIDO","$campaign paginacion dos",category,station,date()))
        val filters=SearchFilters(campaign,category,station.toString(),"PERDIDO",date(-2))
        val page=a.search.page(filters)
        assertTrue(page.items.map { it.id }.containsAll(listOf(first.id,second.id)))
        // La aplicación solicita la página siguiente desde el último elemento ya mostrado.
        // Usar un elemento intermedio volvería a incluir registros que ya estaban en esta página.
        val cursor=page.items.last()
        val next=a.search.page(filters,cursor)
        assertFalse(next.items.any { it.id==cursor.id })
        assertEquals((page.items+next.items).size,(page.items+next.items).distinctBy { it.id }.size)
    }

    @Test fun I32_sprint3_agrupaResultadosPorEstacionParaMapa(): Unit = runBlocking {
        val a=account("i32")
        val catalogs=a.publications.catalogs(); val category=catalogs.categories.first().id; val station=catalogs.stations.first().id.toInt()
        publish(a,input(a,"PERDIDO","$campaign mapa perdido",category,station))
        publish(a,input(a,"ENCONTRADO","$campaign mapa encontrado",category,station))
        val groups=a.search.map(SearchFilters(text=campaign,category=category,station=station.toString()))
        val group=groups.single { it.stationId==station.toString() }
        assertEquals(2,group.total); assertEquals(1,group.lost); assertEquals(1,group.found)
    }
}
