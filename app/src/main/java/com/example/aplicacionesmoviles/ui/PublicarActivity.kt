package com.example.aplicacionesmoviles.ui

import android.os.Bundle
import android.view.View
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.ViewModelProvider
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.PublicationOption
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputLayout

/** Both lost/found publication flows share one layout and publication workflow. */
class PublicarActivity : BaseActivity() {
    private lateinit var model: PublicationFormViewModel
    private var confirmationShown = false
    private lateinit var stationSelector: PublicationStationSelector
    private val picker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) model.selectPhoto(contentResolver, uri)
    }

    private fun finishForm() {
        if (model.state.value?.saving == true) return
        if (model.state.value?.published == true) setResult(RESULT_OK)
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        model = ViewModelProvider(this)[PublicationFormViewModel::class.java]
        setContentView(R.layout.activity_publicar)

        val isLost = model.type != "ENCONTRADO"
        findViewById<TextView>(R.id.pubTitulo).setText(
            if (isLost) R.string.pub_lost_title else R.string.pub_found_title
        )
        bindPublicationTypeBadge(isLost)

        val backButton = findViewById<View>(R.id.btnPubVolver)
        val category = findViewById<AutoCompleteTextView>(R.id.pubCategoria)
        val categoryLayout = findViewById<TextInputLayout>(R.id.tilPubCategoria)
        val dateField = findViewById<TextView>(R.id.pubFecha)
        val dateLayout = findViewById<TextInputLayout>(R.id.tilPubFecha)
        val photoPlaceholder = findViewById<View>(R.id.pubPhotoPlaceholder)
        val photoPreviewContainer = findViewById<View>(R.id.pubPhotoPreviewContainer)
        val photoPreview = findViewById<ImageView>(R.id.pubPreview)
        val publishButton = findViewById<Button>(R.id.pubPublicar)

        category.setupDropdown(categoryLayout) { hideKeyboard() }

        stationSelector = PublicationStationSelector(
            activity = this,
            savedMap = savedInstanceState?.getBundle("publicationMap"),
            initiallyExpanded = savedInstanceState?.getBoolean("publicationMapExpanded") ?: false,
        ) { model.stationId = it }

        var boundCategories: List<PublicationOption>? = null

        val openDatePicker = {
            if (!model.busy && model.state.value?.published != true) {
                showPastDatePicker(model.state.value!!.date) { model.setDate(it) }
            }
        }

        backButton.setOnClickListener { finishForm() }
        findViewById<View>(R.id.pubSeleccionarImagen).setOnClickListener {
            hideKeyboard()
            picker.launch("image/*")
        }
        findViewById<View>(R.id.pubRecargar).setOnClickListener { model.loadCatalogs() }
        dateField.setOnClickListener { openDatePicker() }
        dateLayout.setStartIconOnClickListener { openDatePicker() }
        publishButton.setOnClickListener {
            hideKeyboard()
            model.publish(
                findViewById<EditText>(R.id.pubNombre).text.toString(),
                findViewById<EditText>(R.id.pubDescripcion).text.toString(),
                findViewById<MaterialCheckBox>(R.id.pubProtocolo).isChecked,
            )
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { finishForm() }
        })

        model.state.observe(this) { state ->
            if (boundCategories != state.categories && state.categories.isNotEmpty()) {
                boundCategories = state.categories
                category.bindPublicationOptions(state.categories, model.categoryId) { model.categoryId = it.id }
            }
            stationSelector.bind(state.stations, state.mapStations, model.stationId)
            val editable = !model.busy && !state.published
            findViewById<View>(android.R.id.content).setEnabledRecursive(editable, skipIds = setOf(R.id.btnPubVolver))
            backButton.isEnabled = !state.saving
            stationSelector.setEnabled(editable)

            findViewById<View>(R.id.pubProgress).visibility = if (model.busy) View.VISIBLE else View.GONE
            dateField.text = reportDate(state.date)
            publishButton.setText(if (state.saving) R.string.pub_saving else R.string.pub_publish)

            if (state.photo != null) {
                photoPreview.setImageBitmap(state.photo)
                photoPreviewContainer.visibility = View.VISIBLE
                photoPlaceholder.visibility = View.GONE
            } else {
                photoPreviewContainer.visibility = View.GONE
                photoPlaceholder.visibility = View.VISIBLE
            }

            val statusText = when {
                state.saving -> getString(R.string.pub_saving)
                state.loading -> getString(R.string.pub_loading_catalogs)
                state.processingPhoto -> getString(R.string.pub_processing_photo)
                state.message != null -> getString(state.message)
                else -> ""
            }
            findViewById<TextView>(R.id.pubEstado).apply {
                text = statusText
                visibility = if (statusText.isEmpty()) View.GONE else View.VISIBLE
            }
            findViewById<View>(R.id.pubRecargar).visibility =
                if (!state.loading && (state.categories.isEmpty() || state.stations.isEmpty())) View.VISIBLE else View.GONE

            if (state.message != null && !model.busy) {
                model.messageShown()
                Snackbar.make(findViewById(android.R.id.content), state.message, Snackbar.LENGTH_LONG).show()
            }
            if (state.published && !state.saving && !confirmationShown) {
                confirmationShown = true
                Snackbar.make(findViewById(android.R.id.content), R.string.pub_saved_message, Snackbar.LENGTH_LONG)
                    .addCallback(object : Snackbar.Callback() {
                        override fun onDismissed(transientBottomBar: Snackbar?, event: Int) { finishForm() }
                    }).show()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBundle("publicationMap", stationSelector.saveState())
        outState.putBoolean("publicationMapExpanded", stationSelector.mapExpanded)
        super.onSaveInstanceState(outState)
    }

    override fun onLowMemory() {
        super.onLowMemory()
        stationSelector.onLowMemory()
    }
}
