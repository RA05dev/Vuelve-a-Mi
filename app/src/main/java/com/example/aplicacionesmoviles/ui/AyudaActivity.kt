package com.example.aplicacionesmoviles.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ExpandableListView
import androidx.appcompat.app.AppCompatActivity
import com.example.aplicacionesmoviles.R
import com.google.android.material.snackbar.Snackbar

/** Offline help content is kept in XML, based on the original project's accordion. */
class AyudaActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ayuda)
        findViewById<View>(R.id.helpBack).setOnClickListener { finish() }
        val list = findViewById<ExpandableListView>(R.id.elvAyuda)
        val header = layoutInflater.inflate(R.layout.header_ayuda,list,false)
        list.addHeaderView(header,null,false)
        header.findViewById<View>(R.id.helpOfficialWeb).setOnClickListener {
            try { startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(getString(R.string.home_web_url)))) }
            catch (_: ActivityNotFoundException) { Snackbar.make(findViewById(android.R.id.content),R.string.help_web_unavailable,Snackbar.LENGTH_LONG).show() }
        }
        val titles = resources.getStringArray(R.array.help_section_titles).toList()
        val bodies = resources.getStringArray(R.array.help_section_bodies).toList()
        list.setAdapter(AyudaAdapter(this,titles,titles.zip(bodies).toMap()))
        val expanded = savedInstanceState?.getIntArray("helpExpanded") ?: intArrayOf()
        for (group in expanded) if (group in titles.indices) list.expandGroup(group)
    }
    override fun onSaveInstanceState(outState: Bundle) {
        val list = findViewById<ExpandableListView>(R.id.elvAyuda)
        val count = resources.getStringArray(R.array.help_section_titles).size
        outState.putIntArray("helpExpanded",(0 until count).filter { list.isGroupExpanded(it) }.toIntArray())
        super.onSaveInstanceState(outState)
    }
}
