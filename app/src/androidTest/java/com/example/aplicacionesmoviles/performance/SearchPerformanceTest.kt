package com.example.aplicacionesmoviles.performance

import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.aplicacionesmoviles.BuildConfig
import com.example.aplicacionesmoviles.data.SearchFilters
import com.example.aplicacionesmoviles.qa.QaRemoteTestSupport
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SearchPerformanceTest : QaRemoteTestSupport() {

    @Test
    fun PERF01_mideBusquedaYMapaDesdeElDispositivo(): Unit = runBlocking {
        val qa = account("performance")
        val filtros = SearchFilters()

        suspend fun consultar(): Pair<Int, Int> = coroutineScope {
            val publicaciones = async { qa.search.page(filtros) }
            val estaciones = async { qa.search.map(filtros) }
            publicaciones.await().items.size to estaciones.await().size
        }

        Log.i(
            TAG,
            "entorno; app=${BuildConfig.VERSION_NAME}; fabricante=${Build.MANUFACTURER}; " +
                "modelo=${Build.MODEL}; android=${Build.VERSION.RELEASE}; api=${Build.VERSION.SDK_INT}"
        )

        // Calienta la app y la conexión. Estas ejecuciones no forman parte de la muestra.
        repeat(WARM_UP_RUNS) { consultar() }

        val tiempos = mutableListOf<Long>()
        repeat(MEASURED_RUNS) { indice ->
            val inicio = SystemClock.elapsedRealtime()
            val (cantidadPublicaciones, cantidadEstaciones) = consultar()
            val duracion = SystemClock.elapsedRealtime() - inicio

            tiempos += duracion
            Log.i(
                TAG,
                "muestra=${indice + 1}; tiempo_ms=$duracion; " +
                    "publicaciones=$cantidadPublicaciones; estaciones=$cantidadEstaciones"
            )
        }

        val ordenados = tiempos.sorted()
        val mediana = (ordenados[4] + ordenados[5]) / 2.0
        val promedio = tiempos.average()
        val p95 = ordenados[9]

        Log.i(
            TAG,
            "resumen; n=${tiempos.size}; promedio_ms=$promedio; mediana_ms=$mediana; " +
                "p95_ms=$p95; minimo_ms=${ordenados.first()}; maximo_ms=${ordenados.last()}"
        )

        assertEquals(MEASURED_RUNS, tiempos.size)
    }

    private companion object {
        const val TAG = "PERF_SEARCH"
        const val WARM_UP_RUNS = 2
        const val MEASURED_RUNS = 10
    }
}
