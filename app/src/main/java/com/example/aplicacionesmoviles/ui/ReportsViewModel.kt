package com.example.aplicacionesmoviles.ui

import androidx.lifecycle.*
import com.example.aplicacionesmoviles.data.*
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class ReportsState(val tab: String = "TODOS", val loading: Boolean = false, val loadingMore: Boolean = false,
    val items: List<ReportItem> = emptyList(), val total: Long = 0, val error: Boolean = false, val moreError: Boolean = false)
class ReportsViewModel(private val saved: SavedStateHandle) : ViewModel() {
    private val repo = ReportsRepository()
    private val photos = PublicationThumbnails()
    private val mutable = MutableLiveData(ReportsState(tab = saved.get<String>("reportsTab") ?: "TODOS"))
    val state: LiveData<ReportsState> = mutable
    private val current get() = mutable.value!!
    private var job: Job? = null
    private var generation = 0
    init { refresh() }
    fun select(tab: String) {
        if (tab !in listOf("TODOS","PERDIDOS","ENCONTRADOS","MIAS","RETIRADOS","RECUPERADOS") || current.tab == tab) return
        saved["reportsTab"] = tab; mutable.value = current.copy(tab = tab); refresh()
    }
    fun refresh() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val tab = current.tab
        val version = ++generation
        job?.cancel()
        mutable.value = ReportsState(tab = tab, loading = tab != "RECUPERADOS")
        if (tab == "RECUPERADOS") return
        job = viewModelScope.launch {
            try {
                val page = repo.page(tab)
                if (version == generation && FirebaseAuth.getInstance().currentUser?.uid == uid)
                    mutable.value = ReportsState(tab = tab, items = page.items, total = page.total)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (version == generation) mutable.value = current.copy(loading = false, error = true) }
        }
    }
    fun more() {
        if (current.loading || current.loadingMore || current.items.size.toLong() >= current.total) return
        val last = current.items.lastOrNull() ?: return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val version = generation; val tab = current.tab
        mutable.value = current.copy(loadingMore = true, moreError = false)
        job = viewModelScope.launch {
            try {
                val page = repo.page(tab,last)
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
