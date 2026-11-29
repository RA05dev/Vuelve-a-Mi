package com.example.aplicacionesmoviles.ui

import android.content.Intent
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.ReportDetail
import com.example.aplicacionesmoviles.data.ReportItem
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Binds XML controls to suggestions without changing the shared report design. */
class MatchesController(private val activity: ReporteDetalleActivity, onReturn: () -> Unit) {
    private val model = ViewModelProvider(activity)[MatchesViewModel::class.java]
    private val section = activity.findViewById<View>(R.id.matchesSection)
    private val refresh = activity.findViewById<View>(R.id.matchesRefresh)
    private var rendered: List<ReportItem>? = null
    private val images = mutableListOf<Job>()
    private val detail = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { onReturn() }
    init {
        refresh.setOnClickListener { model.refresh() }
        model.state.observe(activity) { state ->
            activity.findViewById<View>(R.id.matchesProgress).visibility = if (state.loading) View.VISIBLE else View.GONE
            refresh.isEnabled = !state.loading
            val showEmptyVisual = !state.loading && !state.error && state.items.isEmpty()
            activity.findViewById<View?>(R.id.matchesEmptyIcon)?.visibility = if (showEmptyVisual) View.VISIBLE else View.GONE
            activity.findViewById<View?>(R.id.matchesEmptySubtitle)?.visibility = if (showEmptyVisual) View.VISIBLE else View.GONE
            activity.findViewById<TextView>(R.id.matchesStatus).apply {
                text = when {
                    state.loading -> activity.getString(R.string.matches_loading)
                    state.error -> activity.getString(R.string.matches_error)
                    state.items.isEmpty() -> activity.getString(R.string.matches_empty)
                    else -> activity.getString(R.string.matches_count, state.total, state.items.size)
                }
                setTextColor(
                    androidx.core.content.ContextCompat.getColor(
                        activity,
                        if (showEmptyVisual) R.color.app_text_primary else R.color.app_text_secondary
                    )
                )
            }
            if (rendered != state.items) render(state.items)
        }
    }
    fun source(item: ReportDetail?, saving: Boolean) {
        section.visibility = if (item?.status == "ACTIVA" && item.author == FirebaseAuth.getInstance().currentUser?.uid && !saving)
            View.VISIBLE else View.GONE
        model.source(item)
    }
    private fun render(items: List<ReportItem>) {
        rendered = items
        images.forEach { it.cancel() }; images.clear()
        val container = activity.findViewById<LinearLayout>(R.id.matchesResults)
        container.removeAllViews()
        for (item in items) {
            val card = activity.layoutInflater.inflate(R.layout.item_resultado_busqueda,container,false)
            card.findViewById<TextView>(R.id.txtNombreObjeto).text = item.title
            card.findViewById<TextView>(R.id.txtDescripcion).text = item.description
            card.findViewById<TextView>(R.id.txtEstacion).text = item.station
            card.findViewById<TextView>(R.id.txtTipo).apply {
                setText(if (item.type == "PERDIDO") R.string.perdidos else R.string.encontrados)
                setBackgroundResource(if (item.type == "PERDIDO") R.drawable.bg_pill_red else R.drawable.bg_pill_green)
            }
            card.findViewById<TextView>(R.id.txtFechaCategoria).text = activity.getString(R.string.reports_card_meta,
                item.category,reportDate(item.date),activity.getString(reportStatusLabel(item.status)))
            card.findViewById<View>(R.id.matchDateWarning).visibility = if (item.reviewDates) View.VISIBLE else View.GONE
            val image = card.findViewById<ImageView>(R.id.imgObjeto)
            images += activity.lifecycleScope.launch {
                try { model.thumbnail(item.photoPath)?.let { image.setImageBitmap(it) } }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { /* Preserve XML placeholder. */ }
            }
            card.setOnClickListener {
                detail.launch(Intent(activity,ReporteDetalleActivity::class.java).putExtra("publicationId",item.id))
            }
            container.addView(card)
        }
    }
}
