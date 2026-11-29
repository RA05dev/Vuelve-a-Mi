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
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.ViewModelProvider
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.PublicationOption
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.auth.FirebaseAuth
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class EditarPublicacionActivity : BaseActivity() {
    private lateinit var model: EditPublicationViewModel
    private lateinit var stationSelector: PublicationStationSelector
    private var bound = false
    private var announced = false

    private fun close() { if (model.state.value?.saving != true) finish() }

    private fun hideKeyboard() {
        currentFocus?.let { focused ->
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                .hideSoftInputFromWindow(focused.windowToken, 0)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (FirebaseAuth.getInstance().currentUser == null) { finish(); return }
        setContentView(R.layout.activity_editar_publicacion)
        model = ViewModelProvider(this)[EditPublicationViewModel::class.java]

        val backButton = findViewById<View>(R.id.btnPubVolver)
        val typeBadge = findViewById<View>(R.id.pubTipoBadge)
        val typeDot = findViewById<View>(R.id.pubTipoDot)
        val typeText = findViewById<TextView>(R.id.pubTipoText)
        val title = findViewById<EditText>(R.id.pubNombre)
        val description = findViewById<EditText>(R.id.pubDescripcion)
        val category = findViewById<AutoCompleteTextView>(R.id.pubCategoria)
        val categoryLayout = findViewById<TextInputLayout>(R.id.tilPubCategoria)
        val dateField = findViewById<TextView>(R.id.pubFecha)
        val dateLayout = findViewById<TextInputLayout>(R.id.tilPubFecha)
        val saveButton = findViewById<Button>(R.id.pubPublicar)

        title.doAfterTextChanged { if (bound) model.title = it.toString() }
        description.doAfterTextChanged { if (bound) model.description = it.toString() }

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
            savedMap = savedInstanceState?.getBundle("editPublicationMap"),
            initiallyExpanded = savedInstanceState?.getBoolean("editPublicationMapExpanded") ?: false,
        ) { if (bound) model.station = it }

        fun bindCategories(rows: List<PublicationOption>, selected: String) {
            category.setAdapter(ArrayAdapter(this, R.layout.spinner_estacion_dropdown, rows))
            val current = rows.firstOrNull { it.id == selected }
            category.setText(current?.name.orEmpty(), false)
            category.setOnItemClickListener { _, _, position, _ ->
                rows.getOrNull(position)?.let { chosen ->
                    model.category = chosen.id
                    category.setText(chosen.name, false)
                }
            }
        }

        val openDatePicker = {
            val state = model.state.value
            if (state != null && state.loaded && !state.loading && !state.saving && !state.done) {
                hideKeyboard()
                val day = Calendar.getInstance()
                runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(state.date) }
                    .getOrNull()?.let { day.time = it }
                DatePickerDialog(this, { _, year, month, date ->
                    model.date(String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, date))
                }, day.get(Calendar.YEAR), day.get(Calendar.MONTH), day.get(Calendar.DAY_OF_MONTH)).apply {
                    datePicker.maxDate = System.currentTimeMillis()
                }.show()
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

        fun enable(view: View, value: Boolean) {
            if (view.id == R.id.btnPubVolver) return
            if (view.isClickable || view is EditText || view is Spinner || view is TextInputLayout) {
                view.isEnabled = value
            }
            if (view is ViewGroup) {
                for (index in 0 until view.childCount) enable(view.getChildAt(index), value)
            }
        }

        model.state.observe(this) { state ->
            if (state.type.isNotEmpty()) {
                val isLost = state.type == "PERDIDO"
                typeBadge.visibility = View.VISIBLE
                typeBadge.setBackgroundResource(if (isLost) R.drawable.bg_pub_badge_lost else R.drawable.bg_pub_badge_found)
                typeDot.setBackgroundResource(if (isLost) R.drawable.bg_detail_dot_red else R.drawable.bg_detail_dot_blue)
                typeText.setText(if (isLost) R.string.pub_badge_lost else R.string.pub_badge_found)
                typeText.setTextColor(
                    ContextCompat.getColor(this, if (isLost) R.color.pub_badge_lost_text else R.color.pub_badge_found_text)
                )
            }
            if (state.loaded && !bound) {
                title.setText(model.title)
                description.setText(model.description)
                bindCategories(state.categories, model.category)
                stationSelector.bind(state.stations, state.mapStations, model.station)
                bound = true
            }
            val editable = state.loaded && !state.loading && !state.saving && !state.done
            enable(findViewById(android.R.id.content), editable)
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
            state.photo?.let { findViewById<ImageView>(R.id.pubPreview).setImageBitmap(it) }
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
