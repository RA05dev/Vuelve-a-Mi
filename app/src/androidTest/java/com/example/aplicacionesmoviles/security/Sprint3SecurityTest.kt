package com.example.aplicacionesmoviles.security

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.aplicacionesmoviles.qa.QaRemoteTestSupport
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** SEG31-SEG32: autenticación y RLS de búsqueda. */
@RunWith(AndroidJUnit4::class)
class Sprint3SecurityTest : QaRemoteTestSupport() {
    @Test fun SEG31_sprint3_consultaAnonimaNoObtienePublicaciones(): Unit = runBlocking {
        val a=account("seg31"); val publication=publish(a)
        val response=raw(null,"POST","/rest/v1/rpc/buscar_publicaciones",JSONObject()
            .put("p_texto",campaign).put("p_limite",30))
        assertTrue("La función no debe estar disponible para anon: ${response.status}",response.status in 400..499)
        assertFalse(response.body.contains(publication.id))
    }

    @Test fun SEG32_sprint3_rlsOcultaBorradoresAjenos(): Unit = runBlocking {
        val a=account("seg32-a"); val b=account("seg32-b"); val value=draft(b)
        val path="/rest/v1/publicaciones?id=eq.${value.id}&select=id,estado,autor_uid"
        val hidden=raw(a,"GET",path); val own=raw(b,"GET",path)
        assertEquals(200,hidden.status); assertEquals(0,JSONArray(hidden.body).length())
        assertEquals(1,JSONArray(own.body).length())
        assertEquals("BORRADOR",JSONArray(own.body).getJSONObject(0).getString("estado"))
    }
}
