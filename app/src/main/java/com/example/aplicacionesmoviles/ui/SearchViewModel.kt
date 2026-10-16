package com.example.aplicacionesmoviles.ui

import android.graphics.Bitmap
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplicacionesmoviles.data.*
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class SearchState(
    val filters: SearchFilters = SearchFilters(), val applied: SearchFilters = SearchFilters(),
    val catalogs: SearchCatalogs = SearchCatalogs(emptyList(), emptyList()), val catalogLoading: Boolean = false,
    val loading: Boolean = false, val loadingMore: Boolean = false, val mapLoading: Boolean = false,
    val items: List<SearchItem> = emptyList(), val total: Long = 0, val groups: List<SearchMapGroup> = emptyList(),
    val error: Boolean = false, val mapError: Boolean = false, val moreError: Boolean = false,
    val mapView: Boolean = false, val expanded: Boolean = true,
)

class SearchViewModel(private val saved: SavedStateHandle) : ViewModel() {
    private val repo = SearchRepository()
    private val photos = PublicationThumbnails()
    private val restored = SearchFilters(saved["text"] ?: saved["textoInicial"] ?: "", saved["category"] ?: "", saved["station"] ?: "", saved["type"] ?: "", saved["fromDate"] ?: "")
    private val mutable = MutableLiveData(SearchState(filters = restored, applied = restored, mapView = saved["mapView"] ?: false, expanded = saved["expanded"] ?: true))
    val state: LiveData<SearchState> = mutable
    private val current get() = mutable.value!!
    private var catalogJob: Job? = null
    private var queryJob: Job? = null
    private var mapJob: Job? = null
    private var moreJob: Job? = null
    private var generation = 0
    init { loadCatalogs() }

    fun edit(filters: SearchFilters) {
        saved["text"] = filters.text; saved["category"] = filters.category; saved["station"] = filters.station
        saved["type"] = filters.type; saved["fromDate"] = filters.fromDate
        mutable.value = current.copy(filters = filters)
    }
    fun setMap(value: Boolean) { saved["mapView"] = value; mutable.value = current.copy(mapView = value) }
    fun toggleAdvanced() { saved["expanded"] = !current.expanded; mutable.value = current.copy(expanded = !current.expanded) }
    fun clear() { edit(SearchFilters()); apply() }
    fun retry() { if (current.catalogs.stations.isEmpty()) loadCatalogs() else apply() }
    private fun loadCatalogs() {
        if (catalogJob?.isActive == true) return
        mutable.value = current.copy(catalogLoading = true, error = false)
        catalogJob = viewModelScope.launch {
            try {
                val catalogs = repo.catalogs()
                check(catalogs.categories.isNotEmpty() && catalogs.stations.isNotEmpty())
                val filters = current.filters.copy(
                    category = current.filters.category.takeIf { id -> catalogs.categories.any { it.id == id } }.orEmpty(),
                    station = current.filters.station.takeIf { id -> catalogs.stations.any { it.id == id } }.orEmpty(),
                    type = current.filters.type.takeIf { it == "PERDIDO" || it == "ENCONTRADO" }.orEmpty(),
                )
                mutable.value = current.copy(catalogs = catalogs, catalogLoading = false)
                edit(filters)
                apply()
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.value = current.copy(catalogLoading = false, error = true) }
        }
    }
    fun apply() = query(current.filters, true)
    fun refreshResults() = query(current.applied, false)
    private fun query(requested: SearchFilters, updateDraft: Boolean) {
        if (current.catalogLoading || current.catalogs.stations.isEmpty()) return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val filters = requested.copy(text = requested.text.trim())
        if (updateDraft) edit(filters)
        val version = ++generation
        queryJob?.cancel(); mapJob?.cancel(); moreJob?.cancel()
        mutable.value = current.copy(applied = filters, loading = true, mapLoading = true, loadingMore = false,
            items = emptyList(), total = 0, groups = emptyList(), error = false, mapError = false, moreError = false)
        fun valid() = version == generation && FirebaseAuth.getInstance().currentUser?.uid == uid
        queryJob = viewModelScope.launch {
            try {
                val page = repo.page(filters)
                if (valid()) mutable.value = current.copy(items = page.items, total = page.total, loading = false)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (valid()) mutable.value = current.copy(loading = false, error = true) }
        }
        mapJob = viewModelScope.launch {
            try {
                val groups = repo.map(filters)
                if (valid()) mutable.value = current.copy(groups = groups, mapLoading = false)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (valid()) mutable.value = current.copy(mapLoading = false, mapError = true) }
        }
    }
    fun loadMore() {
        if (current.loading || current.loadingMore || current.items.size.toLong() >= current.total) return
        val last = current.items.lastOrNull() ?: return
        val version = generation
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val filters = current.applied
        mutable.value = current.copy(loadingMore = true, moreError = false)
        moreJob = viewModelScope.launch {
            try {
                val page = repo.page(filters, last)
                if (version == generation && FirebaseAuth.getInstance().currentUser?.uid == uid) {
                    val combined = (current.items + page.items).distinctBy { it.id }
                    mutable.value = current.copy(items = combined, total = if (page.items.isEmpty()) combined.size.toLong() else page.total, loadingMore = false)
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (version == generation) mutable.value = current.copy(loadingMore = false, moreError = true) }
        }
    }
    suspend fun thumbnail(path: String): Bitmap? = photos.get(path)
}
