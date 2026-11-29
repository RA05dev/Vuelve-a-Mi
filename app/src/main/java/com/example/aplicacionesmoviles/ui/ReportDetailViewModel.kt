package com.example.aplicacionesmoviles.ui

import android.graphics.Bitmap
import androidx.lifecycle.*
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.*
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

data class ReportDetailState(val loading: Boolean = false, val saving: Boolean = false,
    val item: ReportDetail? = null, val photo: Bitmap? = null, val authorName: String? = null,
    val error: Int? = null, val message: Int? = null, val changed: Boolean = false, val savingLabel: Int = R.string.detail_withdrawing)
class ReportDetailViewModel(private val saved: SavedStateHandle) : ViewModel() {
    private val repo = ReportsRepository()
    private val account = AccountRepository()
    private val photos = PublicationThumbnails(maxSize = 1600)
    private val id = saved.get<String>("publicationId").orEmpty()
    private val mutable = MutableLiveData(ReportDetailState(changed = saved["changed"] ?: false))
    val state: LiveData<ReportDetailState> = mutable
    private val current get() = mutable.value!!
    val ownsActive get() = ReportStateRules.canRecover(current.item,FirebaseAuth.getInstance().currentUser?.uid)
    init { load() }
    fun messageShown() { mutable.value = current.copy(message = null) }
    fun edited() { saved["changed"] = true; mutable.value = current.copy(changed = true); load() }
    fun load() {
        if (current.loading || current.saving) return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        mutable.value = current.copy(loading = true, item = null, photo = null, error = null)
        viewModelScope.launch {
            try {
                val item = repo.detail(id)
                if (FirebaseAuth.getInstance().currentUser?.uid != uid) return@launch
                val fallbackAuthor = if (item.author == uid) account.suggestedName.ifBlank { null } else null
                mutable.value = current.copy(loading = false, item = item, authorName = fallbackAuthor)
                if (item.author == uid) {
                    launch {
                        try {
                            val profileName = account.profile()?.name?.trim().orEmpty()
                            if (profileName.isNotEmpty() && current.item?.id == item.id && FirebaseAuth.getInstance().currentUser?.uid == uid) {
                                mutable.value = current.copy(authorName = profileName)
                            }
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) { /* Keep fallback author label. */ }
                    }
                }
                try {
                    val photo = photos.get(item.photoPath)
                    if (current.item?.revision == item.revision && FirebaseAuth.getInstance().currentUser?.uid == uid)
                        mutable.value = current.copy(photo = photo)
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { /* The XML image placeholder stays visible. */ }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                mutable.value = current.copy(loading = false, error = if (e is SupabaseException && e.status in listOf(401,403,404)) R.string.detail_unavailable else R.string.detail_error)
            }
        }
    }
    fun withdraw() = changeState(false)
    fun recover() = changeState(true)
    private fun changeState(recovery: Boolean) {
        val item = current.item ?: return
        if (!ownsActive || current.loading || current.saving) return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        mutable.value = current.copy(saving = true, message = null, savingLabel = if (recovery) R.string.recover_saving else R.string.detail_withdrawing)
        viewModelScope.launch {
            try {
                val updated = if (recovery) repo.recover(item) else {
                    repo.withdraw(item)
                    item.copy(status = "RETIRADA")
                }
                if (FirebaseAuth.getInstance().currentUser?.uid != uid) return@launch
                saved["changed"] = true
                mutable.value = current.copy(saving = false, changed = true, item = updated, message = if (recovery) R.string.recover_success else R.string.detail_withdraw_success)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                mutable.value = current.copy(saving = false, message = if (e is SupabaseException && e.status == 409) R.string.detail_conflict else R.string.detail_action_error)
            }
        }
    }
}
