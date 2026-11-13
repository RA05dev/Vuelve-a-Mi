package com.example.aplicacionesmoviles.ui

import com.example.aplicacionesmoviles.data.Conversation
import com.example.aplicacionesmoviles.data.MessageRules
import org.junit.Assert.*
import org.junit.Test

/** U51-U52: validación del mensaje y estado de conversación del Sprint 5. */
class Sprint5UnitTest {
    @Test fun U51_sprint5_rechazaMensajesVaciosOMayoresA500() {
        assertNull(MessageRules.normalized("   "))
        assertEquals("hola", MessageRules.normalized("  hola  "))
        assertEquals(500, MessageRules.normalized("x".repeat(500))!!.length)
        assertNull(MessageRules.normalized("x".repeat(501)))
    }

    @Test fun U52_sprint5_bloqueoConvierteConversacionEnSoloLectura() {
        fun conversation(status: String = "ACTIVA", blocked: Boolean = false) =
            Conversation("c", "p", "Objeto", status, "autor", "2026-11-12T10:00:00Z", "", blocked)
        assertTrue(MessageRules.canSend(conversation()))
        assertFalse(MessageRules.canSend(conversation(blocked = true)))
        assertFalse(MessageRules.canSend(conversation(status = "RETIRADA")))
        assertFalse(MessageRules.canSend(null))
    }
}
