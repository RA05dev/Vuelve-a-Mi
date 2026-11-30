package com.example.aplicacionesmoviles.ui

import android.os.Bundle
import android.view.View
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.ViewModelProvider
import com.example.aplicacionesmoviles.R
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.auth.FirebaseAuth

class EditarPublicacionActivity : BaseActivity() {
    private lateinit var model: EditPublicationViewModel
    private lateinit var stationSelector: PublicationStationSelector
    private var bound = false
    private var announced = false

    private fun close() { if (model.state.value?.saving != true) finish() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (FirebaseAuth.getInstance().currentUser == null) { finish(); return }
        setContentView(R.layout.activity_publicar)
        model = ViewModelProvider(this)[EditPublicationViewModel::class.java]

        findViewById<TextView>(R.id.pubTitulo).setText(R.string.edit_report_title)
        findViewById<View>(R.id.pubEditHelp).visibility = View.VISIBLE
        findViewById<View>(R.id.pubSeleccionarImagen).visibility = View.GONE
        findViewById<View>(R.id.pubEditPreview).visibility = View.VISIBLE
        findViewById<View>(R.id.pubProtocolo).visibility = View.GONE

        val backButton = findViewById<View>(R.id.btnPubVolver)
        val title = findViewById<EditText>(R.id.pubNombre)
        val description = findViewById<EditText>(R.id.pubDescripcion)
        val category = findViewById<AutoCompleteTextView>(R.id.pubCategoria)
        val categoryLayout = findViewById<TextInputLayout>(R.id.tilPubCategoria)
        val dateField = findViewById<TextView>(R.id.pubFecha)
        val dateLayout = findViewById<TextInputLayout>(R.id.tilPubFecha)
        val editPreview = findViewById<ImageView>(R.id.pubEditPreview)
        val saveButton = findViewById<Button>(R.id.pubPublicar)
        saveButton.setText(R.string.edit_report_save)

        title.doAfterTextChanged { if (bound) model.title = it.toString() }
        description.doAfterTextChanged { if (bound) model.description = it.toString() }

        category.setupDropdown(categoryLayout) { hideKeyboard() }

        stationSelector = PublicationStationSelector(
            activity = this,
            savedMap = savedInstanceState?.getBundle("editPublicationMap"),
            initiallyExpanded = savedInstanceState?.getBoolean("editPublicationMapExpanded") ?: false,
        ) { if (bound) model.station = it }

        val openDatePicker = {
            val state = model.state.value
            if (state != null && state.loaded && !state.loading && !state.saving && !state.done) {
                showPastDatePicker(state.date) { model.date(it) }
            }
        }

        backButton.setOnClickListener { close() }
        findViewById<View>(R.id.pubRecargar).setOnClickListener { bound = false; model.load() }
        saveButton.setOnClickListener { hideKeyboard(); model.save() }
        dateField.setOnClickListener { openDatePicker() }
        dateLayout.setStartIconOnClickListener { openDatePicker() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { close() }
        })

        model.state.observe(this) { state ->
            if (state.type.isNotEmpty()) {
                bindPublicationTypeBadge(isLost = state.type == "PERDIDO")
            }
            if (state.loaded && !bound) {
                title.setText(model.title)
                description.setText(model.description)
                category.bindPublicationOptions(state.categories, model.category) { model.category = it.id }
                stationSelector.bind(state.stations, state.mapStations, model.station)
                bound = true
            }
            val editable = state.loaded && !state.loading && !state.saving && !state.done
            findViewById<View>(android.R.id.content).setEnabledRecursive(editable, skipIds = setOf(R.id.btnPubVolver))
            backButton.isEnabled = !state.saving
            stationSelector.setEnabled(editable)

            findViewById<View>(R.id.pubRecargar).apply {
                visibility = if (!state.loaded && !state.loading) View.VISIBLE else View.GONE
                isEnabled = !state.loading && !state.saving
            }
            findViewById<View>(R.id.pubProgress).visibility = if (state.loading || state.saving) View.VISIBLE else View.GONE
            val statusText = when {
                state.loading -> getString(R.string.detail_loading)
                state.saving -> getString(R.string.pub_saving)
                else -> ""
            }
            findViewById<TextView>(R.id.pubEstado).apply {
                text = statusText
                visibility = if (statusText.isEmpty()) View.GONE else View.VISIBLE
            }
            saveButton.setText(if (state.saving) R.string.pub_saving else R.string.edit_report_save)
            dateField.text = reportDate(state.date)
            state.photo?.let { editPreview.setImageBitmap(it) }
            state.message?.let {
                model.messageShown()
                Snackbar.make(findViewById(android.R.id.content), it, Snackbar.LENGTH_LONG).show()
            }
            if (state.done && !announced) {
                announced = true
                setResult(RESULT_OK)
                Snackbar.make(findViewById(android.R.id.content), R.string.edit_report_saved, Snackbar.LENGTH_LONG)
                    .addCallback(object : Snackbar.Callback() {
                        override fun onDismissed(transientBottomBar: Snackbar?, event: Int) { finish() }
                    }).show()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBundle("editPublicationMap", stationSelector.saveState())
        outState.putBoolean("editPublicationMapExpanded", stationSelector.mapExpanded)
        super.onSaveInstanceState(outState)
    }

    override fun onLowMemory() {
        super.onLowMemory()
        stationSelector.onLowMemory()
    }
}
