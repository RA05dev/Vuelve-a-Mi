package com.example.aplicacionesmoviles.ui

import androidx.lifecycle.*
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.*
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.UUID

data class ChatState(val loading: Boolean = false,val refreshing: Boolean = false,val sending: Boolean = false,val olderLoading: Boolean = false,val moderating: Boolean = false,
    val conversation: Conversation? = null,val messages: List<InformativeMessage> = emptyList(),
    val more: Boolean = false,val error: Boolean = false,val notice: Int? = null,val draft: String = "")
class ChatViewModel(private val saved: SavedStateHandle) : ViewModel() {
    private val repo = MessagingRepository()
    private val mutable = MutableLiveData(ChatState(draft = saved["chatDraft"] ?: ""))
    val state: LiveData<ChatState> = mutable
    private val current get() = mutable.value!!
    private var polling: Job? = null
    private var visible = false
    private var soundReady = false
    private val incoming = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val incomingSound = incoming.asSharedFlow()
    private val busy get() = current.loading || current.refreshing || current.sending || current.olderLoading || current.moderating
    fun start() {
        if (polling?.isActive == true) return
        visible = true
        soundReady = false // First successful refresh establishes a silent baseline after entry/resume.
        polling = viewModelScope.launch { while (isActive) { refresh(); delay(8000) } }
    }
    fun stop() { visible = false; soundReady = false; polling?.cancel(); polling = null }
    fun retry() { if (!busy) { stop(); start() } }
    fun edit(text: String) {
        if (current.sending) return
        saved["chatDraft"] = text
        mutable.value = current.copy(draft = text)
    }
    fun block(value: Boolean) = moderate(value,null)
    fun report(reason: String) = moderate(null,reason)
    private fun moderate(block: Boolean?,reason: String?) {
        if (busy) { mutable.value = current.copy(notice = R.string.chat_action_error); return }
        val conversation = current.conversation ?: return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        mutable.value = current.copy(moderating = true)
        viewModelScope.launch {
            try {
                if (block != null) repo.block(conversation.id,block) else repo.report(conversation.id,reason ?: return@launch)
                if (FirebaseAuth.getInstance().currentUser?.uid != uid) return@launch
                val updated = if (block != null) conversation.copy(blocked = true,blockedByMe = block) else conversation
                mutable.value = current.copy(conversation = updated,notice = if (block != null) R.string.chat_block_saved else R.string.chat_report_saved)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.value = current.copy(notice = R.string.chat_action_error,error = true) }
            finally { mutable.value = current.copy(moderating = false) }
            refresh()
        }
    }
    fun noticeShown() { mutable.value = current.copy(notice = null) }
    private suspend fun refresh() {
        if (busy) return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val initial = current.conversation == null
        mutable.value = current.copy(loading = initial,refreshing = !initial,error = false)
        try {
            val id = saved.get<String>("conversationId") ?: repo.open(saved.get<String>("publicationId").orEmpty()).also { saved["conversationId"] = it }
            val conversation = repo.header(id)
            val rows = repo.messages(id,after = current.messages.lastOrNull())
            if (FirebaseAuth.getInstance().currentUser?.uid != uid) return
            val known = current.messages.mapTo(hashSetOf()) { it.id }
            val shouldSound = visible && soundReady && conversation.status == "ACTIVA" && !conversation.blocked &&
                rows.any { it.sender != uid && it.id !in known }
            soundReady = visible
            mutable.value = current.copy(conversation = conversation,
                messages = (current.messages + rows).distinctBy { it.id },more = if (current.messages.isEmpty()) rows.size == 50 else current.more,error = false)
            if (shouldSound) incoming.tryEmit(Unit)
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { mutable.value = current.copy(error = true) }
        finally { mutable.value = current.copy(loading = false,refreshing = false) }
    }
    fun older() {
        if (busy || !current.more) return
        val conversation = current.conversation ?: return
        val first = current.messages.firstOrNull() ?: return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        mutable.value = current.copy(olderLoading = true)
        viewModelScope.launch {
            try {
                val rows = repo.messages(conversation.id,before = first)
                if (FirebaseAuth.getInstance().currentUser?.uid == uid) mutable.value = current.copy(messages = (rows + current.messages).distinctBy { it.id },more = rows.size == 50)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.value = current.copy(notice = R.string.chat_load_error) }
            finally { mutable.value = current.copy(olderLoading = false) }
        }
    }
    fun send() {
        if (busy || current.error || current.conversation?.status != "ACTIVA" || current.conversation?.blocked == true) return
        val conversation = current.conversation ?: return
        val text = current.draft.trim()
        if (text.length !in 1..500) { mutable.value = current.copy(notice = R.string.chat_text_invalid); return }
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        // An uncertain network result retries the same UUID instead of creating duplicate messages.
        val messageId = if (saved.get<String>("pendingText") == text) saved.get<String>("pendingMessage") else null
        val id = messageId ?: UUID.randomUUID().toString().also { saved["pendingMessage"] = it; saved["pendingText"] = text }
        mutable.value = current.copy(sending = true,notice = null)
        viewModelScope.launch {
            try {
                repo.send(conversation.id,id,text)
                if (FirebaseAuth.getInstance().currentUser?.uid != uid) return@launch
                saved.remove<String>("pendingMessage"); saved.remove<String>("pendingText")
                saved["chatDraft"] = ""
                mutable.value = current.copy(draft = "",notice = R.string.chat_sent)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.value = current.copy(notice = R.string.chat_send_error,error = true) }
            finally { mutable.value = current.copy(sending = false) }
            refresh()
        }
    }
}
