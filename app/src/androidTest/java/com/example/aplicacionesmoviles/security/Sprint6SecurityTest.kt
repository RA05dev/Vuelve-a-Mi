package com.example.aplicacionesmoviles.security

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.aplicacionesmoviles.qa.QaRemoteTestSupport
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** SEG61-SEG62: recuperación por autor y minimización de datos en coincidencias. */
@RunWith(AndroidJUnit4::class)
class Sprint6SecurityTest : QaRemoteTestSupport() {
    @Test fun SEG61_sprint6_otroUsuarioNoMarcaRecuperada(): Unit = runBlocking {
        val attacker=account("seg61-a"); val owner=account("seg61-b"); val value=publish(owner); val item=detail(owner,value.id)
        val response=raw(attacker,"POST","/rest/v1/rpc/recuperar_publicacion",JSONObject()
            .put("p_id",item.id).put("p_revision",item.revision),"recuperación por usuario ajeno")
        assertDeniedOrEmpty("La recuperación ajena",response)
        assertEquals("ACTIVA",detail(owner,value.id).status)
    }

    @Test fun SEG62_sprint6_coincidenciasNoRevelanDatosPrivados(): Unit = runBlocking {
        val owner=account("seg62-a"); val candidateOwner=account("seg62-b")
        val catalogs=owner.publications.catalogs(); val category=catalogs.categories.first().id; val station=catalogs.stations.first().id.toInt()
        val source=publish(owner,input(owner,"PERDIDO","$campaign fuente",category,station,date()))
        val candidate=publish(candidateOwner,input(candidateOwner,"ENCONTRADO","$campaign candidato",category,station,date(-1)))
        val response=raw(owner,"POST","/rest/v1/rpc/coincidencias_publicacion",JSONObject().put("p_id",source.id))
        assertEquals(200,response.status)
        val rows=JSONArray(response.body); val row=(0 until rows.length()).map { rows.getJSONObject(it) }.single { it.getString("id")==candidate.id }
        val forbidden=setOf("autor_uid","firebase_uid","correo","email","telefono","recuperada_por")
        assertTrue("La respuesta expuso campos privados: ${forbidden.filter { row.has(it) }}",forbidden.none { row.has(it) })
    }
}
