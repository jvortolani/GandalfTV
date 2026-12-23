package com.centraltv.launcher

import android.content.Context
import android.util.AttributeSet
import android.view.View
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class ChannelListView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : RecyclerView(context, attrs) {

    class LayoutManagerCanais(context: Context) : LinearLayoutManager(context) {
        override fun onFocusSearchFailed(
            focused: View,
            focusDirection: Int,
            recycler: Recycler,
            state: State
        ): View? {
            if (focusDirection == View.FOCUS_DOWN &&
                getPosition(focused) == itemCount - 1
            ) return focused
            return super.onFocusSearchFailed(focused, focusDirection, recycler, state)
        }
    }

    override fun focusSearch(focused: View?, direction: Int): View? {
        if (focused == null) {
            // Restauração de foco (item reciclado/janela retomando foco):
            // reclama um item visível em vez de deixar o foco ir ao botão.
            val lm = layoutManager as? LinearLayoutManager
            val ultimo = lm?.findLastVisibleItemPosition() ?: NO_POSITION
            val pos = if (ultimo != NO_POSITION) ultimo else 0
            return findViewHolderForAdapterPosition(pos)?.itemView
                ?: super.focusSearch(focused, direction)
        }
        if (direction != FOCUS_DOWN) return super.focusSearch(focused, direction)

        val count = adapter?.itemCount ?: 0
        val pos = getChildAdapterPosition(focused)
        if (count > 0 && pos == count - 1) return focused

        val result = super.focusSearch(focused, direction)
        if (result != null && !estaDentroDaLista(result)) return focused
        return result
    }

    private fun estaDentroDaLista(v: View): Boolean {
        var p = v.parent
        while (p != null) {
            if (p === this) return true
            p = p.parent
        }
        return false
    }
}
