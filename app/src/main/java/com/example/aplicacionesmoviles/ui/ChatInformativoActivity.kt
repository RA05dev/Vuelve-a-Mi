package com.example.aplicacionesmoviles.ui

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.InformativeMessage
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class ChatInformativoActivity : BaseActivity() {
    private lateinit var model: ChatViewModel
    private var rendered: List<InformativeMessage> = emptyList()
    private var syncing = false
    private lateinit var incomingSound: ChatIncomingSound
    private var actionsPopup: PopupWindow? = null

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

        findViewById<View>(R.id.chatBack).setOnClickListener { finish() }
        findViewById<View>(R.id.chatMenu).setOnClickListener { anchor -> showActionsMenu(anchor) }
        findViewById<View>(R.id.chatPublicationCard).setOnClickListener { openPublicationDetail() }
        findViewById<View>(R.id.chatViewProtocol).setOnClickListener { showProtocolDialog() }

        val input = findViewById<EditText>(R.id.chatInput)
        input.doAfterTextChanged { if (!syncing) model.edit(it.toString()) }
        findViewById<View>(R.id.chatOlder).setOnClickListener { model.older() }
        findViewById<View>(R.id.chatSend).setOnClickListener { model.send() }

        model.state.observe(this) { state ->
            syncing = true
            if (input.text.toString() != state.draft) {
                input.setText(state.draft)
                input.setSelection(input.length())
            }
            syncing = false

            val busy = state.loading || state.refreshing || state.sending || state.olderLoading || state.moderating
            val currentUid = FirebaseAuth.getInstance().currentUser?.uid
            val conversation = state.conversation

            findViewById<View>(R.id.chatProgress).visibility =
                if (state.loading || state.sending || state.olderLoading || state.moderating) View.VISIBLE else View.GONE

            findViewById<ImageView>(R.id.chatThumb).apply {
                if (state.thumbnail != null) setImageBitmap(state.thumbnail) else setImageResource(R.drawable.min_logo)
            }
            findViewById<TextView>(R.id.chatTitle).text = conversation?.title ?: getString(R.string.chat_title)
            findViewById<TextView>(R.id.chatSubtitle).apply {
                if (conversation != null) {
                    visibility = View.VISIBLE
                    text = getString(
                        R.string.messages_conversation_with,
                        conversationParticipantLabel(this@ChatInformativoActivity, conversation, currentUid),
                    )
                } else {
                    visibility = View.GONE
                }
            }

            val pubCard = findViewById<com.google.android.material.card.MaterialCardView>(R.id.chatPublicationCard)
            if (conversation != null) {
                pubCard.visibility = View.VISIBLE
                val detail = state.publication
                val typeBadge = findViewById<TextView>(R.id.chatPubTypeBadge)
                val typeStation = findViewById<TextView>(R.id.chatPubTypeStation)
                val pubDate = findViewById<TextView>(R.id.chatPubDate)
                val iconContainer = findViewById<View>(R.id.chatPubIconContainer)
                val typeIcon = findViewById<ImageView>(R.id.imgChatPubType)
                if (detail != null) {
                    val isLost = detail.type == "PERDIDO"
                    val accentColor = ContextCompat.getColor(this, if (isLost) R.color.app_error_text else R.color.app_info_text)
                    val containerColor = ContextCompat.getColor(this, if (isLost) R.color.app_lost_container else R.color.app_found_container)
                    typeBadge.apply {
                        visibility = View.VISIBLE
                        setText(if (isLost) R.string.search_lost else R.string.search_found)
                        setBackgroundResource(if (isLost) R.drawable.bg_badge_lost_soft else R.drawable.bg_badge_info_soft)
                        setTextColor(accentColor)
                    }
                    typeStation.text = detail.station
                    pubDate.visibility = View.VISIBLE
                    pubDate.text = reportDate(detail.date)
                    iconContainer.backgroundTintList = ColorStateList.valueOf(containerColor)
                    typeIcon.setImageResource(if (isLost) R.drawable.ic_chip_lost else R.drawable.ic_chip_found)
                    typeIcon.imageTintList = ColorStateList.valueOf(accentColor)
                    pubCard.strokeColor = accentColor
                } else {
                    typeBadge.visibility = View.GONE
                    typeStation.text = conversation.title
                    pubDate.visibility = View.GONE
                    iconContainer.backgroundTintList = null
                    typeIcon.setImageResource(R.drawable.ic_filter_type)
                    typeIcon.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.app_accent_text))
                    pubCard.strokeColor = ContextCompat.getColor(this, R.color.app_outline)
                }
            } else {
                pubCard.visibility = View.GONE
            }

            val readOnly = conversation != null && (conversation.status != "ACTIVA" || conversation.blocked)
            val statusText = when {
                state.loading -> getString(R.string.chat_loading)
                state.error -> getString(if (conversation == null) R.string.chat_unavailable else R.string.chat_load_error)
                conversation?.blocked == true -> getString(R.string.chat_blocked)
                readOnly -> getString(R.string.chat_readonly)
                else -> ""
            }
            findViewById<TextView>(R.id.chatStatus).apply {
                text = statusText
                visibility = if (statusText.isNotEmpty()) View.VISIBLE else View.GONE
            }

            findViewById<View>(R.id.chatComposer).visibility = if (conversation != null && !readOnly) View.VISIBLE else View.GONE
            findViewById<View>(R.id.chatEmpty).visibility = if (!state.loading && !state.error && state.messages.isEmpty()) View.VISIBLE else View.GONE
            findViewById<View>(R.id.chatOlder).apply {
                visibility = if (state.more) View.VISIBLE else View.GONE
                isEnabled = !busy
            }
            input.isEnabled = !state.sending && !state.moderating && !readOnly
            findViewById<TextView>(R.id.chatCounter).text = getString(R.string.chat_counter, state.draft.length)

            findViewById<View>(R.id.chatSend).apply {
                val canSend = !busy && !state.error && !readOnly && state.draft.trim().length in 1..500
                isEnabled = canSend
                alpha = if (canSend) 1f else 0.55f
            }

            if (rendered != state.messages) renderMessages(state.messages)
            state.notice?.let {
                model.noticeShown()
                Snackbar.make(findViewById(android.R.id.content), it, Snackbar.LENGTH_LONG).show()
            }
        }
    }

    private fun hideKeyboard() {
        val input = findViewById<View>(R.id.chatInput)
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(input.windowToken, 0)
    }

    private fun showActionsMenu(anchor: View) {
        val state = model.state.value ?: return
        hideKeyboard()
        actionsPopup?.dismiss()
        val actionBusy = state.loading || state.sending || state.olderLoading || state.moderating
        val conversation = state.conversation

        val content = layoutInflater.inflate(R.layout.dialog_chat_actions, null)
        val density = resources.displayMetrics.density
        val popup = PopupWindow(
            content,
            (256 * density).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true,
        ).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
            elevation = 10 * density
        }

        fun runAfterDismiss(action: () -> Unit) {
            popup.dismiss()
            anchor.post { if (!isFinishing && !isDestroyed) action() }
        }

        content.findViewById<View>(R.id.sheetViewPublication).apply {
            val enabled = conversation != null
            isEnabled = enabled
            alpha = if (enabled) 1f else 0.45f
            setOnClickListener { runAfterDismiss { openPublicationDetail() } }
        }
        content.findViewById<View>(R.id.sheetRefreshMessages).apply {
            val enabled = !actionBusy
            isEnabled = enabled
            alpha = if (enabled) 1f else 0.45f
            setOnClickListener { runAfterDismiss { model.retry() } }
        }
        content.findViewById<TextView>(R.id.sheetBlockLabel).setText(
            if (conversation?.blockedByMe == true) R.string.chat_unblock else R.string.chat_block_action
        )
        content.findViewById<View>(R.id.sheetBlockConversation).apply {
            val enabled = conversation != null && !actionBusy
            isEnabled = enabled
            alpha = if (enabled) 1f else 0.45f
            setOnClickListener { runAfterDismiss { showBlockDialog() } }
        }
        content.findViewById<View>(R.id.sheetReportConversation).apply {
            val enabled = conversation != null && !actionBusy
            isEnabled = enabled
            alpha = if (enabled) 1f else 0.45f
            setOnClickListener { runAfterDismiss { showReportDialog() } }
        }

        popup.setOnDismissListener { if (actionsPopup === popup) actionsPopup = null }
        actionsPopup = popup
        val xOffset = anchor.width - (256 * density).toInt()
        popup.showAsDropDown(anchor, xOffset, 0)
    }

    private fun openPublicationDetail() {
        val publicationId = model.state.value?.conversation?.publicationId ?: return
        startActivity(Intent(this, ReporteDetalleActivity::class.java).putExtra("publicationId", publicationId))
    }

    private fun showProtocolDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.chat_protocol_title)
            .setMessage(R.string.detail_safety)
            .setPositiveButton(R.string.chat_protocol_open_help) { _, _ ->
                startActivity(Intent(this, AyudaActivity::class.java))
            }
            .setNegativeButton(R.string.cerrar, null)
            .show()
    }

    private fun showBlockDialog() {
        val ownBlock = model.state.value?.conversation?.blockedByMe ?: return
        val dialogTheme = if (ownBlock) {
            R.style.ThemeOverlay_VuelveAMi_MaterialAlertDialog
        } else {
            R.style.ThemeOverlay_VuelveAMi_MaterialAlertDialog_Danger
        }
        MaterialAlertDialogBuilder(this, dialogTheme)
            .setTitle(if (ownBlock) R.string.chat_unblock else R.string.chat_block)
            .setMessage(if (ownBlock) R.string.chat_unblock_confirm else R.string.chat_block_confirm)
            .setPositiveButton(R.string.chat_confirm) { _, _ -> model.block(!ownBlock) }
            .setNegativeButton(R.string.reports_cancel, null)
            .show()
    }

    private fun showReportDialog() {
        val dialog = MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_VuelveAMi_MaterialAlertDialog_Danger)
            .setTitle(R.string.chat_report)
            .setView(R.layout.dialog_reportar_conversacion)
            .setPositiveButton(R.string.chat_report) { chosen, _ ->
                val group = (chosen as androidx.appcompat.app.AlertDialog).findViewById<RadioGroup>(R.id.chatReportReasons)
                model.report(when (group?.checkedRadioButtonId) {
                    R.id.reasonPersonalData -> "DATOS_PERSONALES"
                    R.id.reasonSpam -> "ACOSO_SPAM"
                    R.id.reasonOther -> "OTRO"
                    else -> "ENTREGA_DIRECTA"
                })
            }
            .setNegativeButton(R.string.reports_cancel, null)
            .create()
        dialog.show()
    }

    private fun renderMessages(items: List<InformativeMessage>) {
        val scroll = findViewById<ScrollView>(R.id.chatScroll)
        val container = findViewById<LinearLayout>(R.id.chatItems)
        val oldHeight = container.height
        val oldY = scroll.scrollY
        val prepending = rendered.isNotEmpty() && items.firstOrNull()?.id != rendered.firstOrNull()?.id && items.lastOrNull()?.id == rendered.lastOrNull()?.id
        val atBottom = rendered.isEmpty() || oldHeight - oldY <= scroll.height + 100
        rendered = items
        container.removeAllViews()

        val uid = FirebaseAuth.getInstance().currentUser?.uid
        val density = resources.displayMetrics.density
        var lastDay = ""
        for (item in items) {
            val dayKey = messageDayKey(item.createdAt)
            if (dayKey.isNotEmpty() && dayKey != lastDay) {
                lastDay = dayKey
                val label = messageDayLabel(item.createdAt)
                if (label.isNotEmpty()) {
                    val pill = TextView(this).apply {
                        text = label
                        setTextColor(ContextCompat.getColor(context, R.color.app_text_secondary))
                        textSize = 11.5f
                        setBackgroundResource(R.drawable.bg_badge_status_soft)
                        setPadding((12 * density).toInt(), (4 * density).toInt(), (12 * density).toInt(), (4 * density).toInt())
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                        ).apply {
                            gravity = Gravity.CENTER_HORIZONTAL
                            topMargin = (8 * density).toInt()
                            bottomMargin = (6 * density).toInt()
                        }
                    }
                    container.addView(pill)
                }
            }
            val mine = item.sender == uid
            val row = layoutInflater.inflate(if (mine) R.layout.item_mensaje_propio else R.layout.item_mensaje_recibido, container, false)
            row.findViewById<TextView>(R.id.messageMeta).text = messageClockTime(item.createdAt)
            row.findViewById<TextView>(R.id.messageBody).text = item.text
            container.addView(row)
        }
        scroll.post {
            if (prepending) scroll.scrollTo(0, oldY + container.height - oldHeight)
            else if (atBottom) scroll.fullScroll(View.FOCUS_DOWN)
        }
    }

    override fun onStart() { super.onStart(); if (::model.isInitialized) model.start() }
    override fun onPause() { if (::incomingSound.isInitialized) incomingSound.stop(); super.onPause() }
    override fun onStop() { actionsPopup?.dismiss(); actionsPopup = null; if (::model.isInitialized) model.stop(); super.onStop() }
}
