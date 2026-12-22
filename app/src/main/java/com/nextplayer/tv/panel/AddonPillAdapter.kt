package com.nextplayer.tv.panel

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.nextplayer.tv.core.AddonEndpoint

class AddonPillAdapter(
    private val onClick: (AddonEndpoint) -> Unit
) : RecyclerView.Adapter<AddonPillAdapter.AddonVh>() {

    private val items = mutableListOf<AddonEndpoint>()
    private var selectedId: String? = null

    fun submitList(addons: List<AddonEndpoint>, activeId: String? = null) {
        items.clear()
        items.addAll(addons)
        selectedId = activeId
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AddonVh {
        val tv = TextView(parent.context).apply {
            setPadding(36, 18, 36, 18)
            textSize = 15f
            isFocusable = true
            isFocusableInTouchMode = true
        }
        return AddonVh(tv)
    }

    override fun onBindViewHolder(holder: AddonVh, position: Int) {
        val addon = items[position]
        val tv = holder.itemView as TextView
        val isSelected = addon.id == selectedId
        tv.text = addon.name
        tv.setTextColor(Color.parseColor(if (isSelected) "#0E1117" else "#E2E8F0"))
        tv.setBackgroundColor(Color.parseColor(if (isSelected) "#F8FAFC" else "#1E293B"))
        tv.setOnFocusChangeListener { v, hasFocus ->
            val scale = if (hasFocus) 1.05f else 1.0f
            v.animate().scaleX(scale).scaleY(scale).setDuration(100).start()
            if (!isSelected) {
                v.setBackgroundColor(Color.parseColor(if (hasFocus) "#334155" else "#1E293B"))
            }
        }
        tv.setOnClickListener {
            selectedId = addon.id
            notifyDataSetChanged()
            onClick(addon)
        }
    }

    override fun getItemCount(): Int = items.size

    class AddonVh(view: View) : RecyclerView.ViewHolder(view)
}
