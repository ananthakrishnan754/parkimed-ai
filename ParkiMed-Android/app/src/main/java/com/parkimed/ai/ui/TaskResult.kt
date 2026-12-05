package com.parkimed.ai.ui

import android.app.Activity
import android.content.Intent
import androidx.appcompat.app.AlertDialog
import com.parkimed.ai.ai.Explainer
import com.parkimed.ai.data.UserPrefs
import com.parkimed.ai.model.ParkiMedModel

/**
 * Result presentation shared by all task screens: instead of bouncing back to
 * the home screen, the task screen STAYS and shows a short plain-language
 * description of the prediction, with "Details" opening the full Results
 * screen and "Done" returning home.
 */
object TaskResult {

    fun show(activity: Activity, pred: ParkiMedModel.Prediction, sources: String) {
        val prefs = UserPrefs(activity)
        // per-modality outputs are stored as: the used slot holds P(ON),
        // absent ones hold 0.5 — reconstruct for the explainer
        val labels = listOf("voice", "motion", "tap", "spiral")
        val per = FloatArray(4) { 0.5f }
        labels.forEachIndexed { i, l -> if (sources.contains(l)) per[i] = pred.pOn }
        val ex = Explainer.explain(pred, per, sources, prefs)

        val msg = buildString {
            append(ex.why)
            append("\n\n")
            append(ex.suggestions.take(2).joinToString("\n") { "• $it" })
        }
        AlertDialog.Builder(activity)
            .setTitle(
                if (pred.onOff == "ON") "✅ Your medicine is working" else "⚠️ Your medicine has worn off",
            )
            .setMessage(msg)
            .setPositiveButton("Done") { d, _ ->
                d.dismiss()
                activity.finish()
            }
            .setNegativeButton("Details") { d, _ ->
                d.dismiss()
                activity.startActivity(Intent(activity, ResultsActivity::class.java))
                activity.finish()
            }
            .setCancelable(false)
            .show()
    }
}
