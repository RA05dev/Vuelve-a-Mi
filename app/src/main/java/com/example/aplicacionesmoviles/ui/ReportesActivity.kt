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
        findViewById<View>(R.id.btnVolverReportes).setOnClickListener { finish() }
        findViewById<View>(R.id.navHome).setOnClickListener { finish() }
        findViewById<View>(R.id.navMisReportes).setOnClickListener { model.refresh() }
        fun destination(value: String) { setResult(RESULT_OK,Intent().putExtra("destination",value)); finish() }
        findViewById<View>(R.id.navBuscar).setOnClickListener { destination("search") }
        findViewById<View>(R.id.navPerfil).setOnClickListener { destination("profile") }
        findViewById<View>(R.id.reportsRefresh).setOnClickListener { model.refresh() }
        findViewById<View>(R.id.reportsRetry).setOnClickListener { model.refresh() }
        findViewById<View>(R.id.reportsMore).setOnClickListener { model.more() }
        findViewById<ChipGroup>(R.id.reportsTabs).setOnCheckedStateChangeListener { _, ids ->
            if (!syncing) model.select(when (ids.firstOrNull()) {
                R.id.reportsLost -> "PERDIDOS"; R.id.reportsFound -> "ENCONTRADOS"
                R.id.reportsWithdrawn -> "RETIRADOS"; R.id.reportsMine -> "MIAS"; R.id.reportsRecovered -> "RECUPERADOS"; else -> "TODOS"
            })
        }
        model.state.observe(this) { state ->
            syncing = true
            findViewById<ChipGroup>(R.id.reportsTabs).check(when (state.tab) {
                "PERDIDOS" -> R.id.reportsLost; "ENCONTRADOS" -> R.id.reportsFound
                "RETIRADOS" -> R.id.reportsWithdrawn; "MIAS" -> R.id.reportsMine; "RECUPERADOS" -> R.id.reportsRecovered; else -> R.id.reportsAll
            })
            syncing = false
            val recovered = state.tab == "RECUPERADOS"
            findViewById<View>(R.id.reportsWithdrawnHelp).visibility = if (state.tab == "RETIRADOS") View.VISIBLE else View.GONE
            findViewById<View>(R.id.reportsRecoveredHelp).visibility = if (recovered) View.VISIBLE else View.GONE
            findViewById<View>(R.id.reportsProgress).visibility = if (state.loading || state.loadingMore) View.VISIBLE else View.GONE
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
            if (rendered != state.items || renderedTab != state.tab) { renderedTab = state.tab; renderCards(state.items) }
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
