package com.centraltv.launcher

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class FontesAdapter(
    private var fontes: List<Fonte>,
    private val onClick: (Fonte) -> Unit
) : RecyclerView.Adapter<FontesAdapter.FonteViewHolder>() {

    class FonteViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val nome: TextView = itemView.findViewById(R.id.fonteNome)
        val url: TextView = itemView.findViewById(R.id.fonteUrl)
        val status: TextView = itemView.findViewById(R.id.fonteStatus)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FonteViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_fonte, parent, false)
        return FonteViewHolder(view)
    }

    override fun onBindViewHolder(holder: FonteViewHolder, position: Int) {
        val fonte = fontes[position]
        holder.nome.text = fonte.nome
        holder.url.text = fonte.url
        if (fonte.ativa) {
            holder.status.visibility = View.VISIBLE
        } else {
            holder.status.visibility = View.GONE
        }
        holder.itemView.setOnClickListener { onClick(fonte) }
    }

    fun atualizar(novas: List<Fonte>) {
        fontes = novas
        notifyDataSetChanged()
    }

    override fun getItemCount() = fontes.size
}
