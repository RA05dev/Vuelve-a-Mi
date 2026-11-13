package com.example.aplicacionesmoviles.integration

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.aplicacionesmoviles.qa.QaRemoteTestSupport
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** I61-I62: recuperación y coincidencias con funciones PostgreSQL reales. */
@RunWith(AndroidJUnit4::class)
class Sprint6IntegrationTest : QaRemoteTestSupport() {
    @Test fun I61_sprint6_registraRecuperacionAutorYFecha(): Unit = runBlocking {
        val a=account("i61"); val value=publish(a); val recovered=a.reports.recover(detail(a,value.id))
        assertEquals("RECUPERADA",recovered.status); assertNotNull(recovered.recoveredAt)
        val rows=JSONArray(a.client.json("GET","/rest/v1/publicaciones?id=eq.${value.id}&select=estado,recuperada_por,recuperada_at"))
        val row=rows.getJSONObject(0)
        assertEquals(a.uid,row.getString("recuperada_por")); assertFalse(row.isNull("recuperada_at"))
    }

    @Test fun I62_sprint6_coincidenciasFiltranUsuariosCategoriaYFecha(): Unit = runBlocking {
        val a=account("i62-a"); val b=account("i62-b")
        val catalogs=a.publications.catalogs(); val category=catalogs.categories.first().id; val station=catalogs.stations.first().id.toInt()
        // Todos los sucesos deben estar en el pasado: el backend rechaza fechas futuras.
        val lost=publish(a,input(a,"PERDIDO","$campaign mochila",category,station,date(-2)))
        val match=publish(b,input(b,"ENCONTRADO","$campaign mochila encontrada",category,station,date(-1)))
        val otherCategory=catalogs.categories.getOrNull(1)?.id ?: category
        val excluded=publish(b,input(b,"ENCONTRADO","$campaign candidato excluido",otherCategory,station,date(-8)))
        val results=a.reports.matches(detail(a,lost.id)).items
        assertTrue(results.any { it.id==match.id })
        assertFalse(results.any { it.id==excluded.id })
        assertTrue(results.all { it.type=="ENCONTRADO" })
    }
}
