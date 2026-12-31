package com.deskwatch.app.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.deskwatch.app.R
import com.deskwatch.app.data.Prefs
import com.deskwatch.app.databinding.ActivityMainBinding
import com.deskwatch.app.databinding.ItemFaceCardBinding
import java.util.Calendar

/**
 * Grid of watch faces, each card running the real `activity_main` layout through
 * [ClockFaceRenderer], so a card shows exactly what the desk clock will show — same typography,
 * accent color, date row and seconds setting.
 */
class ClockFaceAdapter(
    private val activity: AppCompatActivity,
    private val prefs: Prefs,
    private val faces: List<Face>,
    appliedStyle: Int,
    private val onFaceClick: (Int) -> Unit
) : RecyclerView.Adapter<ClockFaceAdapter.FaceViewHolder>() {

    data class Face(val style: Int, val name: String)

    private val accent = prefs.resolveAccentColor(activity, isNightActive = false)
    private val unselected = ContextCompat.getColor(activity, R.color.text_primary)
    private var appliedStyle = appliedStyle

    fun markApplied(style: Int) {
        val previous = appliedStyle
        appliedStyle = style
        notifyItemChanged(previous)
        notifyItemChanged(style)
    }

    override fun getItemCount(): Int = faces.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FaceViewHolder {
        val inflater = LayoutInflater.from(activity)
        val card = ItemFaceCardBinding.inflate(inflater, parent, false)
        val preview = ActivityMainBinding.inflate(inflater, card.previewHost, true)
        preview.infoPillsRow.visibility = View.GONE
        preview.tvLowBatteryWarning.visibility = View.GONE
        preview.navOverlay.visibility = View.GONE
        preview.root.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        return FaceViewHolder(card, preview)
    }

    override fun onBindViewHolder(holder: FaceViewHolder, position: Int) = holder.bind(faces[position])

    inner class FaceViewHolder(
        private val card: ItemFaceCardBinding,
        private val preview: ActivityMainBinding
    ) : RecyclerView.ViewHolder(card.root) {

        fun bind(face: Face) {
            val isApplied = face.style == appliedStyle
            itemView.isSelected = isApplied
            card.tvFaceName.text = face.name
            card.tvFaceName.setTextColor(if (isApplied) accent else unselected)
            card.ivFaceSelected.visibility = if (isApplied) View.VISIBLE else View.GONE

            ClockFaceRenderer.render(
                context = activity,
                binding = preview,
                prefs = prefs,
                cal = Calendar.getInstance(),
                // Day colors keep every face legible while browsing
                isNightActive = false,
                forceHideSeconds = false,
                styleOverride = face.style
            )

            itemView.setOnClickListener { onFaceClick(face.style) }
        }
    }
}
