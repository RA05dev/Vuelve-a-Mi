package com.example.aplicacionesmoviles.ui

import com.example.aplicacionesmoviles.data.MatchRules
import com.example.aplicacionesmoviles.data.ReportDetail
import com.example.aplicacionesmoviles.data.ReportStateRules
import org.junit.Assert.*
import org.junit.Test

/** U61-U62: ventana temporal de coincidencias y transición a RECUPERADA. */
class Sprint6UnitTest {
    @Test fun U61_sprint6_evaluaVentanaDeCincoDias() {
        assertTrue(MatchRules.withinFiveDays("2026-11-10", "2026-11-05"))
        assertTrue(MatchRules.withinFiveDays("2026-11-10", "2026-11-15"))
        assertFalse(MatchRules.withinFiveDays("2026-11-10", "2026-11-16"))
        assertTrue("Un hallazgo anterior a la pérdida requiere revisión", MatchRules.reviewDates("PERDIDO", "2026-11-10", "2026-11-09"))
        assertFalse(MatchRules.reviewDates("PERDIDO", "2026-11-10", "2026-11-11"))
    }

    @Test fun U62_sprint6_soloAutorPuedeRecuperarReporteActivo() {
        fun item(author: String = "uid-a", status: String = "ACTIVA") = ReportDetail(
            "00000000-0000-0000-0000-000000000001",author,"Mochila","Descripción válida","PERDIDO",status,
            "2026-11-10","2026-11-12T10:00:00Z","ruta","1","Villa El Salvador","cat","Otros",
        )
        assertTrue(ReportStateRules.canRecover(item(), "uid-a"))
        assertFalse(ReportStateRules.canRecover(item(), "uid-b"))
        assertFalse(ReportStateRules.canRecover(item(status = "RECUPERADA"), "uid-a"))
        assertFalse(ReportStateRules.canRecover(null, "uid-a"))
    }
}
