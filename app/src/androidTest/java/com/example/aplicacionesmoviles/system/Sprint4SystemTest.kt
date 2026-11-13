package com.example.aplicacionesmoviles.system

import android.content.Intent
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.*
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.qa.QaSystemTestSupport
import com.example.aplicacionesmoviles.ui.BusquedaAvanzadaActivity
import com.example.aplicacionesmoviles.ui.ReporteDetalleActivity
import com.example.aplicacionesmoviles.ui.ReportesActivity
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.anyOf
import org.junit.Test
import org.junit.runner.RunWith

/** S41-S42: edición y retirada desde la interfaz real. */
@RunWith(AndroidJUnit4::class)
class Sprint4SystemTest : QaSystemTestSupport() {

    @Test fun S41_sprint4_consultaYEditaPublicacionPropia(): Unit = runBlocking {
        val value=publish(primary,input(primary,"PERDIDO","$campaign antes de editar")); val edited="$campaign editada desde interfaz"
        launch<ReportesActivity>(Intent(context,ReportesActivity::class.java))
        onView(withId(R.id.reportsMine)).perform(click())
        waitFor(withText(value.title)); onView(withText(value.title)).perform(scrollTo(),click())
        waitFor(allOf(withId(R.id.detalleNombre),withText(value.title),isDisplayed()))
        onView(withId(R.id.btnEditarReporte)).perform(scrollTo(),click())
        waitFor(allOf(withId(R.id.pubNombre),isEnabled())); onView(withId(R.id.pubNombre)).perform(scrollTo(),replaceText(edited),closeSoftKeyboard())
        onView(withId(R.id.pubPublicar)).perform(scrollTo(),click())
        waitFor(anyOf(withText(R.string.edit_report_saved),withText(R.string.edit_report_conflict),
            withText(R.string.pub_error_save),withText(R.string.pub_error_title),withText(R.string.pub_error_description),
            withText(R.string.pub_error_options),withText(R.string.reports_date_invalid)),150000)
        capture("S41_resultado_guardado")
        onView(withText(R.string.edit_report_saved)).check(matches(isDisplayed()))
        onView(withText(R.string.reports_close)).perform(click())
        waitFor(allOf(withId(R.id.detalleNombre),withText(edited),isDisplayed())); capture("S41_edicion_confirmada")
    }

    @Test fun S42_sprint4_retiraYDesapareceDeBusquedaPublica(): Unit = runBlocking {
        val value=publish(primary,input(primary,"PERDIDO","$campaign retirar"))
        launch<ReporteDetalleActivity>(Intent(context,ReporteDetalleActivity::class.java).putExtra("publicationId",value.id))
        waitFor(allOf(withId(R.id.detalleNombre),withText(value.title),isDisplayed()))
        onView(withId(R.id.btnRetirarReporte)).perform(scrollTo(),click())
        onView(withText(R.string.detail_withdraw)).perform(click())
        waitFor(allOf(withId(R.id.detalleSoloLectura),isDisplayed())); capture("S42_reporte_retirado")
        onView(withId(R.id.detailBack)).perform(click())
        launch<BusquedaAvanzadaActivity>(Intent(context,BusquedaAvanzadaActivity::class.java))
        waitFor(allOf(withId(R.id.btnAplicarFiltros),isEnabled()))
        onView(withId(R.id.etBusquedaTitulo)).perform(scrollTo(),replaceText(campaign),closeSoftKeyboard())
        onView(withId(R.id.btnAplicarFiltros)).perform(scrollTo(),click())
        waitFor(withText(R.string.search_empty))
        onView(withText(value.title)).check(doesNotExist())
    }
}
