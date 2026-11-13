package com.example.aplicacionesmoviles.system

import android.content.Intent
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.qa.QaSystemTestSupport
import com.example.aplicacionesmoviles.ui.ReporteDetalleActivity
import com.example.aplicacionesmoviles.ui.ReportesActivity
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.allOf
import org.junit.Test
import org.junit.runner.RunWith

/** S61-S62: recuperación y recorrido desde coincidencias hasta el chat. */
@RunWith(AndroidJUnit4::class)
class Sprint6SystemTest : QaSystemTestSupport() {
    @Test fun S61_sprint6_marcaRecuperadaYLaMuestraEnReportes(): Unit = runBlocking {
        val value=publish(primary,input(primary,"PERDIDO","$campaign recuperar"))
        launch<ReporteDetalleActivity>(Intent(context,ReporteDetalleActivity::class.java).putExtra("publicationId",value.id))
        waitFor(allOf(withId(R.id.detalleNombre),withText(value.title),isDisplayed()))
        onView(withId(R.id.btnRecuperarReporte)).perform(scrollTo(),click())
        onView(withId(R.id.recoverAcknowledged)).perform(click()); onView(withText(R.string.recover_confirm)).perform(click())
        waitFor(allOf(withId(R.id.detalleSoloLectura),isDisplayed())); capture("S61_recuperacion_confirmada")
        onView(withId(R.id.detailBack)).perform(click())
        launch<ReportesActivity>(Intent(context,ReportesActivity::class.java))
        onView(withId(R.id.reportsMine)).perform(click()); onView(withId(R.id.reportsRecovered)).perform(click())
        waitFor(withText(value.title)); onView(withText(value.title)).perform(scrollTo())
    }

    @Test fun S62_sprint6_abreCoincidenciaYAccedeAlChat(): Unit = runBlocking {
        val other=account("s62-other"); val catalogs=primary.publications.catalogs()
        val category=catalogs.categories.first().id; val station=catalogs.stations.first().id.toInt()
        val source=publish(primary,input(primary,"PERDIDO","$campaign fuente",category,station,date(-2)))
        val candidate=publish(other,input(other,"ENCONTRADO","$campaign coincidencia",category,station,date(-1)))
        launch<ReporteDetalleActivity>(Intent(context,ReporteDetalleActivity::class.java)
            .putExtra("publicationId",source.id).putExtra("showMatches",true))
        waitFor(withText(candidate.title),70000); onView(withText(candidate.title)).perform(scrollTo(),click())
        waitFor(allOf(withId(R.id.detalleNombre),withText(candidate.title),isDisplayed()))
        onView(withId(R.id.btnConsultarReporte)).perform(scrollTo(),click())
        waitFor(allOf(withId(R.id.chatInput),isDisplayed())); capture("S62_coincidencia_chat")
    }
}
