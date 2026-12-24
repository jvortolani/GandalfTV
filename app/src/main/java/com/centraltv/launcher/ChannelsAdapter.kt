package com.centraltv.launcher

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.load

class ChannelsAdapter(
    channelsIniciais: List<Channel>,
    private val onClick: (Channel) -> Unit
) : RecyclerView.Adapter<ChannelsAdapter.ChannelViewHolder>() {

    private var channels = channelsIniciais
    var selectedPos = -1
    var ultimoFocoPos = RecyclerView.NO_POSITION
        private set

    fun atualizar(novos: List<Channel>) {
        channels = novos
        selectedPos = -1
        ultimoFocoPos = RecyclerView.NO_POSITION
        notifyDataSetChanged()
    }

    class ChannelViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val logo: ImageView = itemView.findViewById(R.id.channelLogo)
        val name: TextView = itemView.findViewById(R.id.channelName)
        val group: TextView = itemView.findViewById(R.id.channelGroup)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChannelViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_channel, parent, false)
        return ChannelViewHolder(view)
    }

    override fun onBindViewHolder(holder: ChannelViewHolder, position: Int) {
        val channel = channels[position]
        holder.logo.load(channel.logo) {
            placeholder(R.drawable.ic_tv)
            error(R.drawable.ic_tv)
            crossfade(false)
        }
        holder.name.text = channel.name
        val categoria = channel.categoria
        holder.group.text = if (categoria == "Outros") "" else categoria
        holder.group.visibility = if (categoria == "Outros") android.view.View.GONE else android.view.View.VISIBLE
        holder.itemView.isSelected = position == selectedPos
        holder.itemView.tag = TAG_CANAL
        holder.itemView.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) ultimoFocoPos = holder.bindingAdapterPosition
        }
        if (position == itemCount - 1) {
            holder.itemView.id = R.id.ultimo_canal
            holder.itemView.nextFocusDownId = R.id.ultimo_canal
        } else {
            holder.itemView.id = View.NO_ID
            holder.itemView.nextFocusDownId = View.NO_ID
        }
        holder.itemView.setOnClickListener {
            val old = selectedPos
            selectedPos = holder.bindingAdapterPosition
            if (old >= 0) notifyItemChanged(old)
            notifyItemChanged(selectedPos)
            onClick(channel)
        }
    }

    override fun getItemCount() = channels.size

    companion object {
        const val TAG_CANAL = "canal"
    }
}
