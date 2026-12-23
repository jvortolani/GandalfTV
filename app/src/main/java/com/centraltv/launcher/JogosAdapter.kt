package com.centraltv.launcher

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class JogosAdapter(
    private val jogos: List<Jogo>,
    private val onClick: (Jogo) -> Unit
) : RecyclerView.Adapter<JogosAdapter.JogoViewHolder>() {

    class JogoViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val icone: ImageView = itemView.findViewById(R.id.channelLogo)
        val nome: TextView = itemView.findViewById(R.id.channelName)
        val info: TextView = itemView.findViewById(R.id.channelGroup)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): JogoViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_channel, parent, false)
        return JogoViewHolder(view)
    }

    override fun onBindViewHolder(holder: JogoViewHolder, position: Int) {
        val jogo = jogos[position]
        holder.icone.setImageResource(R.drawable.ic_gamepad)
        holder.nome.text = jogo.titulo
        holder.info.text = tamanhoHumano(jogo.arquivo.length())
        holder.info.visibility = View.VISIBLE
        holder.itemView.setOnClickListener { onClick(jogo) }
    }

    private fun tamanhoHumano(bytes: Long): String = when {
        bytes >= 1_000_000_000 -> "%.1f GB".format(bytes / 1_000_000_000.0)
        bytes >= 1_000_000 -> "%.1f MB".format(bytes / 1_000_000.0)
        bytes >= 1_000 -> "%.0f KB".format(bytes / 1_000.0)
        else -> "$bytes B"
    }

    override fun getItemCount() = jogos.size
}
