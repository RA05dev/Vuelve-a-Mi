package com.example.aplicacionesmoviles.ui

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.ViewModelProvider
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.PublicationOption
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class EditarPublicacionActivity : AppCompatActivity() {
    private lateinit var model: EditPublicationViewModel
    private var bound = false
    private var announced = false
    private fun close() { if (model.state.value?.saving != true) finish() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (FirebaseAuth.getInstance().currentUser == null) { finish(); return }
        setContentView(R.layout.activity_editar_publicacion)
        model = ViewModelProvider(this)[EditPublicationViewModel::class.java]
        val title = findViewById<EditText>(R.id.pubNombre)
        val description = findViewById<EditText>(R.id.pubDescripcion)
        title.doAfterTextChanged { if (bound) model.title = it.toString() }
        description.doAfterTextChanged { if (bound) model.description = it.toString() }
        fun options(spinner: Spinner, rows: List<PublicationOption>, selected: String, action: (String) -> Unit) {
            val all = listOf(PublicationOption("",getString(R.string.pub_select_option))) + rows
            spinner.onItemSelectedListener = null
            spinner.adapter = ArrayAdapter(this,R.layout.spinner_estacion_selected,all).apply { setDropDownViewResource(R.layout.spinner_estacion_dropdown) }
            spinner.setSelection(all.indexOfFirst { it.id == selected }.coerceAtLeast(0))
            spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                override fun onItemSelected(parent: AdapterView<*>?,view: View?,position: Int,id: Long) { action(all[position].id) }
            }
        }
        findViewById<View>(R.id.pubVolver).setOnClickListener { close() }
        findViewById<View>(R.id.pubRecargar).setOnClickListener { bound = false; model.load() }
        findViewById<View>(R.id.pubPublicar).setOnClickListener { model.save() }
        findViewById<View>(R.id.pubFecha).setOnClickListener {
            val day = Calendar.getInstance()
            runCatching { SimpleDateFormat("yyyy-MM-dd",Locale.US).parse(model.state.value!!.date) }.getOrNull()?.let { day.time = it }
            DatePickerDialog(this,{ _, year, month, date -> model.date(String.format(Locale.US,"%04d-%02d-%02d",year,month+1,date)) },
                day.get(Calendar.YEAR),day.get(Calendar.MONTH),day.get(Calendar.DAY_OF_MONTH)).apply { datePicker.maxDate = System.currentTimeMillis() }.show()
        }
        onBackPressedDispatcher.addCallback(this,object : OnBackPressedCallback(true) { override fun handleOnBackPressed() { close() } })
        fun enable(view: View, value: Boolean) {
            if (view.isClickable || view is EditText || view is Spinner) view.isEnabled = value
            if (view is ViewGroup) for (index in 0 until view.childCount) enable(view.getChildAt(index),value)
        }
        model.state.observe(this) { state ->
            if (state.loaded && !bound) {
                title.setText(model.title); description.setText(model.description)
                options(findViewById(R.id.pubCategoria),state.categories,model.category) { model.category = it }
                options(findViewById(R.id.pubEstacion),state.stations,model.station) { model.station = it }
                bound = true
            }
            enable(findViewById(android.R.id.content),state.loaded && !state.loading && !state.saving && !state.done)
            findViewById<View>(R.id.pubVolver).isEnabled = !state.saving
            findViewById<View>(R.id.pubRecargar).apply { visibility = if (!state.loaded && !state.loading) View.VISIBLE else View.GONE; isEnabled = !state.loading && !state.saving }
            findViewById<View>(R.id.pubProgress).visibility = if (state.loading || state.saving) View.VISIBLE else View.GONE
            findViewById<TextView>(R.id.pubEstado).text = when { state.loading -> getString(R.string.detail_loading); state.saving -> getString(R.string.pub_saving); else -> "" }
            findViewById<TextView>(R.id.pubFecha).text = reportDate(state.date)
            state.photo?.let { findViewById<ImageView>(R.id.pubPreview).setImageBitmap(it) }
            state.message?.let { model.messageShown(); Snackbar.make(findViewById(android.R.id.content),it,Snackbar.LENGTH_LONG).show() }
            if (state.done && !announced) {
                announced = true; setResult(RESULT_OK)
                MaterialAlertDialogBuilder(this).setTitle(R.string.edit_report_title).setMessage(R.string.edit_report_saved)
                    .setPositiveButton(R.string.reports_close) { _, _ -> finish() }.setCancelable(false).show()
            }
        }
    }
}
