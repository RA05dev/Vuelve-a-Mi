package com.example.aplicacionesmoviles.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.ReportItem
import com.google.android.material.chip.ChipGroup
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class ReportesActivity : BaseActivity() {
    private lateinit var model: ReportsViewModel
    private var syncing = false
    private var rendered: List<ReportItem>? = null
    private var renderedTab: String? = null
    private val images = mutableListOf<Job>()
    private val detailLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        model.refresh()
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (FirebaseAuth.getInstance().currentUser == null) { finish(); return }
        setContentView(R.layout.activity_reportes)
        model = ViewModelProvider(this)[ReportsViewModel::class.java]
        findViewById<View>(R.id.navMisReportes).isSelected = true
        findViewById<View>(R.id.navHome).setOnClickListener { finish() }
        findViewById<View>(R.id.navMisReportes).setOnClickListener { model.refresh() }
        fun destination(value: String) { setResult(RESULT_OK,Intent().putExtra("destination",value)); finish() }
        findViewById<View>(R.id.navBuscar).setOnClickListener { destination("search") }
        findViewById<View>(R.id.navPerfil).setOnClickListener { destination("profile") }
        findViewById<View>(R.id.reportsRefresh).setOnClickListener { model.refresh() }
        findViewById<View>(R.id.reportsRetry).setOnClickListener { model.refresh() }
        findViewById<View>(R.id.reportsMore).setOnClickListener { model.more() }
        val swipeRefresh = findViewById<androidx.swiperefreshlayout.widget.SwipeRefreshLayout>(R.id.reportsSwipeRefresh)
        swipeRefresh.setOnRefreshListener { model.refresh() }
        findViewById<ChipGroup>(R.id.reportsScopes).setOnCheckedStateChangeListener { _, ids ->
            if (!syncing) model.selectScope(if (ids.firstOrNull() == R.id.reportsMine) "MIAS" else "COMUNIDAD")
        }
        findViewById<ChipGroup>(R.id.reportsStates).setOnCheckedStateChangeListener { _, ids ->
            if (!syncing) model.selectStatus(when (ids.firstOrNull()) {
                R.id.reportsWithdrawn -> "RETIRADA"; R.id.reportsRecovered -> "RECUPERADA"; else -> "ACTIVA"
            })
        }
        findViewById<ChipGroup>(R.id.reportsTypes).setOnCheckedStateChangeListener { _, ids ->
            if (!syncing) model.selectType(when (ids.firstOrNull()) {
                R.id.reportsLost -> "PERDIDO"; R.id.reportsFound -> "ENCONTRADO"; else -> "TODOS"
            })
        }
        model.state.observe(this) { state ->
            swipeRefresh.isRefreshing = state.loading || state.loadingMore
            syncing = true
            val mine = state.scope == "MIAS"
            findViewById<ChipGroup>(R.id.reportsScopes).check(if (mine) R.id.reportsMine else R.id.reportsCommunity)
            findViewById<ChipGroup>(R.id.reportsStates).check(when (state.status) {
                "RETIRADA" -> R.id.reportsWithdrawn; "RECUPERADA" -> R.id.reportsRecovered; else -> R.id.reportsActive
            })
            findViewById<View>(R.id.reportsWithdrawn).visibility = if (mine) View.VISIBLE else View.GONE
            findViewById<TextView>(R.id.reportsActive).setText(if (mine) R.string.reports_active_mine_filter else R.string.reports_active_filter)
            findViewById<TextView>(R.id.reportsWithdrawn).setText(R.string.reports_withdrawn_mine_filter)
            findViewById<TextView>(R.id.reportsRecovered).setText(if (mine) R.string.reports_recovered_mine_filter else R.string.reports_recovered)
            findViewById<ChipGroup>(R.id.reportsTypes).check(when (state.type) {
                "PERDIDO" -> R.id.reportsLost; "ENCONTRADO" -> R.id.reportsFound; else -> R.id.reportsAll
            })
            syncing = false
            findViewById<TextView>(R.id.reportsScopeHelp).setText(if (mine) R.string.reports_mine_help else R.string.reports_community_help)
            findViewById<View>(R.id.reportsWithdrawnHelp).visibility = if (state.status == "RETIRADA") View.VISIBLE else View.GONE
            findViewById<View>(R.id.reportsRecoveredHelp).visibility = if (state.status == "RECUPERADA") View.VISIBLE else View.GONE
            val showReportsProgress = state.loading || state.loadingMore
            findViewById<View>(R.id.reportsProgress).apply {
                visibility = if (showReportsProgress) View.VISIBLE else View.GONE
                if (showReportsProgress) startShimmerPulse() else stopShimmerPulse()
            }
            findViewById<TextView>(R.id.reportsCount).apply {
                visibility = View.VISIBLE
                text = if (state.loading) getString(R.string.reports_loading) else getString(R.string.reports_count,state.total,state.items.size)
            }
            findViewById<TextView>(R.id.txtSinReportes).apply {
                visibility = if (state.error || state.moreError || (!state.loading && state.items.isEmpty())) View.VISIBLE else View.GONE
                setText(when { state.error || state.moreError -> R.string.reports_error; else -> R.string.reports_empty })
            }
            findViewById<View>(R.id.reportsRetry).visibility = if (state.error || state.moreError) View.VISIBLE else View.GONE
            findViewById<TextView>(R.id.reportsMore).apply {
                visibility = if (!state.error && state.items.size.toLong() < state.total) View.VISIBLE else View.GONE
                isEnabled = !state.loading && !state.loadingMore
                setText(if (state.loadingMore) R.string.search_loading_more else R.string.search_more)
            }
            if (rendered != state.items || renderedTab != state.scope) { renderedTab = state.scope; renderCards(state.items) }
        }
    }
    private fun renderCards(items: List<ReportItem>) {
        rendered = items
        images.forEach { it.cancel() }; images.clear()
        val container = findViewById<LinearLayout>(R.id.reportsResults); container.removeAllViews()
        for (item in items) {
            val card = layoutInflater.inflate(R.layout.item_resultado_busqueda,container,false)
            card.findViewById<TextView>(R.id.txtNombreObjeto).text = item.title
            card.findViewById<TextView>(R.id.txtDescripcion).text = item.description
            card.findViewById<TextView>(R.id.txtEstacion).text = item.station
            card.findViewById<TextView>(R.id.txtTipo).apply {
                setText(if (item.type == "PERDIDO") R.string.perdidos else R.string.encontrados)
                setBackgroundResource(if (item.type == "PERDIDO") R.drawable.bg_pill_red else R.drawable.bg_pill_green)
            }
            card.findViewById<TextView>(R.id.txtFechaCategoria).text = getString(R.string.reports_card_meta,item.category,reportDate(item.date),getString(reportStatusLabel(item.status)))
            card.findViewById<View>(R.id.cardMatches).apply {
                visibility = if (renderedTab == "MIAS" && item.status == "ACTIVA") View.VISIBLE else View.GONE
                setOnClickListener {
                    detailLauncher.launch(Intent(this@ReportesActivity,ReporteDetalleActivity::class.java)
                        .putExtra("publicationId",item.id).putExtra("showMatches",true))
                }
            }
            val image = card.findViewById<ImageView>(R.id.imgObjeto)
            images += lifecycleScope.launch {
                try { model.thumbnail(item.photoPath)?.let { image.setImageBitmap(it) } }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { /* Keep XML placeholder. */ }
            }
            card.setOnClickListener { detailLauncher.launch(Intent(this,ReporteDetalleActivity::class.java).putExtra("publicationId",item.id)) }
            container.addView(card)
        }
    }
    override fun onDestroy() { images.forEach { it.cancel() }; super.onDestroy() }
}
