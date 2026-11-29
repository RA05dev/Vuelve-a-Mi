package com.example.aplicacionesmoviles.ui

import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.aplicacionesmoviles.BuildConfig
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.*
import com.google.android.gms.maps.*
import com.google.android.gms.maps.model.*
import com.google.android.material.textfield.TextInputLayout

/** Una sola estación seleccionada para la búsqueda de texto, el mapa y el formulario. */
class PublicationStationSelector(
    private val activity: BaseActivity,
    savedMap: Bundle?,
    initiallyExpanded: Boolean = false,
    private val onSelected: (String) -> Unit,
) : DefaultLifecycleObserver {
    private val input = activity.findViewById<AutoCompleteTextView>(R.id.pubEstacion)
    private val inputLayout = activity.findViewById<TextInputLayout?>(R.id.tilPubEstacion)
    private val toggleRow = activity.findViewById<View?>(R.id.pubToggleMap)
    private val toggleLabel = activity.findViewById<TextView?>(R.id.pubToggleMapText)
    private val mapPanel = activity.findViewById<View?>(R.id.pubStationMapPanel)
    private val status = activity.findViewById<TextView>(R.id.pubStationMapStatus)
    private var mapView: MapView? = null
    private var map: GoogleMap? = null
    private var options: List<PublicationOption> = emptyList()
    private var stations: List<SearchStation> = emptyList()
    private var markers: Map<String, Marker> = emptyMap()
    private var selected = ""
    private var syncing = false
    private var enabled = false
    private var unavailable = !BuildConfig.MAPS_CONFIGURED
    var mapExpanded: Boolean = initiallyExpanded
        private set
    private val density get() = activity.resources.displayMetrics.density

    init {
        input.setOnItemClickListener { parent, _, position, _ ->
            select((parent.getItemAtPosition(position) as PublicationOption).id, true)
        }
        input.doAfterTextChanged {
            if (!syncing) {
                // Escribir texto no equivale a elegir una estación válida del catálogo.
                selected = ""; onSelected(""); highlight(); showStatus()
            }
        }
        input.setDropDownBackgroundResource(R.color.app_surface)
        input.dropDownHeight = (220 * density).toInt()
        input.setOnClickListener { openSuggestions() }
        input.setOnFocusChangeListener { _, focused ->
            if (focused) openSuggestions() else input.dismissDropDown()
        }
        inputLayout?.setEndIconOnClickListener {
            if (!enabled) return@setEndIconOnClickListener
            if (input.isPopupShowing) {
                input.dismissDropDown()
            } else {
                input.requestFocus()
                openSuggestions()
            }
        }
        toggleRow?.setOnClickListener {
            if (!enabled) return@setOnClickListener
            hideKeyboard()
            input.dismissDropDown()
            input.clearFocus()
            setMapExpanded(!mapExpanded)
        }
        if (!unavailable) try {
            check(MapsInitializer.initialize(activity) == 0)
            val view = activity.findViewById<MapView>(R.id.pubStationMap)
            view.onCreate(savedMap); mapView = view
            view.getMapAsync { ready ->
                if (activity.isDestroyed || activity.isFinishing) return@getMapAsync
                map = ready
                // Evitar la cámara predeterminada (0,0) mientras llegan las estaciones.
                ready.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(-12.08326, -76.99), 10.5f))
                ready.uiSettings.isMapToolbarEnabled = false
                ready.setOnMarkerClickListener { marker ->
                    if (enabled) (marker.tag as? String)?.let { select(it, false) }
                    true
                }
                setEnabled(enabled); draw()
            }
        } catch (_: Exception) { unavailable = true }
        if (unavailable) activity.findViewById<View>(R.id.pubStationMapHost).visibility = View.GONE
        applyMapPanelVisibility(fit = false)
        showStatus()
        activity.lifecycle.addObserver(this)
    }

    private fun hideKeyboard() {
        (activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(input.windowToken, 0)
    }

    private fun setMapExpanded(expanded: Boolean) {
        mapExpanded = expanded
        applyMapPanelVisibility(fit = expanded)
    }

    private fun applyMapPanelVisibility(fit: Boolean) {
        mapPanel?.visibility = if (mapExpanded) View.VISIBLE else View.GONE
        toggleLabel?.setText(if (mapExpanded) R.string.pub_hide_map else R.string.pub_choose_on_map)
        if (fit) fitCamera()
    }

    private fun openSuggestions() {
        if (!enabled || options.isEmpty()) return
        input.post {
            if (!input.hasFocus() || !enabled) return@post
            val query = if (selected.isEmpty()) input.text.toString() else ""
            (input.adapter as? StationAdapter)?.filter?.filter(query) { count ->
                if (input.hasFocus() && enabled && count > 0 && !activity.isDestroyed) input.showDropDown()
            }
        }
    }

    fun bind(rows: List<PublicationOption>, coordinates: List<SearchStation>, selectedId: String) {
        if (options == rows && stations == coordinates) return
        options = rows; stations = coordinates; selected = selectedId
        input.setAdapter(StationAdapter(activity, rows))
        syncing = true
        input.setText(rows.firstOrNull { it.id == selected }?.name.orEmpty(), false)
        syncing = false
        draw(); showStatus()
    }

    private fun select(id: String, moveCamera: Boolean) {
        val option = options.firstOrNull { it.id == id } ?: return
        selected = id; onSelected(id)
        syncing = true; input.setText(option.name, false); syncing = false
        input.dismissDropDown(); input.clearFocus()
        hideKeyboard()
        highlight(); showStatus()
        if (moveCamera && mapExpanded) markers[id]?.let { map?.animateCamera(CameraUpdateFactory.newLatLngZoom(it.position, 14f)) }
    }

    private fun draw() {
        val ready = map ?: return
        ready.clear()
        markers = TrainMapLayer.draw(ready, stations, density = density)
        highlight()
        fitCamera()
    }

    private fun fitCamera() {
        val ready = map ?: return
        val points = stations.mapNotNull(TrainMapLayer::position)
        mapView?.post {
            val view = mapView ?: return@post
            if (activity.isDestroyed || view.width == 0 || view.height == 0) return@post
            val chosen = markers[selected]
            when {
                chosen != null -> ready.moveCamera(CameraUpdateFactory.newLatLngZoom(chosen.position, 14f))
                points.size == 1 -> ready.moveCamera(CameraUpdateFactory.newLatLngZoom(points.first(), 14f))
                points.size > 1 -> {
                    val bounds = LatLngBounds.builder(); points.forEach { bounds.include(it) }
                    ready.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), (24 * density).toInt()))
                }
            }
        }
    }

    private var highlighted = ""
    private fun highlight() {
        // Solo regenerar el icono anterior y el nuevo al cambiar la selección.
        setOf(highlighted, selected).forEach { id ->
            val marker = markers[id] ?: return@forEach
            marker.setIcon(TrainMapLayer.stationIcon(marker.title.orEmpty(), id == selected, density))
            marker.zIndex = if (id == selected) 3f else 1f
        }
        highlighted = selected
    }

    private fun showStatus() {
        status.text = when {
            unavailable -> activity.getString(R.string.station_inline_unavailable)
            options.isEmpty() -> activity.getString(if (enabled) R.string.station_inline_unavailable else R.string.station_map_loading)
            stations.none { TrainMapLayer.position(it) != null } -> activity.getString(R.string.station_inline_unavailable)
            selected.isNotEmpty() -> activity.getString(R.string.station_map_selected, options.firstOrNull { it.id == selected }?.name.orEmpty())
            else -> ""
        }
        status.visibility = if (status.text.isEmpty()) View.GONE else View.VISIBLE
    }

    fun setEnabled(value: Boolean) {
        enabled = value; input.isEnabled = value
        inputLayout?.isEnabled = value
        toggleRow?.isEnabled = value
        toggleRow?.alpha = if (value) 1f else 0.5f
        map?.uiSettings?.apply { setAllGesturesEnabled(value); isZoomControlsEnabled = value }
        showStatus()
    }

    fun saveState() = Bundle().also { mapView?.onSaveInstanceState(it) }
    fun onLowMemory() { mapView?.onLowMemory() }
    override fun onStart(owner: LifecycleOwner) { mapView?.onStart() }
    override fun onResume(owner: LifecycleOwner) { mapView?.onResume() }
    override fun onPause(owner: LifecycleOwner) { mapView?.onPause() }
    override fun onStop(owner: LifecycleOwner) { mapView?.onStop() }
    override fun onDestroy(owner: LifecycleOwner) { mapView?.onDestroy(); mapView = null; map = null }
}

/** Usa el catálogo original en cada filtro, evitando perder opciones al seguir escribiendo. */
private class StationAdapter(context: Context, private val all: List<PublicationOption>) :
    ArrayAdapter<PublicationOption>(context, R.layout.spinner_estacion_dropdown, all.toMutableList()) {
    private val search = object : Filter() {
        override fun performFiltering(constraint: CharSequence?): FilterResults {
            val rows = StationSearch.filter(all, constraint?.toString().orEmpty())
            return FilterResults().apply { values = rows; count = rows.size }
        }
        override fun publishResults(constraint: CharSequence?, results: FilterResults) {
            val rows = (results.values as? List<*>)?.filterIsInstance<PublicationOption>().orEmpty()
            setNotifyOnChange(false); clear(); addAll(rows); notifyDataSetChanged()
        }
        override fun convertResultToString(resultValue: Any?) = (resultValue as? PublicationOption)?.name.orEmpty()
    }
    override fun getFilter(): Filter = search
}
