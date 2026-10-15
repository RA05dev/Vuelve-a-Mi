package com.example.aplicacionesmoviles.ui

import android.graphics.Bitmap
import android.util.LruCache
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacionesmoviles.data.PublicationImageProcessor
import com.example.aplicacionesmoviles.data.PublicationRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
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
    private val images = object : LruCache<String, Bitmap>(8 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = (value.byteCount / 1024).coerceAtLeast(1)
    }
    private val downloads = Semaphore(3)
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
        generation++; job?.cancel(); job = null; images.evictAll(); mutable.value = PublicationsState()
    }
    suspend fun thumbnail(path: String): Bitmap? {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return null
        images.get(path)?.let { return it }
        return downloads.withPermit {
            val bytes = repo.photo(path)
            val bitmap = withContext(Dispatchers.Default) { PublicationImageProcessor.thumbnail(bytes) }
            if (uid == FirebaseAuth.getInstance().currentUser?.uid && bitmap != null) images.put(path, bitmap)
            bitmap
        }
    }
}
