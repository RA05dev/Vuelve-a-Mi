package com.example.aplicacionesmoviles.ui

import android.app.Activity
import android.app.DatePickerDialog
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.PublicationOption
import com.google.android.material.textfield.TextInputLayout
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

internal fun Activity.hideKeyboard(fallbackView: View? = null, clearFocus: Boolean = false) {
    val focused = currentFocus
    val token = focused?.windowToken ?: fallbackView?.windowToken ?: return
    (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
        .hideSoftInputFromWindow(token, 0)
    if (clearFocus) focused?.clearFocus()
}

internal fun View.setEnabledRecursive(
    enabled: Boolean,
    skipIds: Set<Int> = emptySet(),
    includeFormWidgets: Boolean = true,
) {
    if (id in skipIds) return
    val isTarget = isClickable || this is EditText ||
        (includeFormWidgets && (this is Spinner || this is TextInputLayout))
    if (isTarget) isEnabled = enabled
    if (this is ViewGroup) {
        for (index in 0 until childCount) {
            getChildAt(index).setEnabledRecursive(enabled, skipIds, includeFormWidgets)
        }
    }
}

internal fun Activity.showPastDatePicker(currentIsoDate: String, onSelected: (String) -> Unit) {
    hideKeyboard()
    val day = Calendar.getInstance()
    if (currentIsoDate.isNotEmpty()) {
        runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(currentIsoDate) }
            .getOrNull()?.let { day.time = it }
    }
    DatePickerDialog(
        this,
        { _, year, month, date ->
            onSelected(String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, date))
        },
        day.get(Calendar.YEAR),
        day.get(Calendar.MONTH),
        day.get(Calendar.DAY_OF_MONTH),
    ).apply {
        datePicker.maxDate = System.currentTimeMillis()
    }.show()
}

internal fun AutoCompleteTextView.setupDropdown(
    layout: TextInputLayout,
    onBeforeOpen: () -> Unit,
) {
    setDropDownBackgroundResource(R.color.app_surface)
    val open = {
        if (isEnabled && adapter != null) {
            onBeforeOpen()
            showDropDown()
        }
    }
    setOnClickListener { open() }
    layout.setEndIconOnClickListener {
        if (isPopupShowing) dismissDropDown() else open()
    }
}

internal fun AutoCompleteTextView.bindPublicationOptions(
    options: List<PublicationOption>,
    selectedId: String,
    onSelected: (PublicationOption) -> Unit,
) {
    setAdapter(ArrayAdapter(context, R.layout.spinner_estacion_dropdown, options))
    val current = options.firstOrNull { it.id == selectedId }
    setText(current?.name.orEmpty(), false)
    setOnItemClickListener { _, _, position, _ ->
        options.getOrNull(position)?.let { chosen ->
            onSelected(chosen)
            setText(chosen.name, false)
        }
    }
}

internal fun Activity.bindPublicationTypeBadge(isLost: Boolean) {
    val badge = findViewById<View>(R.id.pubTipoBadge) ?: return
    val dot = findViewById<View>(R.id.pubTipoDot)
    val label = findViewById<TextView>(R.id.pubTipoText)
    badge.visibility = View.VISIBLE
    badge.setBackgroundResource(if (isLost) R.drawable.bg_pub_badge_lost else R.drawable.bg_pub_badge_found)
    dot?.setBackgroundResource(if (isLost) R.drawable.bg_detail_dot_red else R.drawable.bg_detail_dot_blue)
    label?.setText(if (isLost) R.string.pub_badge_lost else R.string.pub_badge_found)
    label?.setTextColor(
        ContextCompat.getColor(this, if (isLost) R.color.app_error_text else R.color.app_info_text)
    )
}
