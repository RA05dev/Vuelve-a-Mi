package com.example.aplicacionesmoviles.performance

import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.aplicacionesmoviles.data.SearchFilters
import com.example.aplicacionesmoviles.qa.QaRemoteTestSupport
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class PublicationPerformanceTest : QaRemoteTestSupport() {

    @Test
    fun PERF02_publicaObjetoPerdido(): Unit = runBlocking {
        val qa = account("perf02")
        val template = input(qa, "PERDIDO", "$campaign objeto perdido")
        val photo = jpeg
        val publications = qa.publications
        measure("PERF-02", prepare = {
            template.copy(id = UUID.randomUUID().toString())
        }, operation = { publication ->
            // El repositorio confirma el estado ACTIVA antes de devolver el control.
            publications.publish(publication, photo)
        }) { }
    }

    @Test
    fun PERF03_buscaPublicacionPorTexto(): Unit = runBlocking {
        val qa = account("perf03")
        val publication = publish(qa, input(qa, "PERDIDO", "$campaign objeto buscado"))
        val filters = SearchFilters(text = publication.title)
        val search = qa.search
        measure("PERF-03", { Unit }, { search.page(filters) }) { page ->
            assertTrue(page.items.any { it.id == publication.id })
        }
    }

    @Test
    fun PERF04_consultaDetalle(): Unit = runBlocking {
        val qa = account("perf04")
        val publication = publish(qa)
        val reports = qa.reports
        measure("PERF-04", { Unit }, { reports.detail(publication.id) }) { detail ->
            assertEquals(publication.id, detail.id)
            assertEquals("ACTIVA", detail.status)
        }
    }

    @Test
    fun PERF05_listaMisReportes(): Unit = runBlocking {
        val qa = account("perf05")
        val publication = publish(qa)
        val reports = qa.reports
        measure("PERF-05", { Unit }, { reports.page("MIAS", "ACTIVA", "TODOS") }) { page ->
            assertTrue(page.items.any { it.id == publication.id && it.status == "ACTIVA" })
        }
    }

    private suspend fun <Input, Result> measure(
        case: String,
        prepare: () -> Input,
        operation: suspend (Input) -> Result,
        verify: (Result) -> Unit,
    ) {
        repeat(2) { verify(operation(prepare())) }
        val times = List(10) { index ->
            val input = prepare()
            val start = SystemClock.elapsedRealtime()
            val result = operation(input)
            val elapsed = SystemClock.elapsedRealtime() - start
            verify(result)
            Log.i("PERF_SEARCH", "$case muestra=${index + 1}; tiempo_ms=$elapsed")
            elapsed
        }
        val sorted = times.sorted()
        val median = (sorted[4] + sorted[5]) / 2.0
        Log.i(
            "PERF_SEARCH",
            "$case resumen; n=${times.size}; promedio_ms=${times.average()}; mediana_ms=$median; " +
                "p95_ms=${sorted.last()}; minimo_ms=${sorted.first()}; maximo_ms=${sorted.last()}"
        )
    }
}
