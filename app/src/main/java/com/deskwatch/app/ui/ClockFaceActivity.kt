package com.deskwatch.app.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import com.deskwatch.app.R
import com.deskwatch.app.data.Prefs
import com.deskwatch.app.core.RotationFollower
import com.deskwatch.app.databinding.ActivityClockFacesBinding

/**
 * Dedicated watch-face page. Tapping a card applies that face immediately; the AOD picks it up
 * on its next resume. Replaces the old list dialog so every choice is made against a live
 * preview of the real layout.
 */
class ClockFaceActivity : AppCompatActivity() {

    private lateinit var binding: ActivityClockFacesBinding
    private lateinit var prefs: Prefs
    private lateinit var adapter: ClockFaceAdapter

    /** Keeps this screen rotating with the phone, exactly like the clock home screen. */
    private val rotationFollower by lazy { RotationFollower(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Start in the orientation the clock shows, then follow the phone like the clock does.
        rotationFollower.applyInitialOrientation()
        super.onCreate(savedInstanceState)
        binding = ActivityClockFacesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = Prefs(this)
        binding.btnBack.setOnClickListener { finish() }

        val names = resources.getStringArray(R.array.clock_styles)
        val faces = names.mapIndexed { index, name -> ClockFaceAdapter.Face(index, name) }
        val applied = prefs.clockStyle.coerceIn(0, faces.lastIndex)

        adapter = ClockFaceAdapter(this, prefs, faces, applied) { style -> applyFace(style) }
        binding.rvFaces.layoutManager = GridLayoutManager(this, spanCount())
        binding.rvFaces.adapter = adapter
        // No change animation: cards re-render live, so a cross-fade would only read as flicker.
        binding.rvFaces.itemAnimator = null
    }

    override fun onResume() {
        super.onResume()
        rotationFollower.start()
    }

    override fun onPause() {
        super.onPause()
        rotationFollower.stop()
    }

    private fun spanCount(): Int = if (resources.configuration.screenWidthDp >= 600) 3 else 2

    private fun applyFace(style: Int) {
        if (style == prefs.clockStyle) return
        prefs.clockStyle = style
        adapter.markApplied(style)
    }
}
