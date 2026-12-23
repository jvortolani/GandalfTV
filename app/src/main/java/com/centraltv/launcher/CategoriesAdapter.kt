package com.centraltv.launcher

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class CategoriesAdapter(
    categoriasIniciais: List<String>,
    private val selecionarAoFocar: Boolean = true,
    private val onClick: (String) -> Boolean
) : RecyclerView.Adapter<CategoriesAdapter.CategoryViewHolder>() {

    private val categories = categoriasIniciais.toMutableList()
    var selectedPos = 0

    class CategoryViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val label: TextView = itemView.findViewById(R.id.categoryLabel)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_category, parent, false)
        return CategoryViewHolder(view)
    }

    override fun onBindViewHolder(holder: CategoryViewHolder, position: Int) {
        holder.label.text = categories[position]
        holder.itemView.isSelected = position == selectedPos
        holder.itemView.setOnClickListener {
            tentarSelecionar(holder.bindingAdapterPosition)
        }
        if (selecionarAoFocar) {
            holder.itemView.setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) tentarSelecionar(holder.bindingAdapterPosition)
            }
        } else {
            holder.itemView.setOnFocusChangeListener(null)
        }
    }

    private fun tentarSelecionar(pos: Int) {
        if (pos >= 0 && pos != selectedPos && onClick(categories[pos])) {
            selecionar(pos)
        }
    }

    fun submitList(novas: List<String>) {
        categories.clear()
        categories.addAll(novas)
        selectedPos = 0
        notifyDataSetChanged()
    }

    fun selecionarCategoria(categoria: String) {
        val pos = categories.indexOf(categoria)
        if (pos >= 0) selecionar(pos)
    }

    fun selecionar(pos: Int) {
        val old = selectedPos
        selectedPos = pos
        notifyItemChanged(old)
        notifyItemChanged(pos)
    }

    override fun getItemCount() = categories.size
}
