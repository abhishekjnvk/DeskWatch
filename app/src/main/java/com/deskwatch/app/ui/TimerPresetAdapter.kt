package com.deskwatch.app.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.deskwatch.app.core.TimeFormatters
import com.deskwatch.app.data.TimerPreset
import com.deskwatch.app.databinding.ItemTimerPresetBinding

class TimerPresetAdapter(
    private var items: List<TimerPreset>,
    private val onClick: (TimerPreset) -> Unit,
    private val onLongClick: (TimerPreset) -> Unit
) : RecyclerView.Adapter<TimerPresetAdapter.VH>() {

    inner class VH(val binding: ItemTimerPresetBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemTimerPresetBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val preset = items[position]
        holder.binding.tvPresetDuration.text = TimeFormatters.formatPresetLabel(preset.durationMs)
        holder.binding.tvPresetLabel.text = if (preset.isBuiltIn) {
            preset.label
        } else {
            "★ ${preset.label}"
        }
        holder.binding.root.setOnClickListener { onClick(preset) }
        holder.binding.root.setOnLongClickListener {
            if (!preset.isBuiltIn) {
                onLongClick(preset)
                true
            } else {
                false
            }
        }
    }

    override fun getItemCount(): Int = items.size

    fun update(newItems: List<TimerPreset>) {
        items = newItems
        notifyDataSetChanged()
    }
}
