package com.example.aplicacionesmoviles.integration

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.aplicacionesmoviles.qa.QaRemoteTestSupport
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** I41-I42: edición propia y retirada lógica con PostgreSQL real. */
@RunWith(AndroidJUnit4::class)
class Sprint4IntegrationTest : QaRemoteTestSupport() {
    @Test fun I41_sprint4_editaPublicacionPropiaYPersiste(): Unit = runBlocking {
        val a=account("i41"); val value=publish(a)
        val before=detail(a,value.id); val newTitle="$campaign editada"
        a.reports.edit(before.id,before.revision,newTitle,"Descripción modificada y persistida por la integración.",before.categoryId,before.stationId,before.date)
        val after=detail(a,value.id)
        assertEquals(newTitle,after.title)
        assertEquals("Descripción modificada y persistida por la integración.",after.description)
        assertNotEquals(before.revision,after.revision)
    }

    @Test fun I42_sprint4_retiradaActualizaListas(): Unit = runBlocking {
        val a=account("i42"); val value=publish(a); val item=detail(a,value.id)
        a.reports.withdraw(item)
        val community=a.reports.page("COMUNIDAD","ACTIVA","TODOS")
        val ownWithdrawn=a.reports.page("MIAS","RETIRADA","TODOS")
        assertFalse(community.items.any { it.id==value.id })
        assertTrue(ownWithdrawn.items.any { it.id==value.id && it.status=="RETIRADA" })
    }
}
