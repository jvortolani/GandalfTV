package com.centraltv.launcher

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.load

class MidiasAdapter(
    private val itens: List<Midia>,
    private val onClick: (Midia) -> Unit
) : RecyclerView.Adapter<MidiasAdapter.MidiaViewHolder>() {

    class MidiaViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val poster: ImageView = itemView.findViewById(R.id.midiaPoster)
        val titulo: TextView = itemView.findViewById(R.id.midiaTitle)
        val info: TextView = itemView.findViewById(R.id.midiaInfo)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MidiaViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_midia, parent, false)
        return MidiaViewHolder(view)
    }

    override fun onBindViewHolder(holder: MidiaViewHolder, position: Int) {
        val item = itens[position]
        holder.poster.load(item.capa) {
            placeholder(R.drawable.ic_movie)
            error(R.drawable.ic_movie)
            crossfade(false)
        }
        holder.titulo.text = item.titulo
        holder.info.text = when {
            item.tipo == TipoMidia.SERIE && item.episodios.isNotEmpty() ->
                holder.itemView.context.getString(
                    R.string.midia_episodios,
                    item.episodios.size
                )
            item.tipo == TipoMidia.SERIE -> item.categoria
            else -> item.categoria
        }
        holder.itemView.setOnFocusChangeListener { view, hasFocus ->
            view.animate()
                .scaleX(if (hasFocus) 1.04f else 1f)
                .scaleY(if (hasFocus) 1.04f else 1f)
                .setDuration(120)
                .start()
        }
        holder.itemView.setOnClickListener { onClick(item) }
    }

    override fun getItemCount() = itens.size
}
