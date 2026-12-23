package com.centraltv.launcher

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.load

class MidiasAdapter(
    itensIniciais: List<Midia> = emptyList(),
    private val onClick: (Midia) -> Unit
) : RecyclerView.Adapter<MidiasAdapter.MidiaViewHolder>() {

    private val itens = itensIniciais.toMutableList()

    class MidiaViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val poster: ImageView = itemView.findViewById(R.id.midiaPoster)
        val titulo: TextView = itemView.findViewById(R.id.midiaTitle)
        val info: TextView = itemView.findViewById(R.id.midiaInfo)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MidiaViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_midia, parent, false)
        val holder = MidiaViewHolder(view)
        view.setOnFocusChangeListener { itemView, hasFocus ->
            itemView.animate()
                .scaleX(if (hasFocus) 1.04f else 1f)
                .scaleY(if (hasFocus) 1.04f else 1f)
                .setDuration(120)
                .start()
        }
        view.setOnClickListener {
            val pos = holder.bindingAdapterPosition
            if (pos >= 0 && pos < itens.size) onClick(itens[pos])
        }
        return holder
    }

    override fun onBindViewHolder(holder: MidiaViewHolder, position: Int) {
        val item = itens[position]
        holder.poster.load(item.capa) {
            placeholder(R.drawable.ic_movie)
            error(R.drawable.ic_movie)
            crossfade(false)
        }
        holder.titulo.text = item.titulo
        val contexto = holder.itemView.context
        val tipo = contexto.getString(
            if (item.tipo == TipoMidia.SERIE) R.string.tipo_serie else R.string.tipo_filme
        )
        holder.info.text = if (item.tipo == TipoMidia.SERIE && item.episodios.isNotEmpty()) {
            contexto.getString(R.string.midia_info_episodios, tipo, item.episodios.size)
        } else {
            contexto.getString(R.string.midia_info_categoria, tipo, item.categoria)
        }
    }

    fun submitList(novos: List<Midia>) {
        itens.clear()
        itens.addAll(novos)
        notifyDataSetChanged()
    }

    override fun getItemCount() = itens.size
}
