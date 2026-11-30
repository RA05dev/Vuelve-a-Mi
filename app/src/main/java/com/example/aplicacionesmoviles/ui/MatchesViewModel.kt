package com.example.aplicacionesmoviles.ui

import androidx.lifecycle.*
import com.example.aplicacionesmoviles.data.*
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class MatchesState(val loading: Boolean = false, val error: Boolean = false,
    val items: List<ReportItem> = emptyList(), val total: Long = 0)

/** On-demand suggestions; never changes publications or starts a conversation automatically. */
class MatchesViewModel : ViewModel() {
    private val repo = ReportsRepository()
    private val photos = PublicationThumbnails.shared
    private var source: ReportDetail? = null
    private var job: Job? = null
    private var generation = 0
    private val mutable = MutableLiveData(MatchesState())
    val state: LiveData<MatchesState> = mutable
    fun source(item: ReportDetail?) {
        val active = item?.takeIf { it.status == "ACTIVA" && it.author == FirebaseAuth.getInstance().currentUser?.uid }
        if (source == active) return
        source = active
        refresh()
    }
    fun refresh() {
        val version = ++generation
        job?.cancel()
        val item = source
        if (item == null) { mutable.value = MatchesState(); return }
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        mutable.value = MatchesState(loading = true)
        job = viewModelScope.launch {
            try {
                val page = repo.matches(item)
                if (version == generation && FirebaseAuth.getInstance().currentUser?.uid == uid)
                    mutable.value = MatchesState(items = page.items, total = page.total)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                if (version == generation && FirebaseAuth.getInstance().currentUser?.uid == uid)
                    mutable.value = MatchesState(error = true)
            }
        }
    }
    suspend fun thumbnail(path: String) = photos.get(path)
}
