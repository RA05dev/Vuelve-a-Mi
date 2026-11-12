package com.example.aplicacionesmoviles.security

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.aplicacionesmoviles.qa.QaRemoteTestSupport
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/** SEG51-SEG52: privacidad y bloqueo de conversaciones. */
@RunWith(AndroidJUnit4::class)
class Sprint5SecurityTest : QaRemoteTestSupport() {
    @Test fun SEG51_sprint5_terceraCuentaNoConsultaConversacion(): Unit = runBlocking {
        val author=account("seg51-a"); val visitor=account("seg51-b"); val third=account("seg51-c")
        val conversation=visitor.messaging.open(publish(author).id)
        visitor.messaging.send(conversation,UUID.randomUUID().toString(),"Contenido privado de prueba")
        val header=raw(third,"POST","/rest/v1/rpc/consultar_conversacion",JSONObject().put("p_id",conversation))
        val messages=raw(third,"GET","/rest/v1/mensajes?conversacion_id=eq.$conversation&select=id,texto")
        assertEquals(200,header.status); assertEquals(0,JSONArray(header.body).length())
        assertTrue(messages.status in 200..499)
        if(messages.status==200) assertEquals(0,JSONArray(messages.body).length())
        assertFalse(messages.body.contains("Contenido privado"))
    }

    @Test fun SEG52_sprint5_bloqueadoNoEnviaPorFuncionDirecta(): Unit = runBlocking {
        val author=account("seg52-a"); val visitor=account("seg52-b")
        val conversation=visitor.messaging.open(publish(author).id)
        visitor.messaging.block(conversation,true)
        val response=raw(author,"POST","/rest/v1/rpc/enviar_texto",JSONObject()
            .put("p_conversacion",conversation).put("p_id",UUID.randomUUID().toString()).put("p_texto","Intento bloqueado"))
        assertTrue(response.status in 400..499)
        assertTrue(author.messaging.messages(conversation).isEmpty())
    }
}
