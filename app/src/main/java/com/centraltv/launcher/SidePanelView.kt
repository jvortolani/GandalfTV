package com.centraltv.launcher

import android.content.Context
import android.graphics.Rect
import android.util.AttributeSet
import android.widget.LinearLayout

class SidePanelView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    override fun onRequestFocusInDescendants(
        direction: Int,
        previouslyFocusedRect: Rect?
    ): Boolean {
        val lista = findViewById<android.view.View>(R.id.channelList)
        if (lista?.requestFocus(direction, previouslyFocusedRect) == true) {
            return true
        }
        return super.onRequestFocusInDescendants(direction, previouslyFocusedRect)
    }
}
