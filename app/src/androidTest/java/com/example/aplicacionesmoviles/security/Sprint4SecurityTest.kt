package com.example.aplicacionesmoviles.security

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.aplicacionesmoviles.qa.QaRemoteTestSupport
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** SEG41-SEG42: autoría de edición/retiro y ocultamiento de retiradas. */
@RunWith(AndroidJUnit4::class)
class Sprint4SecurityTest : QaRemoteTestSupport() {
    @Test fun SEG41_sprint4_impideEditarORetirarPublicacionAjena(): Unit = runBlocking {
        val attacker=account("seg41-a"); val owner=account("seg41-b"); val value=publish(owner); val item=detail(owner,value.id)
        val edit=raw(attacker,"POST","/rest/v1/rpc/editar_publicacion",JSONObject()
            .put("p_id",item.id).put("p_revision",item.revision).put("p_titulo","Título alterado")
            .put("p_descripcion",item.description).put("p_categoria",item.categoryId)
            .put("p_estacion",item.stationId.toInt()).put("p_fecha",item.date),"edición por usuario ajeno")
        val withdraw=raw(attacker,"POST","/rest/v1/rpc/retirar_publicacion",JSONObject()
            .put("p_id",item.id).put("p_revision",item.revision),"retiro por usuario ajeno")
        assertDeniedOrEmpty("La edición ajena",edit)
        assertDeniedOrEmpty("El retiro ajeno",withdraw)
        val unchanged=detail(owner,value.id)
        assertEquals("ACTIVA",unchanged.status); assertEquals(value.title,unchanged.title)
    }

    @Test fun SEG42_sprint4_noExponeRetiradaAjenaPorRutaDirecta(): Unit = runBlocking {
        val reader=account("seg42-a"); val owner=account("seg42-b"); val value=publish(owner); owner.reports.withdraw(detail(owner,value.id))
        val path="/rest/v1/publicaciones?id=eq.${value.id}&select=id,estado,autor_uid"
        val hidden=raw(reader,"GET",path); val own=raw(owner,"GET",path)
        assertEquals(200,hidden.status); assertEquals(0,JSONArray(hidden.body).length())
        assertEquals("RETIRADA",JSONArray(own.body).getJSONObject(0).getString("estado"))
    }
}
