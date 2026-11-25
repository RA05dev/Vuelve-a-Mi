package com.example.aplicacionesmoviles.ui

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.PublicationImageProcessor
import com.example.aplicacionesmoviles.data.PublicationInput
import com.example.aplicacionesmoviles.data.PublicationOption
import com.example.aplicacionesmoviles.data.PublicationRepository
import com.example.aplicacionesmoviles.data.SupabaseException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class PublicationFormState(
    val loading: Boolean = false, val saving: Boolean = false, val processingPhoto: Boolean = false,
    val categories: List<PublicationOption> = emptyList(), val stations: List<PublicationOption> = emptyList(),
    val photo: Bitmap? = null, val date: String = "", val message: Int? = null, val published: Boolean = false,
    val mapStations: List<com.example.aplicacionesmoviles.data.SearchStation> = emptyList(),
)

// Keep the SavedStateHandle-only constructor used by Android's ViewModelProvider.
class PublicationFormViewModel @JvmOverloads constructor(
    private val saved: SavedStateHandle,
    private val repo: PublicationRepository = PublicationRepository(),
    private val imageDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    val type: String = saved.get<String>("tipo")?.takeIf { it in listOf("PERDIDO", "ENCONTRADO") } ?: "PERDIDO"
    private val draftId = saved.get<String>("draftId") ?: UUID.randomUUID().toString().also { saved["draftId"] = it }
    private var jpeg: ByteArray? = null
    private val mutable = MutableLiveData(PublicationFormState(date = saved.get<String>("fecha") ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())))
    val state: LiveData<PublicationFormState> = mutable
    private val current get() = mutable.value!!
    val busy get() = current.loading || current.saving || current.processingPhoto
    var categoryId: String
        get() = saved["categoryId"] ?: ""
        set(value) { saved["categoryId"] = value }
    var stationId: String
        get() = saved["stationId"] ?: ""
        set(value) { saved["stationId"] = value }

    init { loadCatalogs() }
    fun messageShown() { mutable.value = current.copy(message = null) }
    fun setDate(date: String) { saved["fecha"] = date; mutable.value = current.copy(date = date) }

    fun loadCatalogs() {
        if (busy) return
        mutable.value = current.copy(loading = true, message = null)
        viewModelScope.launch {
            try {
                val catalogs = repo.catalogs()
                if (catalogs.categories.isEmpty() || catalogs.stations.isEmpty()) {
                    mutable.value = current.copy(message = R.string.pub_empty_catalogs)
                    return@launch
                }
                mutable.value = current.copy(categories = catalogs.categories, stations = catalogs.stations, mapStations = catalogs.mapStations)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.value = current.copy(message = failure(e)) }
            finally { mutable.value = current.copy(loading = false) }
        }
    }
    fun selectPhoto(resolver: ContentResolver, uri: Uri) {
        if (busy || current.published) return
        mutable.value = current.copy(processingPhoto = true, message = null)
        viewModelScope.launch {
            try {
                val bytes = PublicationImageProcessor.jpeg(resolver, uri)
                val preview = withContext(imageDispatcher) { PublicationImageProcessor.thumbnail(bytes) }
                check(preview != null)
                jpeg = bytes
                mutable.value = current.copy(photo = preview)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.value = current.copy(message = R.string.pub_photo_retry) }
            finally { mutable.value = current.copy(processingPhoto = false) }
        }
    }
    fun publish(title: String, description: String, accepted: Boolean) {
        if (busy || current.published) return
        val photo = jpeg
        val invalid = when {
            title.trim().length !in 3..100 -> R.string.pub_error_title
            description.trim().length !in 10..1500 -> R.string.pub_error_description
            current.categories.none { it.id == categoryId } || current.stations.none { it.id == stationId } -> R.string.pub_error_options
            photo == null -> R.string.pub_error_photo
            !accepted -> R.string.pub_error_protocol
            else -> null
        }
        if (invalid != null) { mutable.value = current.copy(message = invalid); return }
        val input = PublicationInput(draftId, type, title.trim(), description.trim(), categoryId, stationId.toInt(), current.date)
        mutable.value = current.copy(saving = true, message = null)
        viewModelScope.launch {
            try {
                repo.publish(input, photo!!)
                mutable.value = current.copy(published = true)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.value = current.copy(message = failure(e)) }
            finally { mutable.value = current.copy(saving = false) }
        }
    }
    private fun failure(e: Exception) = when {
        e is SupabaseException && e.status in listOf(401, 403) -> R.string.pub_error_access
        e is SupabaseException && e.status == 404 -> R.string.pub_error_setup
        e is java.io.IOException -> R.string.pub_error_connection
        else -> R.string.pub_error_save
    }
}
