package com.deskwatch.app.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.deskwatch.app.R
import com.deskwatch.app.alarm.AlarmTimeCalculator
import com.deskwatch.app.core.TimeFormatters
import com.deskwatch.app.data.AlarmItem
import com.deskwatch.app.databinding.ItemAlarmBinding

class AlarmAdapter(
    private var items: List<AlarmItem>,
    private var use24Hour: Boolean,
    private val onToggle: (AlarmItem, Boolean) -> Unit,
    private val onEdit: (AlarmItem) -> Unit,
    private val onDelete: (AlarmItem) -> Unit,
    private val onToggleSkipNext: (AlarmItem) -> Unit
) : RecyclerView.Adapter<AlarmAdapter.VH>() {

    inner class VH(val binding: ItemAlarmBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemAlarmBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val alarm = items[position]
        val ctx = holder.itemView.context
        val now = System.currentTimeMillis()

        holder.binding.tvAlarmTime.text = TimeFormatters.formatTimeShort(alarm.hour, alarm.minute, use24Hour)
        val timeColor = if (alarm.enabled) R.color.text_primary else R.color.text_tertiary
        holder.binding.tvAlarmTime.setTextColor(ContextCompat.getColor(ctx, timeColor))

        // "Weekdays · Wake up · in 7h" — the countdown is what people actually want to see
        val meta = buildString {
            append(alarm.repeatSummary())
            if (alarm.label.isNotBlank()) {
                append(" · ")
                append(alarm.label)
            }
            if (alarm.enabled) {
                val next = AlarmTimeCalculator.computeNextTriggerMillis(alarm, now)
                append(" · ")
                append(ctx.getString(R.string.alarm_in, TimeFormatters.formatTimeUntil(next, now)))
            }
        }
        holder.binding.tvAlarmMeta.text = meta

        holder.binding.switchAlarmEnabled.setOnCheckedChangeListener(null)
        holder.binding.switchAlarmEnabled.isChecked = alarm.enabled
        holder.binding.switchAlarmEnabled.setOnCheckedChangeListener { _, isChecked ->
            onToggle(alarm, isChecked)
        }

        if (alarm.enabled && alarm.isRepeating) {
            holder.binding.btnSkipNext.visibility = View.VISIBLE
            val skipped = alarm.isSkipActive(now)
            if (skipped) {
                holder.binding.btnSkipNext.setText(R.string.alarm_skip_undo)
                holder.binding.btnSkipNext.setTextColor(ContextCompat.getColor(ctx, R.color.accent_amber))
            } else {
                holder.binding.btnSkipNext.setText(R.string.alarm_skip_next)
                holder.binding.btnSkipNext.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
            }
            holder.binding.btnSkipNext.setOnClickListener { onToggleSkipNext(alarm) }
        } else {
            holder.binding.btnSkipNext.visibility = View.GONE
        }

        holder.binding.root.setOnClickListener { onEdit(alarm) }
        holder.binding.btnDeleteAlarm.setOnClickListener { onDelete(alarm) }
    }

    override fun getItemCount(): Int = items.size

    fun update(newItems: List<AlarmItem>, use24Hour: Boolean) {
        this.items = newItems
        this.use24Hour = use24Hour
        notifyDataSetChanged()
    }
}
