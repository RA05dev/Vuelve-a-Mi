package com.example.aplicacionesmoviles.ui

import android.app.DatePickerDialog
import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.ViewModelProvider
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.PublicationOption
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputLayout
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Both XML entry screens share a form and one publication workflow. */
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

    private fun hideKeyboard() {
        currentFocus?.let { focused ->
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                .hideSoftInputFromWindow(focused.windowToken, 0)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        model = ViewModelProvider(this)[PublicationFormViewModel::class.java]
        setContentView(if (model.type == "ENCONTRADO") R.layout.activity_encontre else R.layout.activity_perdi)

        val backButton = findViewById<View>(R.id.btnPubVolver)
        val category = findViewById<AutoCompleteTextView>(R.id.pubCategoria)
        val categoryLayout = findViewById<TextInputLayout>(R.id.tilPubCategoria)
        val dateField = findViewById<TextView>(R.id.pubFecha)
        val dateLayout = findViewById<TextInputLayout>(R.id.tilPubFecha)
        val photoPlaceholder = findViewById<View>(R.id.pubPhotoPlaceholder)
        val photoPreviewContainer = findViewById<View>(R.id.pubPhotoPreviewContainer)
        val photoPreview = findViewById<ImageView>(R.id.pubPreview)
        val publishButton = findViewById<Button>(R.id.pubPublicar)

        category.setDropDownBackgroundResource(R.color.app_surface)
        val openCategories = {
            if (category.isEnabled && category.adapter != null) {
                hideKeyboard()
                category.showDropDown()
            }
        }
        category.setOnClickListener { openCategories() }
        categoryLayout.setEndIconOnClickListener {
            if (category.isPopupShowing) category.dismissDropDown() else openCategories()
        }

        stationSelector = PublicationStationSelector(
            activity = this,
            savedMap = savedInstanceState?.getBundle("publicationMap"),
            initiallyExpanded = savedInstanceState?.getBoolean("publicationMapExpanded") ?: false,
        ) { model.stationId = it }

        var boundCategories: List<PublicationOption>? = null
        fun bindCategories(options: List<PublicationOption>, selected: String) {
            category.setAdapter(ArrayAdapter(this, R.layout.spinner_estacion_dropdown, options))
            val current = options.firstOrNull { it.id == selected }
            category.setText(current?.name.orEmpty(), false)
            category.setOnItemClickListener { _, _, position, _ ->
                options.getOrNull(position)?.let { chosen ->
                    model.categoryId = chosen.id
                    category.setText(chosen.name, false)
                }
            }
        }

        fun enable(view: View, value: Boolean) {
            if (view.id == R.id.btnPubVolver) return
            if (view.isClickable || view is EditText || view is Spinner || view is TextInputLayout) {
                view.isEnabled = value
            }
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) enable(view.getChildAt(i), value)
            }
        }

        val openDatePicker = {
            if (!model.busy && model.state.value?.published != true) {
                hideKeyboard()
                val day = Calendar.getInstance()
                runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(model.state.value!!.date) }
                    .getOrNull()?.let { day.time = it }
                DatePickerDialog(this, { _, year, month, date ->
                    model.setDate(String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, date))
                }, day.get(Calendar.YEAR), day.get(Calendar.MONTH), day.get(Calendar.DAY_OF_MONTH)).apply {
                    datePicker.maxDate = System.currentTimeMillis()
                }.show()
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
                bindCategories(state.categories, model.categoryId)
            }
            stationSelector.bind(state.stations, state.mapStations, model.stationId)
            val editable = !model.busy && !state.published
            enable(findViewById(android.R.id.content), editable)
            backButton.isEnabled = !state.saving
            stationSelector.setEnabled(editable)

            findViewById<View>(R.id.pubProgress).visibility = if (model.busy) View.VISIBLE else View.GONE
            dateField.text = state.date.split('-').reversed().joinToString("/")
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
