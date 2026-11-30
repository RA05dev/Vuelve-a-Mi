package com.example.aplicacionesmoviles.ui

import android.graphics.Bitmap
import androidx.lifecycle.*
import com.example.aplicacionesmoviles.data.*
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class InboxState(
    val loading: Boolean = false,
    val moreLoading: Boolean = false,
    val items: List<Conversation> = emptyList(),
    val more: Boolean = false,
    val error: Boolean = false,
)

class InboxViewModel : ViewModel() {
    private val repo = MessagingRepository()
    private val reports = ReportsRepository()
    private val photos = PublicationThumbnails.shared
    private val detailCache = mutableMapOf<String, Pair<String, String>>() // publicationId -> (photoPath, type)
    private val mutable = MutableLiveData(InboxState())
    val state: LiveData<InboxState> = mutable
    private val current get() = mutable.value!!
    private var job: Job? = null
    private var generation = 0

    fun refresh() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val version = ++generation; job?.cancel()
        mutable.value = current.copy(loading = true, error = false)
        job = viewModelScope.launch {
            try {
                val rows = repo.inbox()
                if (version == generation && FirebaseAuth.getInstance().currentUser?.uid == uid)
                    mutable.value = InboxState(items = rows, more = rows.size == 30)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (version == generation) mutable.value = current.copy(loading = false, error = true) }
        }
    }

    fun more() {
        if (current.loading || current.moreLoading || !current.more) return
        val last = current.items.lastOrNull() ?: return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val version = generation
        mutable.value = current.copy(moreLoading = true, error = false)
        job = viewModelScope.launch {
            try {
                val rows = repo.inbox(last)
                if (version == generation && FirebaseAuth.getInstance().currentUser?.uid == uid)
                    mutable.value = current.copy(
                        items = (current.items + rows).distinctBy { it.id },
                        more = rows.size == 30,
                        moreLoading = false,
                    )
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (version == generation) mutable.value = current.copy(moreLoading = false, error = true) }
        }
    }

    fun cachedPublicationType(publicationId: String): String = detailCache[publicationId]?.second.orEmpty()

    suspend fun publicationMeta(publicationId: String): Pair<Bitmap?, String> {
        val cached = detailCache[publicationId] ?: runCatching {
            val detail = reports.detail(publicationId)
            detail.photoPath to detail.type
        }.getOrNull()?.also { detailCache[publicationId] = it } ?: return null to ""
        val bmp = runCatching { photos.get(cached.first) }.getOrNull()
        return bmp to cached.second
    }
}
