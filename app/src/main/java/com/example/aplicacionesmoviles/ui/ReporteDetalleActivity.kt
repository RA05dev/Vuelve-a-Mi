package com.example.aplicacionesmoviles.ui

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import com.example.aplicacionesmoviles.R
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth

/** One live detail screen for Inicio, Buscar and Reportes. */
class ReporteDetalleActivity : BaseActivity() {
    private lateinit var model: ReportDetailViewModel
    private lateinit var matches: MatchesController
    private var matchesScrolled = false
    private val editor = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) model.edited()
    }
    private fun close() { if (model.state.value?.saving != true) finish() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (FirebaseAuth.getInstance().currentUser == null) { finish(); return }
        setContentView(R.layout.activity_reporte_detalle)
        model = ViewModelProvider(this)[ReportDetailViewModel::class.java]
        matchesScrolled = savedInstanceState?.getBoolean("matchesScrolled") ?: false
        matches = MatchesController(this) { model.load() }

        findViewById<View>(R.id.btnDetalleVolver).setOnClickListener { close() }
        findViewById<View>(R.id.detailRetry).setOnClickListener { model.load() }
        findViewById<View>(R.id.btnConsultarReporte).setOnClickListener {
            model.state.value?.item?.let { item ->
                if (item.status == "ACTIVA" && item.author != FirebaseAuth.getInstance().currentUser?.uid)
                    startActivity(Intent(this, ChatInformativoActivity::class.java).putExtra("publicationId", item.id))
            }
        }
        findViewById<View>(R.id.btnVerMensajesReporte).setOnClickListener {
            startActivity(Intent(this, MensajesActivity::class.java))
        }
        findViewById<View>(R.id.btnEditarReporte).setOnClickListener {
            if (model.ownsActive && model.state.value?.saving != true)
                editor.launch(Intent(this, EditarPublicacionActivity::class.java).putExtra("publicationId", model.state.value!!.item!!.id))
        }
        findViewById<View>(R.id.btnRetirarReporte).setOnClickListener {
            if (model.ownsActive && model.state.value?.saving != true)
                MaterialAlertDialogBuilder(this).setTitle(R.string.detail_withdraw_title).setMessage(R.string.detail_withdraw_message)
                    .setPositiveButton(R.string.detail_withdraw) { _, _ -> model.withdraw() }
                    .setNegativeButton(R.string.reports_cancel, null).show()
        }
        findViewById<View>(R.id.btnRecuperarReporte).setOnClickListener {
            if (model.ownsActive && model.state.value?.saving != true) {
                val view = layoutInflater.inflate(R.layout.dialog_confirmar_recuperacion, null)
                val accepted = view.findViewById<MaterialCheckBox>(R.id.recoverAcknowledged)
                val dialog = MaterialAlertDialogBuilder(this).setTitle(R.string.recover_title)
                    .setView(view).setPositiveButton(R.string.recover_confirm, null)
                    .setNegativeButton(R.string.reports_cancel, null).create()
                dialog.show()
                val confirm = dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                confirm.isEnabled = false
                accepted.setOnCheckedChangeListener { _, checked -> confirm.isEnabled = checked }
                confirm.setOnClickListener { if (accepted.isChecked) { model.recover(); dialog.dismiss() } }
            }
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { close() }
        })

        model.state.observe(this) { state ->
            if (state.changed) setResult(RESULT_OK)
            findViewById<View>(R.id.detailProgress).visibility = if (state.loading || state.saving) View.VISIBLE else View.GONE
            findViewById<TextView>(R.id.detailStatus).apply {
                val label = when {
                    state.saving -> state.savingLabel
                    state.loading -> R.string.detail_loading
                    else -> state.error
                }
                visibility = if (label != null) View.VISIBLE else View.GONE
                text = label?.let { getString(it) }.orEmpty()
            }
            findViewById<View>(R.id.detailRetry).apply {
                visibility = if (state.error != null && !state.loading && !state.saving) View.VISIBLE else View.GONE
                isEnabled = !state.loading && !state.saving
            }
            findViewById<View>(R.id.detailContent).visibility = if (state.item != null) View.VISIBLE else View.GONE
            matches.source(state.item, state.saving)
            if (model.ownsActive && intent.getBooleanExtra("showMatches", false) && !matchesScrolled) {
                matchesScrolled = true
                findViewById<View>(R.id.matchesSection).post {
                    findViewById<android.widget.ScrollView>(R.id.detailContent)
                        .smoothScrollTo(0, findViewById<View>(R.id.matchesSection).top)
                }
            }
            state.item?.let { item ->
                findViewById<TextView>(R.id.detalleNombre).text = item.title
                findViewById<TextView>(R.id.detalleDescripcion).text = item.description
                findViewById<TextView>(R.id.detalleFecha).text = reportDate(item.date)
                findViewById<TextView>(R.id.detalleEstacion).text = item.station
                findViewById<TextView>(R.id.detalleCategoria).text = item.category

                val isLost = item.type == "PERDIDO"
                val typeColor = ContextCompat.getColor(this, if (isLost) R.color.app_error_text else R.color.app_accent_text)
                findViewById<View>(R.id.detalleTipoBadge).setBackgroundResource(
                    if (isLost) R.drawable.bg_badge_lost_soft else R.drawable.bg_badge_found_soft
                )
                findViewById<ImageView>(R.id.imgDetalleTipo).apply {
                    setImageResource(if (isLost) R.drawable.ic_chip_lost else R.drawable.ic_chip_found)
                    imageTintList = ColorStateList.valueOf(typeColor)
                }
                findViewById<TextView>(R.id.txtDetalleTipo).apply {
                    setText(if (isLost) R.string.search_lost else R.string.search_found)
                    setTextColor(typeColor)
                }

                findViewById<TextView>(R.id.detalleEstado).text = when (item.status) {
                    "RECUPERADA" -> getString(R.string.reports_recovered_short)
                    else -> getString(reportStatusLabel(item.status))
                }
                findViewById<TextView>(R.id.detalleRecuperacion).apply {
                    visibility = if (item.status == "RECUPERADA") View.VISIBLE else View.GONE
                    text = item.recoveredAt?.let { getString(R.string.recover_declared_date, messageTime(it)) }
                        ?: getString(R.string.recover_declared)
                }
                val owner = item.author == FirebaseAuth.getInstance().currentUser?.uid
                findViewById<View>(R.id.btnConsultarReporte).apply {
                    visibility = if (!owner && item.status == "ACTIVA") View.VISIBLE else View.GONE
                    isEnabled = !state.saving
                }
                findViewById<View>(R.id.cardConversacionReporte).visibility = if (owner) View.VISIBLE else View.GONE
                findViewById<View>(R.id.btnVerMensajesReporte).visibility = if (owner) View.VISIBLE else View.GONE
                findViewById<View>(R.id.detalleAcciones).visibility = if (model.ownsActive) View.VISIBLE else View.GONE
                findViewById<View>(R.id.detalleSoloLectura).visibility = if (item.status != "ACTIVA") View.VISIBLE else View.GONE
                findViewById<View>(R.id.btnEditarReporte).isEnabled = !state.saving
                findViewById<View>(R.id.btnRetirarReporte).isEnabled = !state.saving
                findViewById<View>(R.id.btnRecuperarReporte).isEnabled = !state.saving
                findViewById<ImageView>(R.id.detalleImagen).apply {
                    if (state.photo == null) setImageResource(R.drawable.min_logo) else setImageBitmap(state.photo)
                }
            }
            state.message?.let { message ->
                model.messageShown()
                Snackbar.make(findViewById(android.R.id.content), message, Snackbar.LENGTH_LONG).show()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("matchesScrolled", matchesScrolled)
        super.onSaveInstanceState(outState)
    }
}
