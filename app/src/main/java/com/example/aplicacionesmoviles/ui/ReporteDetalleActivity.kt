package com.example.aplicacionesmoviles.ui

import android.app.Dialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.ViewModelProvider
import com.example.aplicacionesmoviles.R
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth

/** One live detail screen for Inicio, Buscar and Reportes. */
class ReporteDetalleActivity : BaseActivity() {
    private lateinit var model: ReportDetailViewModel
    private lateinit var matches: MatchesController
    private var matchesScrolled = false
    private var optionsSheet: BottomSheetDialog? = null
    private var photoDialog: Dialog? = null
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
        findViewById<View>(R.id.btnDetalleOpciones).setOnClickListener { showOptionsSheet() }
        findViewById<View>(R.id.detalleImagen).setOnClickListener { showFullPhoto() }
        findViewById<View>(R.id.detalleAmpliarFoto).setOnClickListener { showFullPhoto() }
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
            findViewById<View>(R.id.btnDetalleOpciones).apply {
                visibility = if (model.ownsActive) View.VISIBLE else View.GONE
                isEnabled = !state.saving
            }
            matches.source(state.item, state.saving)
            if (model.ownsActive && intent.getBooleanExtra("showMatches", false) && !matchesScrolled) {
                matchesScrolled = true
                findViewById<View>(R.id.matchesSection).post {
                    findViewById<NestedScrollView>(R.id.detailContent)
                        .smoothScrollTo(0, findViewById<View>(R.id.matchesSection).top)
                }
            }
            val bottomBar = findViewById<View>(R.id.detailBottomBar)
            val item = state.item
            if (item == null) {
                bottomBar.visibility = View.GONE
            } else {
                findViewById<TextView>(R.id.detalleNombre).text = item.title
                val timeLabel = reportRelativeTime(this, item.createdAt, item.date)
                findViewById<TextView>(R.id.detalleSubtitulo).text = if (!state.authorName.isNullOrBlank()) {
                    getString(R.string.detail_reported_by_time, state.authorName, timeLabel)
                } else {
                    getString(R.string.detail_published_time, timeLabel)
                }
                findViewById<TextView>(R.id.detalleDescripcion).text = item.description
                findViewById<TextView>(R.id.detalleFecha).text = reportDate(item.date)
                findViewById<TextView>(R.id.detalleEstacion).text = item.station
                findViewById<TextView>(R.id.detalleCategoria).text = item.category

                val isLost = item.type == "PERDIDO"
                findViewById<View>(R.id.detalleTipoBadge).setBackgroundResource(
                    if (isLost) R.drawable.bg_detail_badge_lost else R.drawable.bg_detail_badge_found
                )
                findViewById<View>(R.id.imgDetalleTipo).setBackgroundResource(
                    if (isLost) R.drawable.bg_detail_dot_red else R.drawable.bg_detail_dot_blue
                )
                findViewById<TextView>(R.id.txtDetalleTipo).apply {
                    setText(if (isLost) R.string.detail_type_lost else R.string.detail_type_found)
                    setTextColor(
                        androidx.core.content.ContextCompat.getColor(
                            this@ReporteDetalleActivity,
                            if (isLost) R.color.app_error_text else R.color.app_info_text
                        )
                    )
                }

                val activeOrRecovered = item.status == "ACTIVA" || item.status == "RECUPERADA"
                findViewById<View>(R.id.detalleEstadoBadge).setBackgroundResource(
                    if (activeOrRecovered) R.drawable.bg_detail_badge_active else R.drawable.bg_detail_badge_neutral
                )
                findViewById<View>(R.id.imgDetalleEstado).visibility =
                    if (activeOrRecovered) View.VISIBLE else View.GONE
                findViewById<TextView>(R.id.detalleEstado).text = when (item.status) {
                    "RECUPERADA" -> getString(R.string.reports_recovered_short)
                    else -> getString(reportStatusLabel(item.status))
                }

                findViewById<TextView>(R.id.detalleRecuperacion).apply {
                    visibility = if (item.status == "RECUPERADA") View.VISIBLE else View.GONE
                    text = item.recoveredAt?.let { getString(R.string.recover_declared_date, messageTime(it)) }
                        ?: getString(R.string.recover_declared)
                }
                findViewById<View>(R.id.detalleSoloLectura).visibility =
                    if (item.status != "ACTIVA") View.VISIBLE else View.GONE

                val owner = item.author == FirebaseAuth.getInstance().currentUser?.uid
                val showConsult = !owner && item.status == "ACTIVA"
                val showMessages = owner
                val showRecover = model.ownsActive

                bottomBar.visibility = if (showConsult || showMessages || showRecover) View.VISIBLE else View.GONE
                findViewById<View>(R.id.btnConsultarReporte).apply {
                    visibility = if (showConsult) View.VISIBLE else View.GONE
                    isEnabled = !state.saving
                }
                findViewById<View>(R.id.btnVerMensajesReporte).apply {
                    visibility = if (showMessages) View.VISIBLE else View.GONE
                    isEnabled = !state.saving
                }
                findViewById<View>(R.id.btnRecuperarReporte).apply {
                    visibility = if (showRecover) View.VISIBLE else View.GONE
                    isEnabled = !state.saving
                }
                findViewById<ImageView>(R.id.detalleImagen).apply {
                    if (state.photo == null) setImageResource(R.drawable.min_logo) else setImageBitmap(state.photo)
                }
                findViewById<View>(R.id.detalleAmpliarFoto).visibility =
                    if (state.photo != null) View.VISIBLE else View.GONE
            }
            state.message?.let { message ->
                model.messageShown()
                Snackbar.make(findViewById(android.R.id.content), message, Snackbar.LENGTH_LONG).show()
            }
        }
    }

    private fun showOptionsSheet() {
        val item = model.state.value?.item ?: return
        if (!model.ownsActive || model.state.value?.saving == true) return
        optionsSheet?.dismiss()
        val sheet = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.dialog_detalle_opciones, null)
        view.findViewById<View>(R.id.btnEditarReporte).setOnClickListener {
            sheet.dismiss()
            if (model.ownsActive && model.state.value?.saving != true) {
                editor.launch(Intent(this, EditarPublicacionActivity::class.java).putExtra("publicationId", item.id))
            }
        }
        view.findViewById<View>(R.id.btnRetirarReporte).setOnClickListener {
            sheet.dismiss()
            if (model.ownsActive && model.state.value?.saving != true) {
                MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_VuelveAMi_MaterialAlertDialog_Danger)
                    .setTitle(R.string.detail_withdraw_title)
                    .setMessage(R.string.detail_withdraw_message)
                    .setPositiveButton(R.string.detail_withdraw) { _, _ -> model.withdraw() }
                    .setNegativeButton(R.string.reports_cancel, null)
                    .show()
            }
        }
        sheet.setContentView(view)
        sheet.setOnDismissListener { if (optionsSheet === sheet) optionsSheet = null }
        optionsSheet = sheet
        sheet.show()
    }

    private fun showFullPhoto() {
        val state = model.state.value ?: return
        val photo = state.photo ?: return
        photoDialog?.dismiss()
        val dialog = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val view = layoutInflater.inflate(R.layout.dialog_foto_completa, null)
        view.findViewById<ImageView>(R.id.imgFotoCompleta).setImageBitmap(photo)
        view.findViewById<TextView>(R.id.txtTituloFotoCompleta).text = state.item?.title.orEmpty()
        view.findViewById<View>(R.id.btnCerrarFoto).setOnClickListener { dialog.dismiss() }
        view.findViewById<View>(R.id.fotoCompletaFondo).setOnClickListener { dialog.dismiss() }
        dialog.setContentView(view)
        dialog.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
        dialog.setOnDismissListener { if (photoDialog === dialog) photoDialog = null }
        photoDialog = dialog
        dialog.show()
    }

    override fun onStop() {
        optionsSheet?.dismiss()
        optionsSheet = null
        photoDialog?.dismiss()
        photoDialog = null
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("matchesScrolled", matchesScrolled)
        super.onSaveInstanceState(outState)
    }
}
