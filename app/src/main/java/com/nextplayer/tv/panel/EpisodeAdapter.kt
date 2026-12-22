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

class EpisodeAdapter(
    private val onClick: (EpisodeItem) -> Unit
) : RecyclerView.Adapter<EpisodeAdapter.EpisodeVh>() {

    private val items = mutableListOf<EpisodeItem>()

    fun submitList(newItems: List<EpisodeItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EpisodeVh {
        val view = LayoutInflater.from(parent.context)
            .inflate(android.R.layout.activity_list_item, parent, false) // reemplaza por item_episode_card.xml
        return EpisodeVh(view)
    }

    override fun onBindViewHolder(holder: EpisodeVh, position: Int) {
        holder.bind(items[position], onClick)
    }

    override fun getItemCount(): Int = items.size

    class EpisodeVh(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val still: ImageView? = itemView.findViewById(android.R.id.icon)
        private val title: TextView? = itemView.findViewById(android.R.id.text1)
        private val progress: ProgressBar? = null

        fun bind(item: EpisodeItem, onClick: (EpisodeItem) -> Unit) {
            title?.text = "T.${item.season} Ep.${item.episode} · ${item.title}"
            progress?.progress = (item.progressRatio.coerceIn(0f, 1f) * 100).toInt()
            itemView.isFocusable = true
            itemView.isFocusableInTouchMode = true
            itemView.setOnFocusChangeListener { v, hasFocus ->
                val scale = if (hasFocus) 1.03f else 1.0f
                v.animate().scaleX(scale).scaleY(scale).setDuration(110).start()
                v.setBackgroundColor(Color.parseColor(if (hasFocus) "#263248" else "#151B26"))
            }
            itemView.setOnClickListener { onClick(item) }
            still?.alpha = if (item.stillUrl.isNullOrBlank()) 0.35f else 1f
        }
    }
}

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
