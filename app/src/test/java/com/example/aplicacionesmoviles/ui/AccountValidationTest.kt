package com.example.aplicacionesmoviles.ui

import org.junit.Assert.*
import org.junit.Test

class AccountValidationTest {
    @Test fun rejectsBlankAndOversizedNames() {
        assertFalse(AccountValidation.validName("   "))
        assertFalse(AccountValidation.validName("a".repeat(101)))
        assertTrue(AccountValidation.validName(" Grabiel "))
    }
    @Test fun requiresAnEmailAndRegistrationPasswordLength() {
        assertFalse(AccountValidation.validEmail("persona@"))
        assertFalse(AccountValidation.validEmail("dos personas@example.com"))
        assertTrue(AccountValidation.validEmail("persona@example.com"))
        assertFalse(AccountValidation.validPassword("12345"))
        assertTrue(AccountValidation.validPassword("ab cd "))
    }
}
