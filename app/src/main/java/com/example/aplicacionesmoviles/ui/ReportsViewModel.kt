package com.example.aplicacionesmoviles.ui

import androidx.lifecycle.*
import com.example.aplicacionesmoviles.data.*
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class ReportsState(val scope: String = "COMUNIDAD", val status: String = "ACTIVA", val type: String = "TODOS", val loading: Boolean = false, val loadingMore: Boolean = false,
    val items: List<ReportItem> = emptyList(), val total: Long = 0, val error: Boolean = false, val moreError: Boolean = false)
class ReportsViewModel(private val saved: SavedStateHandle) : ViewModel() {
    private val repo = ReportsRepository()
    private val photos = PublicationThumbnails()
    private val mutable = MutableLiveData(ReportsState(scope = saved["reportsScope"] ?: "COMUNIDAD", status = saved["reportsStatus"] ?: "ACTIVA", type = saved["reportsType"] ?: "TODOS"))
    val state: LiveData<ReportsState> = mutable
    private val current get() = mutable.value!!
    private var job: Job? = null
    private var generation = 0
    init { refresh() }
    fun selectScope(scope: String) {
        if (scope !in listOf("COMUNIDAD","MIAS") || scope == current.scope) return
        // A new scope always opens its active publications; the type filter is preserved.
        saved["reportsScope"] = scope; saved["reportsStatus"] = "ACTIVA"
        mutable.value = current.copy(scope = scope, status = "ACTIVA"); refresh()
    }
    fun selectStatus(status: String) {
        if (status !in listOf("ACTIVA","RECUPERADA","RETIRADA") ||
            (status == "RETIRADA" && current.scope != "MIAS") || status == current.status) return
        saved["reportsStatus"] = status
        mutable.value = current.copy(status = status); refresh()
    }
    fun selectType(type: String) {
        if (type !in listOf("TODOS","PERDIDO","ENCONTRADO") || type == current.type) return
        saved["reportsType"] = type
        mutable.value = current.copy(type = type); refresh()
    }
    fun refresh() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val filters = current
        val version = ++generation
        job?.cancel()
        mutable.value = ReportsState(scope = filters.scope, status = filters.status, type = filters.type, loading = true)
        job = viewModelScope.launch {
            try {
                val page = repo.page(filters.scope,filters.status,filters.type)
                if (version == generation && FirebaseAuth.getInstance().currentUser?.uid == uid)
                    mutable.value = ReportsState(scope = filters.scope, status = filters.status, type = filters.type, items = page.items, total = page.total)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (version == generation) mutable.value = current.copy(loading = false, error = true) }
        }
    }
    fun more() {
        if (current.loading || current.loadingMore || current.items.size.toLong() >= current.total) return
        val last = current.items.lastOrNull() ?: return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val version = generation; val filters = current
        mutable.value = current.copy(loadingMore = true, moreError = false)
        job = viewModelScope.launch {
            try {
                val page = repo.page(filters.scope,filters.status,filters.type,last)
                if (version == generation && FirebaseAuth.getInstance().currentUser?.uid == uid) {
                    val items = (current.items + page.items).distinctBy { it.id }
                    mutable.value = current.copy(items = items, total = if (page.items.isEmpty()) items.size.toLong() else page.total, loadingMore = false)
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (version == generation) mutable.value = current.copy(loadingMore = false, moreError = true) }
        }
    }
    suspend fun thumbnail(path: String) = photos.get(path)
}
