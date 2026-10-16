package com.example.aplicacionesmoviles.ui

import com.example.aplicacionesmoviles.R

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseExpandableListAdapter
import android.widget.ImageView
import android.widget.TextView

class AyudaAdapter(
    private val context: Context,
    private val grupos: List<String>,
    private val detalles: Map<String, String>
) : BaseExpandableListAdapter() {

    override fun getGroupCount(): Int = grupos.size

    override fun getChildrenCount(groupPosition: Int): Int = 1

    override fun getGroup(groupPosition: Int): Any = grupos[groupPosition]

    override fun getChild(groupPosition: Int, childPosition: Int): Any = detalles[grupos[groupPosition]] ?: ""

    override fun getGroupId(groupPosition: Int): Long = groupPosition.toLong()

    override fun getChildId(groupPosition: Int, childPosition: Int): Long = childPosition.toLong()

    override fun hasStableIds(): Boolean = true

    override fun getGroupView(groupPosition: Int, isExpanded: Boolean, convertView: View?, parent: ViewGroup?): View {
        val view = convertView ?: LayoutInflater.from(context).inflate(R.layout.item_ayuda_grupo, parent, false)
        val txtTitulo = view.findViewById<TextView>(R.id.txtGrupoTitulo)
        val imgIndicador = view.findViewById<ImageView>(R.id.imgGrupoIndicador)

        txtTitulo.text = getGroup(groupPosition) as String

        // Rotación básica del indicador estético según el estado del desplegable
        if (isExpanded) {
            imgIndicador.setImageResource(android.R.drawable.arrow_up_float)
        } else {
            imgIndicador.setImageResource(android.R.drawable.arrow_down_float)
        }

        return view
    }

    override fun getChildView(groupPosition: Int, childPosition: Int, isLastChild: Boolean, convertView: View?, parent: ViewGroup?): View {
        val view = convertView ?: LayoutInflater.from(context).inflate(R.layout.item_ayuda_hijo, parent, false)
        val txtContenido = view.findViewById<TextView>(R.id.txtHijoContenido)

        txtContenido.text = getChild(groupPosition, childPosition) as String
        return view
    }

    override fun isChildSelectable(groupPosition: Int, childPosition: Int): Boolean = false
}