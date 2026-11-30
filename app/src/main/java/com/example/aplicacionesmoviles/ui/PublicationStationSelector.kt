package com.example.aplicacionesmoviles.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.aplicacionesmoviles.BuildConfig
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.PublicationOption
import com.example.aplicacionesmoviles.data.SearchStation
import com.example.aplicacionesmoviles.data.StationSearch
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.MapsInitializer
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.Marker
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.textfield.TextInputLayout

/** Una sola estación seleccionada compartida entre el BottomSheet, el mapa y el formulario. */
class PublicationStationSelector(
    private val activity: BaseActivity,
    savedMap: Bundle?,
    initiallyExpanded: Boolean = false,
    private val onSelected: (String) -> Unit,
) : DefaultLifecycleObserver {
    private val input = activity.findViewById<TextView>(R.id.pubEstacion)
    private val inputLayout = activity.findViewById<TextInputLayout?>(R.id.tilPubEstacion)
    private val toggleRow = activity.findViewById<View?>(R.id.pubToggleMap)
    private val toggleLabel = activity.findViewById<TextView?>(R.id.pubToggleMapText)
    private val mapPanel = activity.findViewById<View?>(R.id.pubStationMapPanel)
    private val status = activity.findViewById<TextView>(R.id.pubStationMapStatus)
    private var stationSheet: BottomSheetDialog? = null
    private var mapView: MapView? = null
    private var map: GoogleMap? = null
    private var options: List<PublicationOption> = emptyList()
    private var stations: List<SearchStation> = emptyList()
    private var markers: Map<String, Marker> = emptyMap()
    private var selected = ""
    private var enabled = false
    private var unavailable = !BuildConfig.MAPS_CONFIGURED
    var mapExpanded: Boolean = initiallyExpanded
        private set
    private val density get() = activity.resources.displayMetrics.density

    init {
        val openPicker = {
            if (enabled && options.isNotEmpty()) {
                hideKeyboard()
                showStationSheet()
            }
        }
        input.setOnClickListener { openPicker() }
        inputLayout?.setEndIconOnClickListener { openPicker() }
        inputLayout?.setStartIconOnClickListener { openPicker() }
        toggleRow?.setOnClickListener {
            if (!enabled) return@setOnClickListener
            hideKeyboard()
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
        val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val token = activity.currentFocus?.windowToken ?: input.windowToken
        imm.hideSoftInputFromWindow(token, 0)
        activity.currentFocus?.clearFocus()
    }

    private fun showStationSheet() {
        stationSheet?.dismiss()
        val sheet = BottomSheetDialog(activity)
        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_seleccionar_estacion, null)
        val searchInput = view.findViewById<EditText>(R.id.etBuscarEstacion)
        val clearSearch = view.findViewById<View>(R.id.btnLimpiarBuscarEstacion)
        val emptyView = view.findViewById<View>(R.id.txtSinEstaciones)
        val listView = view.findViewById<ListView>(R.id.listEstaciones)

        val adapter = StationSheetAdapter(activity, options, selected)
        listView.adapter = adapter
        val selectedIndex = options.indexOfFirst { it.id == selected }
        if (selectedIndex >= 0) listView.setSelection(selectedIndex)

        fun applyFilter(query: String) {
            val filtered = StationSearch.filter(options, query)
            adapter.submit(filtered)
            emptyView.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
            listView.visibility = if (filtered.isEmpty()) View.GONE else View.VISIBLE
            clearSearch.visibility = if (query.isNotEmpty()) View.VISIBLE else View.GONE
        }

        searchInput.doAfterTextChanged { applyFilter(it?.toString().orEmpty()) }
        clearSearch.setOnClickListener { searchInput.setText("") }
        view.findViewById<View>(R.id.btnCerrarEstaciones).setOnClickListener { sheet.dismiss() }
        listView.setOnItemClickListener { _, _, position, _ ->
            val chosen = adapter.getItem(position)
            select(chosen.id, moveCamera = true)
            sheet.dismiss()
        }

        sheet.setContentView(view)
        sheet.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )
        sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        sheet.behavior.skipCollapsed = true
        sheet.setOnDismissListener { if (stationSheet === sheet) stationSheet = null }
        stationSheet = sheet
        sheet.show()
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

    fun bind(rows: List<PublicationOption>, coordinates: List<SearchStation>, selectedId: String) {
        if (options == rows && stations == coordinates) return
        options = rows; stations = coordinates; selected = selectedId
        input.text = rows.firstOrNull { it.id == selected }?.name.orEmpty()
        draw(); showStatus()
    }

    private fun select(id: String, moveCamera: Boolean) {
        val option = options.firstOrNull { it.id == id } ?: return
        selected = id
        onSelected(id)
        input.text = option.name
        hideKeyboard()
        highlight()
        showStatus()
        if (moveCamera && mapExpanded) {
            markers[id]?.let { map?.animateCamera(CameraUpdateFactory.newLatLngZoom(it.position, 14f)) }
        }
    }

    private fun draw() {
        val ready = map ?: return
        ready.clear()
        markers = TrainMapLayer.draw(activity, ready, stations, density = density)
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
            marker.setIcon(TrainMapLayer.stationIcon(activity, marker.title.orEmpty(), id == selected, density))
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
        enabled = value
        input.isEnabled = value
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
    override fun onStop(owner: LifecycleOwner) {
        stationSheet?.dismiss()
        stationSheet = null
        mapView?.onStop()
    }
    override fun onDestroy(owner: LifecycleOwner) {
        stationSheet?.dismiss()
        stationSheet = null
        mapView?.onDestroy()
        mapView = null
        map = null
    }
}

private class StationSheetAdapter(
    private val context: Context,
    initial: List<PublicationOption>,
    private val selectedId: String,
) : BaseAdapter() {
    private var rows: List<PublicationOption> = initial

    fun submit(items: List<PublicationOption>) {
        rows = items
        notifyDataSetChanged()
    }

    override fun getCount(): Int = rows.size
    override fun getItem(position: Int): PublicationOption = rows[position]
    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val rowView = convertView ?: LayoutInflater.from(context)
            .inflate(R.layout.item_estacion_selector, parent, false)
        val option = rows[position]
        val isSelected = option.id == selectedId
        val accent = ContextCompat.getColor(context, R.color.app_accent_text)
        val primary = ContextCompat.getColor(context, R.color.app_text_primary)
        val secondary = ContextCompat.getColor(context, R.color.app_text_secondary)

        rowView.findViewById<ImageView>(R.id.imgEstacionIcon).imageTintList =
            ColorStateList.valueOf(if (isSelected) accent else secondary)
        rowView.findViewById<TextView>(R.id.txtEstacionNombre).apply {
            text = option.name
            setTextColor(if (isSelected) accent else primary)
            setTypeface(null, if (isSelected) Typeface.BOLD else Typeface.NORMAL)
        }
        rowView.findViewById<View>(R.id.imgEstacionSelected).visibility =
            if (isSelected) View.VISIBLE else View.INVISIBLE
        return rowView
    }
}
