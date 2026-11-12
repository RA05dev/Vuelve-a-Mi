package com.example.aplicacionesmoviles.ui

import com.example.aplicacionesmoviles.data.EditValidationError
import com.example.aplicacionesmoviles.data.PublicationEditRules
import com.example.aplicacionesmoviles.data.ReportFilterRules
import org.junit.Assert.*
import org.junit.Test

/** U41-U42: filtros de reportes y validación de edición del Sprint 4. */
class Sprint4UnitTest {
    @Test fun U41_sprint4_clasificaEstadosYTiposPermitidos() {
        assertTrue(ReportFilterRules.validStatus("COMUNIDAD", "ACTIVA"))
        assertTrue(ReportFilterRules.validStatus("COMUNIDAD", "RECUPERADA"))
        assertFalse(ReportFilterRules.validStatus("COMUNIDAD", "RETIRADA"))
        assertTrue(ReportFilterRules.validStatus("MIAS", "RETIRADA"))
        assertTrue(ReportFilterRules.validType("PERDIDO"))
        assertTrue(ReportFilterRules.validType("ENCONTRADO"))
        assertFalse(ReportFilterRules.validType("BORRADOR"))
    }

    @Test fun U42_sprint4_validaCamposDuranteEdicion() {
        fun validate(title: String = "Billetera", description: String = "Descripción válida",
                     category: String = "cat", station: String = "2", date: String = "2026-11-10") =
            PublicationEditRules.validate(title,description,category,station,setOf("cat"),setOf("2"),date,"2026-11-12")

        assertNull(validate())
        assertEquals(EditValidationError.TITLE, validate(title = "ab"))
        assertEquals(EditValidationError.DESCRIPTION, validate(description = "corta"))
        assertEquals(EditValidationError.OPTIONS, validate(category = "otra"))
        assertEquals(EditValidationError.DATE, validate(date = "2026-11-13"))
        assertEquals(EditValidationError.DATE, validate(date = "2026-02-30"))
    }
}
