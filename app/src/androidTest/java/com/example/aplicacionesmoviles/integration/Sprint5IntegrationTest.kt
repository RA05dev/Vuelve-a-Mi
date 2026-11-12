package com.example.aplicacionesmoviles.integration

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.aplicacionesmoviles.data.SupabaseException
import com.example.aplicacionesmoviles.qa.QaRemoteTestSupport
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/** I51-I52: conversación, mensajes y bloqueo entre dos cuentas reales. */
@RunWith(AndroidJUnit4::class)
class Sprint5IntegrationTest : QaRemoteTestSupport() {
    @Test fun I51_sprint5_creaConversacionYEnviaEntreDosCuentas(): Unit = runBlocking {
        val author=account("i51-a"); val visitor=account("i51-b")
        val publication=publish(author)
        val conversation=visitor.messaging.open(publication.id)
        visitor.messaging.send(conversation,UUID.randomUUID().toString(),"¿Podría indicar una característica adicional?")
        val authorConversation=author.messaging.inbox().single { it.id==conversation }
        author.messaging.send(authorConversation.id,UUID.randomUUID().toString(),"Sí, tiene una etiqueta verde.")
        val messages=visitor.messaging.messages(conversation)
        assertEquals(2,messages.size)
        assertEquals(listOf(visitor.uid,author.uid),messages.map { it.sender })
    }

    @Test fun I52_sprint5_persisteHistorialYBloqueo(): Unit = runBlocking {
        val author=account("i52-a"); val visitor=account("i52-b"); val publication=publish(author)
        val conversation=visitor.messaging.open(publication.id)
        visitor.messaging.send(conversation,UUID.randomUUID().toString(),"Mensaje que debe conservarse.")
        visitor.messaging.block(conversation,true)
        assertTrue(author.messaging.header(conversation).blocked)
        assertEquals("Mensaje que debe conservarse.",author.messaging.messages(conversation).single().text)
        try {
            author.messaging.send(conversation,UUID.randomUUID().toString(),"No debe enviarse")
            fail("El bloqueo debía impedir nuevos mensajes")
        } catch (e: SupabaseException) { assertTrue(e.status in 400..499) }
    }
}
