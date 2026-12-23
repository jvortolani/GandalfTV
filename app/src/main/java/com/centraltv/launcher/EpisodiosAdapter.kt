package com.centraltv.launcher

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.load

class EpisodiosAdapter(
    private val serie: Midia,
    private val onClick: (Episodio) -> Unit
) : RecyclerView.Adapter<EpisodiosAdapter.EpisodioViewHolder>() {

    class EpisodioViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val poster: ImageView = itemView.findViewById(R.id.midiaPoster)
        val titulo: TextView = itemView.findViewById(R.id.midiaTitle)
        val info: TextView = itemView.findViewById(R.id.midiaInfo)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EpisodioViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_midia, parent, false)
        return EpisodioViewHolder(view)
    }

    override fun onBindViewHolder(holder: EpisodioViewHolder, position: Int) {
        val episodio = serie.episodios[position]
        holder.poster.load(serie.capa) {
            placeholder(R.drawable.ic_movie)
            error(R.drawable.ic_movie)
            crossfade(false)
        }
        holder.titulo.text = episodio.rotulo
        holder.info.text = serie.titulo
        holder.itemView.setOnFocusChangeListener { view, hasFocus ->
            view.animate()
                .scaleX(if (hasFocus) 1.04f else 1f)
                .scaleY(if (hasFocus) 1.04f else 1f)
                .setDuration(120)
                .start()
        }
        holder.itemView.setOnClickListener { onClick(episodio) }
    }

    override fun getItemCount() = serie.episodios.size
}
