package com.example.aplicacionesmoviles.ui

import android.graphics.Bitmap
import androidx.lifecycle.*
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.*
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class EditPublicationState(val loading: Boolean = false, val saving: Boolean = false, val loaded: Boolean = false,
    val categories: List<PublicationOption> = emptyList(), val stations: List<PublicationOption> = emptyList(),
    val mapStations: List<SearchStation> = emptyList(), val type: String = "",
    val date: String = "", val photo: Bitmap? = null, val message: Int? = null, val done: Boolean = false)
class EditPublicationViewModel(private val saved: SavedStateHandle) : ViewModel() {
    private val repo = ReportsRepository()
    private val catalogs = PublicationRepository()
    private val photos = PublicationThumbnails(maxSize = 1600)
    private val id = saved.get<String>("publicationId").orEmpty()
    private val mutable = MutableLiveData(EditPublicationState(date = saved["editDate"] ?: ""))
    val state: LiveData<EditPublicationState> = mutable
    private val current get() = mutable.value!!
    var title: String
        get() = saved["editTitle"] ?: ""
        set(value) { saved["editTitle"] = value }
    var description: String
        get() = saved["editDescription"] ?: ""
        set(value) { saved["editDescription"] = value }
    var category: String
        get() = saved["editCategory"] ?: ""
        set(value) { saved["editCategory"] = value }
    var station: String
        get() = saved["editStation"] ?: ""
        set(value) { saved["editStation"] = value }
    init { load() }
    fun messageShown() { mutable.value = current.copy(message = null) }
    fun date(value: String) { saved["editDate"] = value; mutable.value = current.copy(date = value) }
    fun load() {
        if (current.loading || current.saving || current.done) return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        mutable.value = current.copy(loading = true, loaded = false, message = null)
        viewModelScope.launch {
            try {
                val item = repo.detail(id)
                check(item.author == uid && item.status == "ACTIVA")
                val options = catalogs.catalogs()
                check(options.categories.isNotEmpty() && options.stations.isNotEmpty())
                if (FirebaseAuth.getInstance().currentUser?.uid != uid) return@launch
                // Keep the original revision across process recreation; do not silently rebase unsaved edits.
                if (!saved.contains("editRevision")) {
                    title = item.title; description = item.description; category = item.categoryId; station = item.stationId
                    saved["editRevision"] = item.revision; saved["editDate"] = item.date
                }
                mutable.value = current.copy(
                    loading = false, loaded = true,
                    categories = options.categories, stations = options.stations, mapStations = options.mapStations,
                    type = item.type, date = saved["editDate"] ?: item.date
                )
                try {
                    val image = photos.get(item.photoPath)
                    if (FirebaseAuth.getInstance().currentUser?.uid == uid) mutable.value = current.copy(photo = image)
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { /* Keep the original photo placeholder. */ }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.value = current.copy(loading = false, message = R.string.edit_report_load_error) }
        }
    }
    fun save() {
        if (current.loading || current.saving || !current.loaded || current.done) return
        val today = SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date())
        val invalid = when (PublicationEditRules.validate(title,description,category,station,
            current.categories.mapTo(mutableSetOf()) { it.id },current.stations.mapTo(mutableSetOf()) { it.id },current.date,today)) {
            EditValidationError.TITLE -> R.string.pub_error_title
            EditValidationError.DESCRIPTION -> R.string.pub_error_description
            EditValidationError.OPTIONS -> R.string.pub_error_options
            EditValidationError.DATE -> R.string.reports_date_invalid
            null -> null
        }
        if (invalid != null) { mutable.value = current.copy(message = invalid); return }
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val newTitle = title; val newDescription = description; val newCategory = category; val newStation = station; val newDate = current.date
        val revision = saved.get<String>("editRevision") ?: return
        mutable.value = current.copy(saving = true, message = null)
        viewModelScope.launch {
            try {
                repo.edit(id,revision,newTitle,newDescription,newCategory,newStation,newDate)
                if (FirebaseAuth.getInstance().currentUser?.uid == uid) mutable.value = current.copy(saving = false, done = true)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.value = current.copy(saving = false, message = if (e is SupabaseException && e.status == 409) R.string.edit_report_conflict else R.string.pub_error_save) }
        }
    }
}
