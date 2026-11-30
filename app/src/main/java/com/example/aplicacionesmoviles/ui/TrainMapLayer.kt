package com.example.aplicacionesmoviles.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.SearchStation
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.PolylineOptions

/** Recorrido referencial entre estaciones, respetando el orden del catálogo del servidor. */
object TrainMapLayer {
    fun position(station: SearchStation): LatLng? {
        val lat = station.latitude ?: return null
        val lon = station.longitude ?: return null
        return if (lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0)
            LatLng(lat, lon) else null
    }

    /** Los marcadores con resultados se dibujan aparte para conservar sus colores y acciones. */
    fun draw(
        context: Context,
        map: GoogleMap,
        stations: List<SearchStation>,
        excludedMarkers: Set<String> = emptySet(),
        density: Float = 1f,
    ): Map<String, Marker> {
        val routeColor = ContextCompat.getColor(context, R.color.app_line1_route)
        // No unir saltando estaciones sin coordenadas: evitaría representar falsamente ese tramo.
        stations.zipWithNext().forEach { (from, to) ->
            val a = position(from); val b = position(to)
            if (a != null && b != null) map.addPolyline(
                PolylineOptions().add(a, b).color(routeColor).width(8f).zIndex(0f)
            )
        }
        return stations.mapNotNull { station ->
            val point = position(station) ?: return@mapNotNull null
            if (station.id in excludedMarkers) return@mapNotNull null
            val marker = map.addMarker(
                MarkerOptions().position(point).title(station.name)
                    .icon(stationIcon(context, station.name, false, density)).anchor(0.5f, 1f).zIndex(1f)
            ) ?: return@mapNotNull null
            marker.tag = station.id
            station.id to marker
        }.toMap()
    }

    /** Pin con nombre permanente sobre transparencia, sin una tarjeta que oculte el mapa. */
    fun stationIcon(context: Context, name: String, selected: Boolean, density: Float): BitmapDescriptor {
        val color = ContextCompat.getColor(
            context,
            if (selected) R.color.app_accent_text else R.color.app_map_station
        )
        return labeledIcon(name, color, density)
    }

    fun labeledIcon(name: String, color: Int, density: Float): BitmapDescriptor {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f * density; typeface = Typeface.DEFAULT_BOLD }
        val width = (paint.measureText(name) + 8 * density).toInt().coerceAtLeast((24 * density).toInt())
        val height = (48 * density).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        // Un contorno fino ayuda a leer sobre calles y parques sin pintar un fondo rectangular.
        paint.color = Color.WHITE
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 2 * density
        canvas.drawText(name, 4 * density, 13 * density, paint)
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawText(name, 4 * density, 13 * density, paint)
        val cx = width / 2f
        val cy = 28 * density
        val radius = 10 * density
        val pin = Path().apply {
            moveTo(cx, height.toFloat())
            cubicTo(cx - radius * 0.5f, 39 * density, cx - radius, 35 * density, cx - radius, cy)
            cubicTo(cx - radius, cy - radius * 1.33f, cx + radius, cy - radius * 1.33f, cx + radius, cy)
            cubicTo(cx + radius, 35 * density, cx + radius * 0.5f, 39 * density, cx, height.toFloat())
            close()
        }
        canvas.drawPath(pin, paint)
        paint.color = Color.argb(100, 0, 0, 0)
        canvas.drawCircle(cx, cy, 3.5f * density, paint)
        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }
}
