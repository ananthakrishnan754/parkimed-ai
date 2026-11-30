package com.parkimed.ai.ui

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Edge-to-edge helpers. targetSdk 35 draws content under the system bars,
 * so every screen pads its root with the status-bar height and shifts up
 * when the keyboard opens (adjustResize windows).
 */
object UiKit {

    fun applyInsets(root: View) {
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.statusBars()
                    or WindowInsetsCompat.Type.navigationBars()
                    or WindowInsetsCompat.Type.displayCutout()
                    or WindowInsetsCompat.Type.ime(),
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        // re-dispatch in case the listener was set after the first pass
        ViewCompat.requestApplyInsets(root)
    }
}
