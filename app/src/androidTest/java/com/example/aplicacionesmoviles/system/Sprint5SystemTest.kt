package com.example.aplicacionesmoviles.system

import android.content.Intent
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.AccessibilityPreferences
import com.example.aplicacionesmoviles.qa.QaSystemTestSupport
import com.example.aplicacionesmoviles.ui.AccesibilidadActivity
import com.example.aplicacionesmoviles.ui.ReporteDetalleActivity
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.allOf
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** S51-S52: mensajería y preferencias de accesibilidad. */
@RunWith(AndroidJUnit4::class)
class Sprint5SystemTest : QaSystemTestSupport() {
    @Test fun S51_sprint5_enviaMensajeDesdeDetalle(): Unit = runBlocking {
        val author=account("s51-author"); val publication=publish(author,input(author,"ENCONTRADO","$campaign chat"))
        launch<ReporteDetalleActivity>(Intent(context,ReporteDetalleActivity::class.java).putExtra("publicationId",publication.id))
        waitFor(allOf(withId(R.id.detalleNombre),withText(publication.title),isDisplayed()))
        onView(withId(R.id.btnConsultarReporte)).perform(scrollTo(),click())
        waitFor(allOf(withId(R.id.chatInput),isDisplayed()))
        val message="Consulta QA ${campaign.takeLast(6)}"
        onView(withId(R.id.chatInput)).perform(replaceText(message),closeSoftKeyboard())
        onView(withId(R.id.chatSend)).perform(click())
        waitFor(allOf(withText(message),isDisplayed()),70000); capture("S51_mensaje_enviado")
    }

    @Test fun S52_sprint5_guardaTemaYTamanioDeTexto() {
        launch<AccesibilidadActivity>(Intent(context,AccesibilidadActivity::class.java))
        onView(withId(R.id.accThemeDark)).perform(scrollTo(),click())
        onView(withId(R.id.accTextLarge)).perform(scrollTo(),click())
        onView(withId(R.id.btnGuardarAccesibilidad)).perform(scrollTo(),click())
        waitFor(withText(R.string.acc_saved))
        onView(withText(R.string.acc_saved)).perform(scrollTo())
        onView(withId(R.id.accThemeDark)).check(matches(isChecked()))
        onView(withId(R.id.accTextLarge)).check(matches(isChecked()))
        assertEquals("DARK",AccessibilityPreferences.theme(context)); assertEquals("LARGE",AccessibilityPreferences.text(context))
        capture("S52_preferencias_accesibilidad")
    }
}
