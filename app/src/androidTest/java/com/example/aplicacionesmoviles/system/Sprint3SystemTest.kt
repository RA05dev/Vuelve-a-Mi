package com.example.aplicacionesmoviles.system

import android.content.Intent
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.qa.QaSystemTestSupport
import com.example.aplicacionesmoviles.ui.BusquedaAvanzadaActivity
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.allOf
import org.junit.Test
import org.junit.runner.RunWith

/** S31-S32: recorridos de búsqueda por lista, filtros y mapa. */
@RunWith(AndroidJUnit4::class)
class Sprint3SystemTest : QaSystemTestSupport() {
    @Test fun S31_sprint3_buscaConFiltrosYAbreResultado(): Unit = runBlocking {
        val value=publish(primary,input(primary,"PERDIDO","$campaign resultado filtrado"))
        launch<BusquedaAvanzadaActivity>(Intent(context,BusquedaAvanzadaActivity::class.java).putExtra("textoInicial",campaign))
        waitFor(allOf(withText(value.title),isDisplayed()))
        onView(withId(R.id.rbPerdido)).perform(click())
        onView(withId(R.id.btnAplicarFiltros)).perform(scrollTo(),click())
        waitFor(allOf(withText(value.title),isDisplayed()))
        onView(withText(value.title)).perform(scrollTo(),click())
        waitFor(allOf(withId(R.id.detalleNombre),withText(value.title),isDisplayed()))
        capture("S31_busqueda_filtrada_detalle")
    }

    @Test fun S32_sprint3_cambiaEntreListaYMapa(): Unit = runBlocking {
        val value=publish(primary,input(primary,"ENCONTRADO","$campaign resultado mapa"))
        launch<BusquedaAvanzadaActivity>(Intent(context,BusquedaAvanzadaActivity::class.java).putExtra("textoInicial",campaign))
        waitFor(allOf(withText(value.title),isDisplayed()))
        onView(withId(R.id.searchMapMode)).perform(scrollTo(),click())
        onView(withId(R.id.searchMapPanel)).check(matches(isDisplayed()))
        capture("S32_modo_mapa")
        onView(withId(R.id.searchListMode)).perform(scrollTo(),click())
        onView(withText(value.title)).perform(scrollTo(),click())
        waitFor(allOf(withId(R.id.detalleNombre),withText(value.title),isDisplayed()))
    }
}
