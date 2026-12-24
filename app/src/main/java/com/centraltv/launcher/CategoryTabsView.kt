package com.centraltv.launcher

import android.content.Context
import android.util.AttributeSet
import android.view.View
import androidx.recyclerview.widget.RecyclerView

class CategoryTabsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : RecyclerView(context, attrs) {

    // Impede o foco de "vazar" para a lista abaixo quando a busca
    // para a direita/esquerda não encontra outra aba (fim da linha
    // ou durante um relayout disparado pela troca de categoria).
    override fun focusSearch(focused: View?, direction: Int): View? {
        if (direction != FOCUS_LEFT && direction != FOCUS_RIGHT) {
            return super.focusSearch(focused, direction)
        }
        val result = super.focusSearch(focused, direction)
        if (result == null || !estaDentro(result)) return focused
        return result
    }

    private fun estaDentro(v: View): Boolean {
        var p = v.parent
        while (p != null) {
            if (p === this) return true
            p = p.parent
        }
        return false
    }
}
