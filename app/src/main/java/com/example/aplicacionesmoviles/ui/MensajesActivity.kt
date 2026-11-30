package com.example.aplicacionesmoviles.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.Conversation
import com.google.android.material.chip.ChipGroup
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Locale

class MensajesActivity : BaseActivity() {
    private lateinit var model: InboxViewModel
    private var latestState: InboxState = InboxState()
    private var searchQuery: String = ""
    private var onlyActive: Boolean = false
    private var renderedKey: Triple<List<Conversation>, String, Boolean>? = null
    private val imageJobs = mutableListOf<Job>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (FirebaseAuth.getInstance().currentUser == null) { finish(); return }
        setContentView(R.layout.activity_mensajes)
        model = ViewModelProvider(this)[InboxViewModel::class.java]

        findViewById<View>(R.id.inboxBack).setOnClickListener { finish() }
        findViewById<View>(R.id.inboxRefresh).setOnClickListener { model.refresh() }
        findViewById<View>(R.id.inboxMore).setOnClickListener { model.more() }
        val swipeRefresh = findViewById<androidx.swiperefreshlayout.widget.SwipeRefreshLayout>(R.id.inboxSwipeRefresh)
        swipeRefresh.setOnRefreshListener { model.refresh() }

        val searchInput = findViewById<EditText>(R.id.inboxSearch)
        val clearSearch = findViewById<View>(R.id.inboxClearSearch)
        searchInput.doAfterTextChanged { editable ->
            searchQuery = editable?.toString().orEmpty()
            clearSearch.visibility = if (searchQuery.isNotEmpty()) View.VISIBLE else View.INVISIBLE
            renderInbox(latestState)
        }
        clearSearch.setOnClickListener { searchInput.setText("") }

        findViewById<ChipGroup>(R.id.inboxFilters).setOnCheckedStateChangeListener { _, ids ->
            onlyActive = ids.firstOrNull() == R.id.inboxFilterActive
            renderInbox(latestState)
        }

        model.state.observe(this) { state ->
            latestState = state
            renderInbox(state)
        }
    }

    private fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("""\p{InCombiningDiacriticalMarks}+"""), "")

    private fun renderInbox(state: InboxState) {
        val swipeRefresh = findViewById<androidx.swiperefreshlayout.widget.SwipeRefreshLayout>(R.id.inboxSwipeRefresh)
        swipeRefresh.isRefreshing = state.loading || state.moreLoading
        val showInboxProgress = state.loading || state.moreLoading
        findViewById<View>(R.id.inboxProgress).apply {
            visibility = if (showInboxProgress) View.VISIBLE else View.GONE
            if (showInboxProgress) startShimmerPulse() else stopShimmerPulse()
        }

        val currentUid = FirebaseAuth.getInstance().currentUser?.uid
        val needle = normalize(searchQuery.trim())
        val filtered = state.items.filter { item ->
            val matchesFilter = !onlyActive || (item.status == "ACTIVA" && !item.blocked)
            if (!matchesFilter) return@filter false
            if (needle.isEmpty()) return@filter true
            val participant = conversationParticipantLabel(this, item, currentUid)
            val resolvedType = item.type.ifEmpty { model.cachedPublicationType(item.publicationId) }
            val typeLabel = when (resolvedType) {
                "PERDIDO" -> getString(R.string.search_lost)
                "ENCONTRADO" -> getString(R.string.search_found)
                else -> ""
            }
            val statusLabel = when {
                item.blocked -> getString(R.string.chat_blocked_short)
                item.status == "RECUPERADA" -> getString(R.string.reports_recovered_short)
                else -> getString(reportStatusLabel(item.status))
            }
            normalize(item.title).contains(needle) ||
                normalize(participant).contains(needle) ||
                normalize(item.lastText).contains(needle) ||
                normalize(typeLabel).contains(needle) ||
                normalize(statusLabel).contains(needle)
        }

        val statusText = when {
            state.loading && state.items.isEmpty() -> getString(R.string.messages_loading)
            state.error -> getString(R.string.messages_error)
            state.items.isEmpty() -> getString(R.string.messages_empty)
            filtered.isEmpty() -> getString(R.string.messages_filter_empty)
            else -> ""
        }
        findViewById<TextView>(R.id.inboxStatus).apply {
            text = statusText
            visibility = if (statusText.isNotEmpty()) View.VISIBLE else View.GONE
        }
        findViewById<View>(R.id.inboxMore).apply {
            visibility = if (state.more) View.VISIBLE else View.GONE
            isEnabled = !state.loading && !state.moreLoading
        }

        val key = Triple(filtered, needle, onlyActive)
        if (renderedKey == key) return
        renderedKey = key
        imageJobs.forEach { it.cancel() }
        imageJobs.clear()

        val container = findViewById<LinearLayout>(R.id.inboxItems)
        container.removeAllViews()
        for (item in filtered) {
            val card = layoutInflater.inflate(R.layout.item_conversacion, container, false)
            card.findViewById<TextView>(R.id.conversationTitle).text = item.title
            card.findViewById<TextView>(R.id.conversationDate).text = messageShortDate(item.activity)
            card.findViewById<TextView>(R.id.conversationMeta).text = conversationParticipantLabel(this, item, currentUid)
            card.findViewById<TextView>(R.id.conversationLast).text = item.lastText.ifEmpty { getString(R.string.messages_new) }

            val statusView = card.findViewById<TextView>(R.id.conversationStatus)
            when {
                item.blocked -> {
                    statusView.setText(R.string.chat_blocked_short)
                    statusView.setBackgroundResource(R.drawable.bg_badge_lost_soft)
                    statusView.setTextColor(ContextCompat.getColor(this, R.color.app_error_text))
                }
                item.status == "ACTIVA" -> {
                    statusView.setText(R.string.reports_active)
                    statusView.setBackgroundResource(R.drawable.bg_badge_found_soft)
                    statusView.setTextColor(ContextCompat.getColor(this, R.color.app_accent_text))
                }
                item.status == "RETIRADA" -> {
                    statusView.setText(R.string.reports_withdrawn)
                    statusView.setBackgroundResource(R.drawable.bg_badge_warning_soft)
                    statusView.setTextColor(ContextCompat.getColor(this, R.color.app_warning_text))
                }
                else -> {
                    statusView.text = if (item.status == "RECUPERADA") getString(R.string.reports_recovered_short) else getString(reportStatusLabel(item.status))
                    statusView.setBackgroundResource(R.drawable.bg_badge_status_soft)
                    statusView.setTextColor(ContextCompat.getColor(this, R.color.app_text_secondary))
                }
            }

            val typeView = card.findViewById<TextView>(R.id.conversationType)
            val initialType = item.type.ifEmpty { model.cachedPublicationType(item.publicationId) }
            applyTypeBadge(typeView, initialType)

            val thumb = card.findViewById<ImageView>(R.id.conversationThumb)
            imageJobs += lifecycleScope.launch {
                try {
                    val (bmp, fetchedType) = model.publicationMeta(item.publicationId)
                    bmp?.let { thumb.setImageBitmap(it) }
                    if (initialType.isEmpty() && fetchedType.isNotEmpty()) {
                        applyTypeBadge(typeView, fetchedType)
                    }
                }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { /* Retain XML placeholder. */ }
            }

            card.setOnClickListener {
                startActivity(Intent(this, ChatInformativoActivity::class.java).putExtra("conversationId", item.id))
            }
            container.addView(card)
        }
    }

    private fun applyTypeBadge(view: TextView, type: String) {
        when (type) {
            "PERDIDO" -> {
                view.visibility = View.VISIBLE
                view.setText(R.string.search_lost)
                view.setBackgroundResource(R.drawable.bg_badge_lost_soft)
                view.setTextColor(ContextCompat.getColor(this, R.color.app_error_text))
            }
            "ENCONTRADO" -> {
                view.visibility = View.VISIBLE
                view.setText(R.string.search_found)
                view.setBackgroundResource(R.drawable.bg_badge_info_soft)
                view.setTextColor(ContextCompat.getColor(this, R.color.app_info_text))
            }
            else -> view.visibility = View.GONE
        }
    }

    override fun onStart() {
        super.onStart()
        if (::model.isInitialized) model.refresh()
    }

    override fun onDestroy() {
        imageJobs.forEach { it.cancel() }
        super.onDestroy()
    }
}
