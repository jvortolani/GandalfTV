package com.centraltv.launcher

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

data class PrefItem(
    val tituloRes: Int,
    val valor: () -> String,
    val onClick: () -> Unit
)

class PrefsAdapter(private val itens: List<PrefItem>) :
    RecyclerView.Adapter<PrefsAdapter.PrefViewHolder>() {

    class PrefViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val label: TextView = itemView.findViewById(R.id.prefLabel)
        val valor: TextView = itemView.findViewById(R.id.prefValue)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PrefViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_pref, parent, false)
        return PrefViewHolder(view)
    }

    override fun onBindViewHolder(holder: PrefViewHolder, position: Int) {
        val item = itens[position]
        holder.label.setText(item.tituloRes)
        holder.valor.text = item.valor()
        holder.itemView.setOnClickListener { item.onClick() }
    }

    override fun getItemCount() = itens.size
}
