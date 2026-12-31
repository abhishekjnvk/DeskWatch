package com.deskwatch.app.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.deskwatch.app.core.TimeFormatters
import com.deskwatch.app.data.TimerPreset
import com.deskwatch.app.databinding.ItemTimerPresetBinding

class TimerPresetAdapter(
    private var items: List<TimerPreset>,
    private val onClick: (TimerPreset) -> Unit,
    private val onDelete: (TimerPreset) -> Unit
) : RecyclerView.Adapter<TimerPresetAdapter.VH>() {

    /** While editing, every card grows a ✕ so presets can be removed without guessing gestures. */
    private var editing = false

    val isEditing: Boolean get() = editing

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
        val durationText = TimeFormatters.formatPresetLabel(preset.durationMs)
        holder.binding.tvPresetDuration.text = durationText

        // "1 min / 1m" says the same thing twice; only real names earn the second line.
        val caption = preset.label
            .takeIf { !TimeFormatters.isDurationOnlyLabel(it, preset.durationMs) }
            .orEmpty()
        holder.binding.tvPresetLabel.text = caption
        holder.binding.tvPresetLabel.visibility = if (caption.isBlank()) View.GONE else View.VISIBLE

        val delete = holder.binding.btnDeletePreset
        delete.visibility = if (editing) View.VISIBLE else View.GONE
        delete.setOnClickListener { onDelete(preset) }

        // Listeners go on the card itself: it is the view that is clickable and owns the ripple,
        // so it would otherwise swallow the taps before they reached the row root.
        val card = holder.binding.cardPresetBody
        card.setOnClickListener { onClick(preset) }
        card.setOnLongClickListener {
            onDelete(preset)
            true
        }
    }

    override fun getItemCount(): Int = items.size

    fun update(newItems: List<TimerPreset>) {
        items = newItems
        notifyDataSetChanged()
    }

    fun setEditing(enabled: Boolean) {
        if (editing == enabled) return
        editing = enabled
        notifyItemRangeChanged(0, items.size, PAYLOAD_EDIT)
    }

    private companion object {
        val PAYLOAD_EDIT = Any()
    }
}
