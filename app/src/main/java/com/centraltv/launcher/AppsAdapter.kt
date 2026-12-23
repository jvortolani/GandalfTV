package com.centraltv.launcher

import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

sealed class Row {
    data class Section(val title: String) : Row()
    data class App(val info: ResolveInfo) : Row()
}

class AppsAdapter(
    private val rows: List<Row>,
    private val pm: PackageManager,
    private val onClick: (ResolveInfo) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        const val TYPE_SECTION = 0
        const val TYPE_APP = 1
    }

    class SectionViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val title: TextView = itemView.findViewById(R.id.sectionTitle)
    }

    class AppViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val icon: ImageView = itemView.findViewById(R.id.appIcon)
        val label: TextView = itemView.findViewById(R.id.appLabel)
    }

    override fun getItemViewType(position: Int) =
        if (rows[position] is Row.Section) TYPE_SECTION else TYPE_APP

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_SECTION) {
            SectionViewHolder(inflater.inflate(R.layout.item_section, parent, false))
        } else {
            val view = inflater.inflate(R.layout.item_app, parent, false)
            view.setOnFocusChangeListener { v, hasFocus ->
                val scale = if (hasFocus) 1.1f else 1f
                v.animate().scaleX(scale).scaleY(scale).setDuration(120).start()
            }
            AppViewHolder(view)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = rows[position]) {
            is Row.Section -> (holder as SectionViewHolder).title.text = row.title
            is Row.App -> {
                holder as AppViewHolder
                holder.icon.setImageDrawable(row.info.loadIcon(pm))
                holder.label.text = row.info.loadLabel(pm)
                holder.itemView.setOnClickListener { onClick(row.info) }
            }
        }
    }

    override fun getItemCount() = rows.size
}
