package com.example.aplicacionesmoviles.ui

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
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
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        model = ViewModelProvider(this)[PublicationFormViewModel::class.java]
        setContentView(if (model.type == "ENCONTRADO") R.layout.activity_encontre else R.layout.activity_perdi)
        val category = findViewById<Spinner>(R.id.pubCategoria)
        stationSelector = PublicationStationSelector(this, savedInstanceState?.getBundle("publicationMap")) { model.stationId = it }
        var boundCategories: List<PublicationOption>? = null
        fun bindOptions(spinner: Spinner, options: List<PublicationOption>, selected: String, onSelect: (String) -> Unit) {
            val rows = listOf(PublicationOption("", getString(R.string.pub_select_option))) + options
            spinner.onItemSelectedListener = null
            spinner.adapter = ArrayAdapter(this, R.layout.spinner_estacion_selected, rows).apply { setDropDownViewResource(R.layout.spinner_estacion_dropdown) }
            spinner.setSelection(rows.indexOfFirst { it.id == selected }.coerceAtLeast(0))
            spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) { onSelect(rows[position].id) }
            }
        }
        fun enable(view: View, value: Boolean) {
            if (view.isClickable || view is EditText || view is Spinner) view.isEnabled = value
            if (view is ViewGroup) for (i in 0 until view.childCount) enable(view.getChildAt(i), value)
        }
        findViewById<View>(R.id.pubVolver).setOnClickListener { finishForm() }
        findViewById<View>(R.id.pubSeleccionarImagen).setOnClickListener { picker.launch("image/*") }
        findViewById<View>(R.id.pubRecargar).setOnClickListener { model.loadCatalogs() }
        findViewById<View>(R.id.pubFecha).setOnClickListener {
            val day = Calendar.getInstance()
            runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(model.state.value!!.date) }.getOrNull()?.let { day.time = it }
            DatePickerDialog(this, { _, year, month, date ->
                model.setDate(String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, date))
            }, day.get(Calendar.YEAR), day.get(Calendar.MONTH), day.get(Calendar.DAY_OF_MONTH)).apply {
                datePicker.maxDate = System.currentTimeMillis()
            }.show()
        }
        findViewById<View>(R.id.pubPublicar).setOnClickListener {
            model.publish(findViewById<EditText>(R.id.pubNombre).text.toString(),
                findViewById<EditText>(R.id.pubDescripcion).text.toString(), findViewById<MaterialCheckBox>(R.id.pubProtocolo).isChecked)
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { finishForm() }
        })
        model.state.observe(this) { state ->
            if (boundCategories != state.categories && state.categories.isNotEmpty()) {
                boundCategories = state.categories
                bindOptions(category, state.categories, model.categoryId) { model.categoryId = it }
            }
            stationSelector.bind(state.stations, state.mapStations, model.stationId)
            enable(findViewById(android.R.id.content), !model.busy && !state.published)
            stationSelector.setEnabled(!model.busy && !state.published)
            findViewById<View>(R.id.pubVolver).isEnabled = !state.saving
            findViewById<View>(R.id.pubProgress).visibility = if (model.busy) View.VISIBLE else View.GONE
            findViewById<TextView>(R.id.pubFecha).text = state.date.split('-').reversed().joinToString("/")
            state.photo?.let { findViewById<ImageView>(R.id.pubPreview).setImageBitmap(it) }
            findViewById<TextView>(R.id.pubEstado).text = when {
                state.saving -> getString(R.string.pub_saving)
                state.loading -> getString(R.string.pub_loading_catalogs)
                state.processingPhoto -> getString(R.string.pub_processing_photo)
                state.message != null -> getString(state.message)
                else -> ""
            }
            findViewById<View>(R.id.pubRecargar).visibility = if (!state.loading && (state.categories.isEmpty() || state.stations.isEmpty())) View.VISIBLE else View.GONE
            if (state.message != null && !model.busy) {
                model.messageShown()
                Snackbar.make(findViewById(android.R.id.content), state.message, Snackbar.LENGTH_LONG).show()
            }
            if (state.published && !state.saving && !confirmationShown) {
                confirmationShown = true
                MaterialAlertDialogBuilder(this).setTitle(R.string.pub_saved_title).setMessage(R.string.pub_saved_message)
                    .setPositiveButton(R.string.pub_back_home) { _, _ -> finishForm() }.setCancelable(false).show()
            }
        }
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBundle("publicationMap", stationSelector.saveState())
        super.onSaveInstanceState(outState)
    }
    override fun onLowMemory() { super.onLowMemory(); stationSelector.onLowMemory() }
}
