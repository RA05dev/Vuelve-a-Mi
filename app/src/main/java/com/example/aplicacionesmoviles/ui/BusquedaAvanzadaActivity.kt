package com.example.aplicacionesmoviles.ui

import android.annotation.SuppressLint
import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.OnBackPressedCallback
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.aplicacionesmoviles.BuildConfig
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.*
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.MapsInitializer
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class BusquedaAvanzadaActivity : BaseActivity() {
    private lateinit var model: SearchViewModel
    private val detailLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        model.refreshResults()
    }
    private lateinit var query: EditText
    private lateinit var category: Spinner
    private lateinit var station: Spinner
    private var syncing = false
    private var boundCatalogs: SearchCatalogs? = null
    private var renderedItems: List<SearchItem>? = null
    private val imageJobs = mutableListOf<Job>()
    private var mapView: MapView? = null
    private var googleMap: GoogleMap? = null
    private var mapSavedState: Bundle? = null
    private var started = false
    private var resumed = false
    private var mapFailed = false
    private var mapKey: Triple<SearchFilters, List<SearchMapGroup>, List<SearchStation>>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (FirebaseAuth.getInstance().currentUser == null) { finish(); return }
        setContentView(R.layout.activity_busqueda_avanzada)
        mapSavedState = savedInstanceState?.getBundle("searchMap")
        model = ViewModelProvider(this)[SearchViewModel::class.java]
        query = findViewById(R.id.etBusquedaTitulo)
        category = findViewById(R.id.spinnerCategoria)
        station = findViewById(R.id.spinnerEstacionBusqueda)
        findViewById<View>(R.id.navBuscar).isSelected = true
        findViewById<View>(R.id.navHome).setOnClickListener { finish() }
        findViewById<View>(R.id.navBuscar).setOnClickListener {
            query.requestFocus()
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(query, InputMethodManager.SHOW_IMPLICIT)
        }
        val swipeRefresh = findViewById<androidx.swiperefreshlayout.widget.SwipeRefreshLayout>(R.id.searchSwipeRefresh)
        swipeRefresh.setOnRefreshListener { model.apply() }
        findViewById<View>(R.id.navMisReportes).setOnClickListener {
            setResult(RESULT_OK, Intent().putExtra("destination", "reports")); finish()
        }
        findViewById<View>(R.id.navPerfil).setOnClickListener {
            setResult(RESULT_OK, Intent().putExtra("destination", "profile")); finish()
        }
        query.doAfterTextChanged { if (!syncing) model.edit(model.state.value!!.filters.copy(text = it.toString())) }
        query.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEARCH) { applyFiltersAndShowResults(); true } else false
        }
        findViewById<View>(R.id.searchClearText).setOnClickListener {
            model.edit(model.state.value!!.filters.copy(text = "")); model.apply(); hideKeyboard()
        }
        findViewById<View>(R.id.btnBusquedaAvanzada).setOnClickListener { model.toggleAdvanced() }
        findViewById<MaterialButton>(R.id.rbTodos).setOnClickListener {
            if (!syncing) model.edit(model.state.value!!.filters.copy(type = ""))
        }
        findViewById<MaterialButton>(R.id.rbPerdido).setOnClickListener {
            if (!syncing) model.edit(model.state.value!!.filters.copy(type = "PERDIDO"))
        }
        findViewById<MaterialButton>(R.id.rbEncontrado).setOnClickListener {
            if (!syncing) model.edit(model.state.value!!.filters.copy(type = "ENCONTRADO"))
        }
        findViewById<View>(R.id.etFechaBusqueda).setOnClickListener {
            val calendar = Calendar.getInstance()
            runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(model.state.value!!.filters.fromDate) }.getOrNull()?.let { calendar.time = it }
            DatePickerDialog(this, { _, year, month, day ->
                model.edit(model.state.value!!.filters.copy(fromDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day)))
            }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).apply {
                datePicker.maxDate = System.currentTimeMillis()
            }.show()
        }
        findViewById<View>(R.id.searchClearDate).setOnClickListener { model.edit(model.state.value!!.filters.copy(fromDate = "")) }
        findViewById<View>(R.id.btnAplicarFiltros).setOnClickListener { applyFiltersAndShowResults() }
        findViewById<View>(R.id.searchClearFilters).setOnClickListener { model.clear(); hideKeyboard() }
        findViewById<View>(R.id.searchRetry).setOnClickListener { model.retry() }
        findViewById<View>(R.id.searchLoadMore).setOnClickListener { model.loadMore() }
        findViewById<RadioGroup>(R.id.searchView).setOnCheckedChangeListener { _, id ->
            if (!syncing) {
                hideKeyboard()
                val isMap = id == R.id.searchMapMode
                model.setMap(isMap)
                scrollToResults(pinHeaderToTop = isMap)
            }
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { finish() }
        })
        model.state.observe(this) { render(it) }
    }

    private fun applyFiltersAndShowResults() {
        hideKeyboard()
        model.collapseAdvanced()
        model.apply()
        scrollToResults(pinHeaderToTop = false)
    }

    private fun scrollToResults(pinHeaderToTop: Boolean) {
        val scroll = findViewById<ScrollView>(R.id.searchScroll)
        val header = findViewById<View>(R.id.searchResultsHeader)
        scroll.post {
            val targetY = if (pinHeaderToTop) {
                header.top
            } else {
                val minVisibleResults = (220 * resources.displayMetrics.density).toInt()
                (header.top + minVisibleResults - scroll.height).coerceIn(0, header.top)
            }
            scroll.smoothScrollTo(0, targetY)
        }
    }

    private fun bindOptions(view: Spinner, rows: List<PublicationOption>, selected: String, action: (String) -> Unit) {
        view.onItemSelectedListener = null
        view.adapter = ArrayAdapter(this, R.layout.spinner_search_filter_selected, rows).apply { setDropDownViewResource(R.layout.spinner_estacion_dropdown) }
        view.setSelection(rows.indexOfFirst { it.id == selected }.coerceAtLeast(0))
        view.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, item: View?, position: Int, id: Long) {
                if (!syncing) action(rows[position].id)
            }
        }
    }
    private fun selectOption(view: Spinner, id: String) {
        val index = (0 until view.count).firstOrNull { (view.getItemAtPosition(it) as PublicationOption).id == id } ?: 0
        if (view.selectedItemPosition != index) view.setSelection(index)
    }
    @SuppressLint("StringFormatMatches")
    private fun render(state: SearchState) {
        val swipeRefresh = findViewById<androidx.swiperefreshlayout.widget.SwipeRefreshLayout>(R.id.searchSwipeRefresh)
        swipeRefresh.isRefreshing = state.loading || state.catalogLoading
        syncing = true
        try {
            if (query.text.toString() != state.filters.text) { query.setText(state.filters.text); query.setSelection(query.length()) }
            if (boundCatalogs != state.catalogs) {
                boundCatalogs = state.catalogs
                bindOptions(category, listOf(PublicationOption("", getString(R.string.search_all_categories))) + state.catalogs.categories, state.filters.category) {
                    if (it != model.state.value!!.filters.category) model.edit(model.state.value!!.filters.copy(category = it))
                }
                bindOptions(station, listOf(PublicationOption("", getString(R.string.search_all_stations))) + state.catalogs.stations.map { PublicationOption(it.id, it.name) }, state.filters.station) {
                    if (it != model.state.value!!.filters.station) model.edit(model.state.value!!.filters.copy(station = it))
                }
            }
            selectOption(category, state.filters.category); selectOption(station, state.filters.station)
            val type = state.filters.type
            findViewById<MaterialButton>(R.id.rbTodos).isChecked = type != "PERDIDO" && type != "ENCONTRADO"
            findViewById<MaterialButton>(R.id.rbPerdido).isChecked = type == "PERDIDO"
            findViewById<MaterialButton>(R.id.rbEncontrado).isChecked = type == "ENCONTRADO"
            findViewById<RadioGroup>(R.id.searchView).check(if (state.mapView) R.id.searchMapMode else R.id.searchListMode)
            findViewById<TextView>(R.id.etFechaBusqueda).text = state.filters.fromDate.takeIf { it.isNotEmpty() }?.split('-')?.reversed()?.joinToString("/").orEmpty()
        } finally { syncing = false }
        findViewById<View>(R.id.searchClearText).visibility = if (state.filters.text.isNotEmpty()) View.VISIBLE else View.INVISIBLE
        val hasDate = state.filters.fromDate.isNotEmpty()
        findViewById<View>(R.id.searchClearDate).visibility = if (hasDate) View.VISIBLE else View.GONE
        findViewById<View>(R.id.imgDateArrow).visibility = if (hasDate) View.GONE else View.VISIBLE
        findViewById<View>(R.id.searchAdvanced).visibility = if (state.expanded) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.txtBusquedaAvanzada).setText(if (state.expanded) R.string.search_hide_advanced else R.string.search_show_advanced)
        findViewById<ImageView>(R.id.imgArrowAdvanced).rotation = if (state.expanded) 180f else 0f
        findViewById<View>(R.id.searchPending).visibility = if (state.filters != state.applied) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.searchResultCount).text = if (state.catalogLoading || state.loading)
            getString(R.string.search_loading) else getString(R.string.search_count, state.total, state.items.size)
        val showSearchProgress = state.catalogLoading || state.loading || (state.mapView && state.mapLoading)
        findViewById<View>(R.id.searchProgress).apply {
            visibility = if (showSearchProgress) View.VISIBLE else View.GONE
            if (showSearchProgress) startShimmerPulse() else stopShimmerPulse()
        }
        findViewById<View>(R.id.btnAplicarFiltros).isEnabled = !state.catalogLoading && state.catalogs.stations.isNotEmpty()
        findViewById<TextView>(R.id.searchStatus).apply {
            val error = state.error || state.moreError
            visibility = if (error || (!state.catalogLoading && !state.loading && state.items.isEmpty())) View.VISIBLE else View.GONE
            setText(if (error) R.string.search_load_error else R.string.search_empty)
        }
        findViewById<View>(R.id.searchRetry).visibility = if (state.error || state.moreError || state.mapError) View.VISIBLE else View.GONE
        findViewById<View>(R.id.searchListPanel).visibility = if (state.mapView) View.GONE else View.VISIBLE
        findViewById<View>(R.id.searchMapPanel).visibility = if (state.mapView) View.VISIBLE else View.GONE
        findViewById<View>(R.id.searchMapLegend).visibility = if (state.mapView) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.searchLoadMore).apply {
            visibility = if (state.items.size.toLong() < state.total && !state.error) View.VISIBLE else View.GONE
            isEnabled = !state.loadingMore && !state.loading
            setText(if (state.loadingMore) R.string.search_loading_more else R.string.search_more)
        }
        if (state.mapView) { ensureMap(); renderMap(state) } else renderCards(state.items)
    }

    private fun renderCards(items: List<SearchItem>) {
        if (renderedItems == items) return
        renderedItems = items
        imageJobs.forEach { it.cancel() }; imageJobs.clear()
        val container = findViewById<LinearLayout>(R.id.containerResultadosBusqueda)
        container.removeAllViews()
        for (item in items) {
            val card = layoutInflater.inflate(R.layout.item_resultado_busqueda, container, false)
            card.findViewById<TextView>(R.id.txtNombreObjeto).text = item.title
            card.findViewById<View>(R.id.txtDescripcion).visibility = View.GONE
            card.findViewById<TextView>(R.id.txtEstacion).text = item.station
            card.findViewById<TextView>(R.id.txtTipo).apply {
                setText(if (item.type == "PERDIDO") R.string.search_lost else R.string.search_found)
                setBackgroundResource(if (item.type == "PERDIDO") R.drawable.bg_pill_red else R.drawable.bg_pill_green)
            }
            val date = item.date.split('-').reversed().joinToString("/")
            card.findViewById<View>(R.id.rowFecha).visibility = View.VISIBLE
            card.findViewById<TextView>(R.id.txtFecha).text = date
            card.findViewById<TextView>(R.id.txtFechaCategoria).text = item.category
            val image = card.findViewById<ImageView>(R.id.imgObjeto)
            imageJobs += lifecycleScope.launch {
                try { model.thumbnail(item.photoPath)?.let { image.setImageBitmap(it) } }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { /* Retain the XML placeholder on image errors. */ }
            }
            card.setOnClickListener {
                detailLauncher.launch(Intent(this, ReporteDetalleActivity::class.java).putExtra("publicationId", item.id))
            }
            container.addView(card)
        }
    }

    private fun ensureMap() {
        if (mapView != null || mapFailed || !BuildConfig.MAPS_CONFIGURED) return
        try {
            check(MapsInitializer.initialize(this) == 0)
            val view = findViewById<MapView>(R.id.searchMapView)
            view.onCreate(mapSavedState)
            mapView = view
            if (started) view.onStart()
            if (resumed) view.onResume()
            view.getMapAsync { map ->
                if (isDestroyed || isFinishing) return@getMapAsync
                googleMap = map
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(-12.08326, -76.99), 10.5f))
                map.uiSettings.isZoomControlsEnabled = true
                map.uiSettings.isMapToolbarEnabled = false
                map.uiSettings.isMyLocationButtonEnabled = false
                map.setOnInfoWindowClickListener { marker ->
                    val group = marker.tag as? SearchMapGroup ?: return@setOnInfoWindowClickListener
                    MaterialAlertDialogBuilder(this).setTitle(group.station)
                        .setMessage(getString(R.string.search_group_count, group.total, group.lost, group.found))
                        .setPositiveButton(R.string.search_group_list) { _, _ ->
                            model.edit(model.state.value!!.filters.copy(station = group.stationId))
                            model.setMap(false); model.apply()
                        }.setNegativeButton(R.string.cerrar, null).show()
                }
                renderMap(model.state.value!!)
            }
        } catch (_: Exception) { mapFailed = true }
    }
    private fun renderMap(state: SearchState) {
        val status = when {
            !BuildConfig.MAPS_CONFIGURED -> R.string.search_map_key_missing
            mapFailed -> R.string.search_map_unavailable
            state.mapError -> R.string.search_map_error
            else -> null
        }
        findViewById<TextView>(R.id.searchMapStatus).apply { visibility = if (status == null) View.GONE else View.VISIBLE; text = status?.let { getString(it) }.orEmpty() }
        findViewById<View>(R.id.searchMapHost).visibility =
            if (BuildConfig.MAPS_CONFIGURED && !mapFailed) View.VISIBLE else View.GONE
        val map = googleMap ?: return
        val key = Triple(state.applied, state.groups, state.catalogs.stations)
        if (mapKey == key) return
        mapKey = key
        map.clear()
        TrainMapLayer.draw(map, state.catalogs.stations, state.groups.filter {
            it.latitude != null && it.longitude != null
        }.map { it.stationId }.toSet(), resources.displayMetrics.density)
        val points: MutableList<LatLng> = mutableListOf<LatLng>()
        for (group in state.groups) {
            val lat = group.latitude ?: continue; val lon = group.longitude ?: continue
            val point = LatLng(lat, lon)
            points.add(point)
            val color = when {
                group.lost > 0 && group.found > 0 -> android.graphics.Color.parseColor("#7B1FA2") // Ambos: Morado
                group.lost > 0 -> android.graphics.Color.parseColor("#C62828") // Perdidos: Rojo
                group.found > 0 -> android.graphics.Color.parseColor("#2E7D32") // Encontrados: Verde
                else -> android.graphics.Color.parseColor("#64748B") // Estación sin publicaciones: Gris
            }
            map.addMarker(MarkerOptions().position(point).title(group.station)
                .snippet(getString(R.string.search_group_count, group.total, group.lost, group.found))
                .icon(TrainMapLayer.labeledIcon(group.station, color, resources.displayMetrics.density))
                .anchor(0.5f, 1f).zIndex(2f))?.tag = group
        }
        if (points.isEmpty()) {
            val selected = state.catalogs.stations.filter { state.applied.station.isEmpty() || it.id == state.applied.station }
            for (station in selected) {
                val latitude = station.latitude ?: continue
                val longitude = station.longitude ?: continue
                points.add(LatLng(latitude, longitude))
            }
        }
        val view = mapView ?: return
        view.post {
            if (isDestroyed || view.width == 0 || view.height == 0 || mapKey != key) return@post
            when (points.size) {
                0 -> map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(-12.08, -77.0), 10f))
                1 -> map.moveCamera(CameraUpdateFactory.newLatLngZoom(points[0], 14f))
                else -> {
                    val bounds = LatLngBounds.builder(); points.forEach { bounds.include(it) }
                    map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), (32 * resources.displayMetrics.density).toInt()))
                }
            }
        }
    }
    private fun hideKeyboard() {
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(query.windowToken, 0)
        query.clearFocus(); findViewById<View>(R.id.searchRoot).requestFocus()
    }
    override fun onStart() { super.onStart(); started = true; mapView?.onStart() }
    override fun onResume() { super.onResume(); resumed = true; mapView?.onResume() }
    override fun onPause() { mapView?.onPause(); resumed = false; super.onPause() }
    override fun onStop() { mapView?.onStop(); started = false; super.onStop() }
    override fun onSaveInstanceState(outState: Bundle) {
        val bundle = Bundle(); mapView?.onSaveInstanceState(bundle); outState.putBundle("searchMap", bundle)
        super.onSaveInstanceState(outState)
    }
    override fun onLowMemory() { super.onLowMemory(); mapView?.onLowMemory() }
    override fun onDestroy() { imageJobs.forEach { it.cancel() }; mapView?.onDestroy(); super.onDestroy() }
}
