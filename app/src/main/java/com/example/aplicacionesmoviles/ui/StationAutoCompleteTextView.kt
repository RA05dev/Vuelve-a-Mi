package com.example.aplicacionesmoviles.ui

import android.content.Context
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatAutoCompleteTextView

/** El catálogo también es válido como desplegable vacío, sin exigir una primera letra. */
class StationAutoCompleteTextView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    AppCompatAutoCompleteTextView(context, attrs) {
    override fun enoughToFilter(): Boolean = true
}
