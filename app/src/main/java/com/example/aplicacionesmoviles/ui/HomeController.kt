package com.example.aplicacionesmoviles.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import com.example.aplicacionesmoviles.R
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth

/** Binds existing XML controls. Publication data will be supplied by the Sprint 2 repository. */
class HomeController(private val activity: MainActivity, private val model: AccountViewModel) {
    private val preferences = activity.getSharedPreferences("home_station", Context.MODE_PRIVATE)
    private val favoriteKey = "station_" + FirebaseAuth.getInstance().currentUser!!.uid
    private val stations = activity.resources.getStringArray(R.array.home_estaciones)
    private val spinner = activity.findViewById<Spinner>(R.id.spinnerEstaciones)
    private val favorite = activity.findViewById<MaterialCheckBox>(R.id.checkMiEstacion)
    private val filters = activity.findViewById<ChipGroup>(R.id.homeFilterGroup)
    private val search = activity.findViewById<EditText>(R.id.etBuscar)
    private val cards = activity.findViewById<LinearLayout>(R.id.homePublicationCards)
    private var publications = emptyList<HomePublication>()
    private var loading = true

    init {
        spinner.adapter = ArrayAdapter.createFromResource(activity, R.array.home_estaciones, R.layout.spinner_estacion_selected)
            .apply { setDropDownViewResource(R.layout.spinner_estacion_dropdown) }
        val initial = stations.indexOf(preferences.getString(favoriteKey, null)).coerceAtLeast(0)
        spinner.setSelection(initial)
        favorite.isChecked = initial > 0
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (position == 0 && favorite.isChecked) favorite.isChecked = false
                else if (favorite.isChecked) saveFavorite()
                renderPublications()
            }
        }
        favorite.setOnCheckedChangeListener { _, checked ->
            if (checked && spinner.selectedItemPosition <= 0) {
                favorite.isChecked = false
                notice(R.string.home_elegir_estacion)
            } else if (checked) saveFavorite()
            else preferences.edit().remove(favoriteKey).apply()
        }
        filters.setOnCheckedStateChangeListener { _, checked ->
            if (R.id.chipCerca in checked) {
                val saved = stations.indexOf(preferences.getString(favoriteKey, null))
                if (saved > 0) spinner.setSelection(saved)
                if (saved <= 0 && spinner.selectedItemPosition <= 0) {
                    filters.check(R.id.chipTodos)
                    notice(R.string.home_elegir_estacion)
                } else notice(R.string.home_cerca_detalle)
            }
            renderPublications()
        }
        search.doAfterTextChanged { renderPublications() }
        bind(R.id.navPerfil) { model.navigate(AccountScreen.PROFILE) }
        bind(R.id.btnPerfil) { model.navigate(AccountScreen.PROFILE) }
        bind(R.id.navHome) { activity.findViewById<View>(R.id.mainScrollView).scrollTo(0, 0) }
        bind(R.id.navBuscar) { focusSearch() }
        bind(R.id.navMisReportes) { notice(R.string.home_reportes_pendiente) }
        bind(R.id.btnPerdi) { publicationPending(R.string.lo_perdi) }
        bind(R.id.btnEncontre) { publicationPending(R.string.lo_encontre) }
        bind(R.id.imgNoti) {
            MaterialAlertDialogBuilder(activity).setTitle(R.string.notificaciones)
                .setView(R.layout.dialog_notificaciones).setPositiveButton(R.string.cerrar, null).show()
        }
        bind(R.id.btnServicio) { showLineInfo() }
        bind(R.id.txtInfoTren) { showLineInfo() }
    }

    fun render(state: AccountState) {
        loading = state.busy
        activity.findViewById<TextView>(R.id.tvSaludo).text = if (state.name.isBlank()) activity.getString(R.string.home_saludo_inicial) else activity.getString(R.string.saludo, state.name)
        activity.findViewById<ImageView>(R.id.btnPerfil).let {
            if (state.avatar == null) it.setImageResource(R.drawable.foto_perfil) else it.setImageBitmap(state.avatar)
        }
        activity.findViewById<View>(R.id.homeProgress).visibility = if (loading) View.VISIBLE else View.GONE
        renderPublications()
    }

    /** Entry point for the remote publication repository; no fabricated data is inserted. */
    fun submitPublications(items: List<HomePublication>) {
        publications = items.toList()
        renderPublications()
    }

    private fun renderPublications() {
        val query = search.text.toString().trim()
        val station = stations.getOrNull(spinner.selectedItemPosition)
        val checked = filters.checkedChipId
        val hasFilters = query.isNotBlank() || spinner.selectedItemPosition > 0 ||
            checked in listOf(R.id.chipPerdidos, R.id.chipEncontrados, R.id.chipCerca)
        activity.findViewById<TextView>(R.id.txtRecientesInicio).setText(
            if (hasFilters) R.string.home_resultados else R.string.home_recientes
        )
        val results = publications.asSequence().filter { item ->
            (query.isBlank() || item.title.contains(query, true) || item.description.contains(query, true)) &&
                (spinner.selectedItemPosition <= 0 || item.station == station) &&
                (checked != R.id.chipPerdidos || item.type == HomePublication.Type.PERDIDO) &&
                (checked != R.id.chipEncontrados || item.type == HomePublication.Type.ENCONTRADO)
        }.sortedByDescending { it.createdAt }.take(20).toList()
        cards.removeAllViews()
        activity.findViewById<TextView>(R.id.homeEmpty).apply {
            visibility = if (!loading && results.isEmpty()) View.VISIBLE else View.GONE
            setText(if (hasFilters) R.string.home_sin_coincidencias else R.string.home_sin_publicaciones)
        }
        for (item in results) {
            val card = activity.layoutInflater.inflate(R.layout.item_publicacion_inicio, cards, false)
            card.findViewById<TextView>(R.id.txtNombreObjeto).text = item.title
            card.findViewById<TextView>(R.id.txtDescripcion).text = item.description
            card.findViewById<TextView>(R.id.txtEstacion).text = item.station
            card.findViewById<TextView>(R.id.txtTipo).apply {
                setText(if (item.type == HomePublication.Type.PERDIDO) R.string.perdidos else R.string.encontrados)
                setBackgroundResource(if (item.type == HomePublication.Type.PERDIDO) R.drawable.bg_pill_red else R.drawable.bg_pill_green)
            }
            card.findViewById<ImageView>(R.id.imgObjeto).apply {
                // The remote repository will provide authenticated image loading. Never load arbitrary URI schemes.
                val uri = item.imageUri?.let(Uri::parse)
                if (uri?.scheme in listOf("content", "android.resource")) setImageURI(uri)
            }
            card.setOnClickListener {
                MaterialAlertDialogBuilder(activity).setTitle(item.title)
                    .setMessage(activity.getString(R.string.home_detalle_objeto, item.description, item.station))
                    .setPositiveButton(R.string.cerrar, null).show()
            }
            cards.addView(card)
        }
    }

    private fun saveFavorite() {
        val station = stations.getOrNull(spinner.selectedItemPosition) ?: return
        if (spinner.selectedItemPosition <= 0 || preferences.getString(favoriteKey, null) == station) return
        preferences.edit().putString(favoriteKey, station).apply()
        notice(R.string.home_estacion_guardada)
    }
    private fun showLineInfo() {
        MaterialAlertDialogBuilder(activity).setTitle(R.string.home_linea_uno)
            .setView(R.layout.linea1)
            .setPositiveButton(R.string.home_web_oficial) { _, _ ->
                activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(activity.getString(R.string.home_web_url))))
            }.setNegativeButton(R.string.cerrar, null).show()
    }
    private fun publicationPending(title: Int) {
        MaterialAlertDialogBuilder(activity).setTitle(title).setMessage(R.string.home_formulario_pendiente)
            .setPositiveButton(R.string.cerrar, null).show()
    }
    private fun focusSearch() {
        search.requestFocus()
        (activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(search, InputMethodManager.SHOW_IMPLICIT)
    }
    private fun bind(id: Int, action: () -> Unit) {
        activity.findViewById<View>(id).setOnClickListener { if (model.state.value?.busy != true) action() }
    }
    private fun notice(text: Int) {
        Snackbar.make(activity.findViewById(android.R.id.content), text, Snackbar.LENGTH_LONG).show()
    }
}
