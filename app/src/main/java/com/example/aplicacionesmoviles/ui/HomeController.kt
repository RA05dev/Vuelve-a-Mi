package com.example.aplicacionesmoviles.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.example.aplicacionesmoviles.R
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Binds the XML home to authenticated publications and the account state. */
class HomeController(private val activity: MainActivity, private val model: AccountViewModel, private val feed: PublicationsViewModel) {
    private val preferences = activity.getSharedPreferences("home_station", Context.MODE_PRIVATE)
    private val favoriteKey = "station_" + FirebaseAuth.getInstance().currentUser!!.uid
    private val stations = activity.resources.getStringArray(R.array.home_estaciones)
    private val spinner = activity.findViewById<Spinner>(R.id.spinnerEstaciones)
    private val favorite = activity.findViewById<MaterialCheckBox>(R.id.checkMiEstacion)
    private val filters = activity.findViewById<ChipGroup>(R.id.homeFilterGroup)
    private val cards = activity.findViewById<LinearLayout>(R.id.homePublicationCards)
    private val swipeRefresh = activity.findViewById<androidx.swiperefreshlayout.widget.SwipeRefreshLayout>(R.id.homeSwipeRefresh).apply {
        setOnRefreshListener { feed.refresh() }
    }
    private val loading get() = accountLoading || feedState.loading
    private var accountLoading = true
    private var feedState = PublicationsState()
    private val imageJobs = mutableListOf<Job>()
    private var syncingFavorite = false

    init {
        activity.findViewById<View>(R.id.navHome).isSelected = true
        spinner.adapter = ArrayAdapter.createFromResource(activity, R.array.home_estaciones, R.layout.spinner_home_station_selected)
            .apply { setDropDownViewResource(R.layout.spinner_estacion_dropdown) }
        val initial = stations.indexOf(preferences.getString(favoriteKey, null)).coerceAtLeast(0)
        spinner.setSelection(initial)
        favorite.isChecked = initial > 0
        filters.check(R.id.chipTodos)
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                syncFavoriteCheckbox()
                if (position == 0 && filters.checkedChipId == R.id.chipCerca) {
                    filters.check(R.id.chipTodos)
                    notice(R.string.home_elegir_estacion)
                }
                renderPublications()
            }
        }
        favorite.setOnCheckedChangeListener { _, checked ->
            if (!syncingFavorite) {
                if (checked && spinner.selectedItemPosition <= 0) {
                    syncFavoriteCheckbox()
                    notice(R.string.home_elegir_estacion)
                } else if (checked) saveFavorite()
                else if (preferences.getString(favoriteKey, null) == stations.getOrNull(spinner.selectedItemPosition)) {
                    preferences.edit().remove(favoriteKey).apply()
                }
            }
        }
        filters.setOnCheckedStateChangeListener { _, checked ->
            if (R.id.chipCerca in checked) {
                if (spinner.selectedItemPosition <= 0) {
                    filters.check(R.id.chipTodos)
                    notice(R.string.home_elegir_estacion)
                } else notice(R.string.home_cerca_detalle)
            }
            renderPublications()
        }
        bind(R.id.navPerfil) { model.navigate(AccountScreen.PROFILE) }
        bind(R.id.btnPerfil) { model.navigate(AccountScreen.PROFILE) }
        bind(R.id.navHome) { activity.findViewById<View>(R.id.mainScrollView).scrollTo(0, 0); feed.refresh() }
        bind(R.id.navBuscar) { activity.openSearch("") }
        bind(R.id.navMisReportes) { activity.openReports() }
        bind(R.id.btnPerdi) { activity.openPublication("PERDIDO") }
        bind(R.id.btnEncontre) { activity.openPublication("ENCONTRADO") }
        // Cada tarjeta se anuncia como un único botón con título y explicación.
        for (id in listOf(R.id.btnPerdi, R.id.btnEncontre)) {
            androidx.core.view.ViewCompat.setAccessibilityDelegate(activity.findViewById(id),
                object : androidx.core.view.AccessibilityDelegateCompat() {
                    override fun onInitializeAccessibilityNodeInfo(host: View, info: androidx.core.view.accessibility.AccessibilityNodeInfoCompat) {
                        super.onInitializeAccessibilityNodeInfo(host, info)
                        info.className = android.widget.Button::class.java.name
                    }
                })
        }
        bind(R.id.btnMensajes) { activity.openMessages() }
        bind(R.id.imgNoti) {
            MaterialAlertDialogBuilder(activity).setTitle(R.string.notificaciones)
                .setView(R.layout.dialog_notificaciones).setPositiveButton(R.string.cerrar, null).show()
        }
        bind(R.id.btnServicio) { showLineInfo() }
        bind(R.id.btnVerTodasInicio) { activity.openReports() }
        bind(R.id.homeRetry) { feed.refresh() }
    }

    fun render(state: AccountState) {
        accountLoading = state.busy
        activity.findViewById<TextView>(R.id.tvSaludo).text = if (state.name.isBlank()) activity.getString(R.string.home_saludo_inicial) else activity.getString(R.string.saludo, state.name)
        activity.findViewById<ImageView>(R.id.btnPerfil).let {
            if (state.avatar == null) it.setImageResource(R.drawable.foto_perfil) else it.setImageBitmap(state.avatar)
        }
        renderPublications()
    }

    fun renderFeed(state: PublicationsState) {
        feedState = state
        renderPublications()
    }
    fun dispose() {
        imageJobs.forEach { it.cancel() }
        imageJobs.clear()
    }

    private fun renderPublications() {
        swipeRefresh.isRefreshing = loading
        val showProgress = loading
        activity.findViewById<View>(R.id.homeProgress).apply {
            visibility = if (showProgress) View.VISIBLE else View.GONE
            if (showProgress) startShimmerPulse() else stopShimmerPulse()
        }
        activity.findViewById<View>(R.id.homeRetry).visibility = if (feedState.error && !loading) View.VISIBLE else View.GONE
        val publications = feedState.items
        val checked = filters.checkedChipId
        val stationIndex = spinner.selectedItemPosition
        // Index 0 is a prompt, never a station or a neighbor.
        val nearbyStations = if (checked == R.id.chipCerca && stationIndex > 0) {
            stations.slice(maxOf(1, stationIndex - 1)..minOf(stations.lastIndex, stationIndex + 1)).toSet()
        } else emptySet()
        val hasFilters = checked in listOf(R.id.chipPerdidos, R.id.chipEncontrados, R.id.chipCerca)
        activity.findViewById<TextView>(R.id.txtRecientesInicio).setText(
            if (hasFilters) R.string.home_resultados else R.string.home_recientes
        )
        val results = publications.asSequence().filter { item ->
            (checked != R.id.chipCerca || item.station in nearbyStations) &&
                (checked != R.id.chipPerdidos || item.type == HomePublication.Type.PERDIDO) &&
                (checked != R.id.chipEncontrados || item.type == HomePublication.Type.ENCONTRADO)
        }.sortedByDescending { it.createdAt }.take(20).toList()
        dispose()
        cards.removeAllViews()
        activity.findViewById<TextView>(R.id.homeEmpty).apply {
            visibility = if (!loading && (results.isEmpty() || feedState.error)) View.VISIBLE else View.GONE
            setText(when {
                feedState.error -> R.string.pub_feed_error
                hasFilters -> R.string.home_sin_coincidencias
                else -> R.string.home_sin_publicaciones
            })
        }
        val dateFormatter = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        for (item in results) {
            val card = activity.layoutInflater.inflate(R.layout.item_publicacion_inicio, cards, false)
            card.findViewById<TextView>(R.id.txtNombreObjeto).text = item.title
            card.findViewById<TextView>(R.id.txtDescripcion).text = item.description
            card.findViewById<TextView>(R.id.txtEstacion).text = item.station
            card.findViewById<TextView>(R.id.txtTipo).apply {
                setText(if (item.type == HomePublication.Type.PERDIDO) R.string.search_lost else R.string.search_found)
                setBackgroundResource(if (item.type == HomePublication.Type.PERDIDO) R.drawable.bg_pill_red else R.drawable.bg_pill_green)
            }
            val dateRow = card.findViewById<View>(R.id.rowFechaInicio)
            if (item.createdAt > 0L) {
                dateRow.visibility = View.VISIBLE
                card.findViewById<TextView>(R.id.txtFechaInicio).text = dateFormatter.format(Date(item.createdAt))
            } else {
                dateRow.visibility = View.GONE
            }
            val image = card.findViewById<ImageView>(R.id.imgObjeto)
            imageJobs += activity.lifecycleScope.launch {
                try { feed.thumbnail(item.photoPath)?.let { image.setImageBitmap(it) } }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { /* Keep the XML placeholder if a photo cannot be loaded. */ }
            }
            card.setOnClickListener {
                activity.openReportDetail(item.id)
            }
            cards.addView(card)
        }
    }

    private fun syncFavoriteCheckbox() {
        syncingFavorite = true
        try {
            favorite.isChecked = spinner.selectedItemPosition > 0 &&
                preferences.getString(favoriteKey, null) == stations.getOrNull(spinner.selectedItemPosition)
        } finally { syncingFavorite = false }
    }

    private fun saveFavorite() {
        val station = stations.getOrNull(spinner.selectedItemPosition) ?: return
        if (spinner.selectedItemPosition <= 0 || preferences.getString(favoriteKey, null) == station) return
        preferences.edit().putString(favoriteKey, station).apply()
        notice(R.string.home_estacion_guardada)
    }
    private fun showLineInfo() {
        MaterialAlertDialogBuilder(activity).setTitle(R.string.home_linea_uno)
            .setView(R.layout.linea1)
            .setPositiveButton(R.string.home_web_oficial) { _, _ ->
                activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(activity.getString(R.string.home_web_url))))
            }.setNegativeButton(R.string.cerrar, null).show()
    }
    private fun bind(id: Int, action: () -> Unit) {
        activity.findViewById<View>(id).setOnClickListener { if (model.state.value?.busy != true) action() }
    }
    private fun notice(text: Int) {
        Snackbar.make(activity.findViewById(android.R.id.content), text, Snackbar.LENGTH_LONG).show()
    }
}
