package com.example.aplicacionesmoviles.ui

import android.graphics.Bitmap
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacionesmoviles.data.PublicationThumbnails
import com.example.aplicacionesmoviles.data.PublicationRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class PublicationsState(val loading: Boolean = false, val items: List<HomePublication> = emptyList(), val error: Boolean = false)
class PublicationsViewModel : ViewModel() {
    private val repo = PublicationRepository()
    private val mutable = MutableLiveData(PublicationsState())
    val state: LiveData<PublicationsState> = mutable
    private var job: Job? = null
    private var generation = 0
    private val photos = PublicationThumbnails.shared
    fun refresh() {
        if (job?.isActive == true) return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val run = generation
        mutable.value = mutable.value!!.copy(loading = true, error = false)
        job = viewModelScope.launch {
            try {
                val rows = repo.recent()
                val date = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
                val items = rows.map { HomePublication(it.id, it.title, it.description, it.station,
                    HomePublication.Type.valueOf(it.type), date.parse(it.createdAt.take(19))?.time ?: 0L, it.photoPath) }
                if (run == generation && FirebaseAuth.getInstance().currentUser?.uid == uid) mutable.value = PublicationsState(items = items)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (run == generation) mutable.value = mutable.value!!.copy(loading = false, error = true) }
        }
    }
    fun reset() {
        generation++; job?.cancel(); job = null; photos.clear(); mutable.value = PublicationsState()
    }
    suspend fun thumbnail(path: String): Bitmap? = photos.get(path)
}
