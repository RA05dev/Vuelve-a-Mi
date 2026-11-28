package com.example.aplicacionesmoviles.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.ViewModelProvider
import com.example.aplicacionesmoviles.R
import com.example.aplicacionesmoviles.data.Conversation
import com.google.firebase.auth.FirebaseAuth

class MensajesActivity : BaseActivity() {
    private lateinit var model: InboxViewModel
    private var rendered: List<Conversation>? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (FirebaseAuth.getInstance().currentUser == null) { finish(); return }
        setContentView(R.layout.activity_mensajes)
        model = ViewModelProvider(this)[InboxViewModel::class.java]
        findViewById<View>(R.id.inboxRefresh).setOnClickListener { model.refresh() }
        findViewById<View>(R.id.inboxMore).setOnClickListener { model.more() }
        val swipeRefresh = findViewById<androidx.swiperefreshlayout.widget.SwipeRefreshLayout>(R.id.inboxSwipeRefresh)
        swipeRefresh.setOnRefreshListener { model.refresh() }
        model.state.observe(this) { state ->
            swipeRefresh.isRefreshing = state.loading || state.moreLoading
            val showInboxProgress = state.loading || state.moreLoading
            findViewById<View>(R.id.inboxProgress).apply {
                visibility = if (showInboxProgress) View.VISIBLE else View.GONE
                if (showInboxProgress) startShimmerPulse() else stopShimmerPulse()
            }
            findViewById<TextView>(R.id.inboxStatus).apply {
                text = when { state.loading -> getString(R.string.messages_loading); state.error -> getString(R.string.messages_error); state.items.isEmpty() -> getString(R.string.messages_empty); else -> "" }
            }
            findViewById<View>(R.id.inboxMore).apply { visibility = if (state.more) View.VISIBLE else View.GONE; isEnabled = !state.loading && !state.moreLoading }
            if (rendered != state.items) {
                rendered = state.items
                val container = findViewById<LinearLayout>(R.id.inboxItems); container.removeAllViews()
                for (item in state.items) {
                    val card = layoutInflater.inflate(R.layout.item_conversacion,container,false)
                    card.findViewById<TextView>(R.id.conversationTitle).text = item.title
                    val other = getString(if (item.author == FirebaseAuth.getInstance().currentUser?.uid) R.string.messages_consultant else R.string.messages_author)
                    card.findViewById<TextView>(R.id.conversationMeta).text = getString(R.string.messages_conversation_meta,other,if (item.blocked) getString(R.string.chat_blocked_short) else getString(reportStatusLabel(item.status)))
                    card.findViewById<TextView>(R.id.conversationLast).text = item.lastText.ifEmpty { getString(R.string.messages_new) }
                    card.findViewById<TextView>(R.id.conversationDate).text = messageTime(item.activity)
                    card.setOnClickListener { startActivity(Intent(this,ChatInformativoActivity::class.java).putExtra("conversationId",item.id)) }
                    container.addView(card)
                }
            }
        }
    }
    override fun onStart() { super.onStart(); if (::model.isInitialized) model.refresh() }
}
