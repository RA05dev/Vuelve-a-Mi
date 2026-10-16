package com.example.aplicacionesmoviles.ui

import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.InformativeMessage
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth

class ChatInformativoActivity : BaseActivity() {
    private lateinit var model: ChatViewModel
    private var rendered: List<InformativeMessage> = emptyList()
    private var syncing = false
    private lateinit var incomingSound: ChatIncomingSound
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (FirebaseAuth.getInstance().currentUser == null) { finish(); return }
        setContentView(R.layout.activity_chat_informativo)
        model = ViewModelProvider(this)[ChatViewModel::class.java]
        incomingSound = ChatIncomingSound(this)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                model.incomingSound.collect { incomingSound.play() }
            }
        }
        val input = findViewById<EditText>(R.id.chatInput)
        input.doAfterTextChanged { if (!syncing) model.edit(it.toString()) }
        findViewById<View>(R.id.chatBlock).setOnClickListener {
            val ownBlock = model.state.value?.conversation?.blockedByMe ?: return@setOnClickListener
            MaterialAlertDialogBuilder(this).setTitle(if (ownBlock) R.string.chat_unblock else R.string.chat_block)
                .setMessage(if (ownBlock) R.string.chat_unblock_confirm else R.string.chat_block_confirm)
                .setPositiveButton(R.string.chat_confirm) { _, _ -> model.block(!ownBlock) }
                .setNegativeButton(R.string.reports_cancel,null).show()
        }
        findViewById<View>(R.id.chatReport).setOnClickListener {
            val dialog = MaterialAlertDialogBuilder(this).setTitle(R.string.chat_report)
                .setView(R.layout.dialog_reportar_conversacion)
                .setPositiveButton(R.string.chat_report) { chosen, _ ->
                    val group = (chosen as androidx.appcompat.app.AlertDialog).findViewById<RadioGroup>(R.id.chatReportReasons)
                    model.report(when (group?.checkedRadioButtonId) {
                        R.id.reasonPersonalData -> "DATOS_PERSONALES"
                        R.id.reasonSpam -> "ACOSO_SPAM"
                        R.id.reasonOther -> "OTRO"
                        else -> "ENTREGA_DIRECTA"
                    })
                }.setNegativeButton(R.string.reports_cancel,null).create()
            dialog.show()
        }
        findViewById<View>(R.id.chatBack).setOnClickListener { finish() }
        findViewById<View>(R.id.chatRefresh).setOnClickListener { model.retry() }
        findViewById<View>(R.id.chatOlder).setOnClickListener { model.older() }
        findViewById<View>(R.id.chatSend).setOnClickListener { model.send() }
        model.state.observe(this) { state ->
            syncing = true
            if (input.text.toString() != state.draft) { input.setText(state.draft); input.setSelection(input.length()) }
            syncing = false
            val busy = state.loading || state.refreshing || state.sending || state.olderLoading || state.moderating
            findViewById<View>(R.id.chatRefresh).isEnabled = !busy
            findViewById<View>(R.id.chatProgress).visibility = if (state.loading || state.sending || state.olderLoading || state.moderating) View.VISIBLE else View.GONE
            findViewById<TextView>(R.id.chatTitle).text = state.conversation?.title ?: getString(R.string.chat_title)
            val readOnly = state.conversation != null && (state.conversation.status != "ACTIVA" || state.conversation.blocked)
            findViewById<TextView>(R.id.chatStatus).text = when {
                state.loading -> getString(R.string.chat_loading)
                state.error -> getString(if (state.conversation == null) R.string.chat_unavailable else R.string.chat_load_error)
                state.conversation?.blocked == true -> getString(R.string.chat_blocked)
                readOnly -> getString(R.string.chat_readonly)
                else -> ""
            }
            findViewById<View>(R.id.chatComposer).visibility = if (state.conversation != null && !readOnly) View.VISIBLE else View.GONE
            findViewById<View>(R.id.chatEmpty).visibility = if (!state.loading && !state.error && state.messages.isEmpty()) View.VISIBLE else View.GONE
            findViewById<View>(R.id.chatOlder).apply { visibility = if (state.more) View.VISIBLE else View.GONE; isEnabled = !busy }
            input.isEnabled = !state.sending && !state.moderating && !readOnly
            findViewById<TextView>(R.id.chatCounter).text = getString(R.string.chat_counter,state.draft.length)
            findViewById<TextView>(R.id.chatBlock).apply {
                isEnabled = state.conversation != null && !busy
                setText(if (state.conversation?.blockedByMe == true) R.string.chat_unblock else R.string.chat_block)
            }
            findViewById<View>(R.id.chatReport).isEnabled = state.conversation != null && !busy
            findViewById<TextView>(R.id.chatSend).apply {
                isEnabled = !busy && !state.error && !readOnly && state.draft.trim().length in 1..500
                setText(if (state.sending) R.string.chat_sending else R.string.chat_send)
            }
            if (rendered != state.messages) renderMessages(state.messages,state.conversation?.author.orEmpty())
            state.notice?.let { model.noticeShown(); Snackbar.make(findViewById(android.R.id.content),it,Snackbar.LENGTH_LONG).show() }
        }
    }
    private fun renderMessages(items: List<InformativeMessage>,author: String) {
        val scroll = findViewById<ScrollView>(R.id.chatScroll)
        val container = findViewById<LinearLayout>(R.id.chatItems)
        val oldHeight = container.height; val oldY = scroll.scrollY
        val prepending = rendered.isNotEmpty() && items.firstOrNull()?.id != rendered.firstOrNull()?.id && items.lastOrNull()?.id == rendered.lastOrNull()?.id
        val atBottom = rendered.isEmpty() || oldHeight - oldY <= scroll.height + 100
        rendered = items; container.removeAllViews()
        for (item in items) {
            val mine = item.sender == FirebaseAuth.getInstance().currentUser?.uid
            val row = layoutInflater.inflate(if (mine) R.layout.item_mensaje_propio else R.layout.item_mensaje_recibido,container,false)
            val role = getString(if (mine) R.string.messages_you else if (item.sender == author) R.string.messages_author else R.string.messages_consultant)
            row.findViewById<TextView>(R.id.messageMeta).text = getString(R.string.chat_message_meta,role,messageTime(item.createdAt))
            row.findViewById<TextView>(R.id.messageBody).text = item.text
            container.addView(row)
        }
        scroll.post { if (prepending) scroll.scrollTo(0,oldY + container.height - oldHeight) else if (atBottom) scroll.fullScroll(View.FOCUS_DOWN) }
    }
    override fun onStart() { super.onStart(); if (::model.isInitialized) model.start() }
    override fun onPause() { if (::incomingSound.isInitialized) incomingSound.stop(); super.onPause() }
    override fun onStop() { if (::model.isInitialized) model.stop(); super.onStop() }
}
