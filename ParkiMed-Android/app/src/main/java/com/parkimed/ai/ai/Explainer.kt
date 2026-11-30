package com.parkimed.ai.ai

import com.parkimed.ai.data.UserPrefs
import com.parkimed.ai.model.ParkiMedModel
import kotlin.math.abs

/**
 * Rule-based, fully offline explainer. Produces a plain-language
 * explanation of a prediction from the model's own numbers
 * (P(ON), severity, per-modality contributions) plus actionable
 * suggestions. This never invents data — every sentence is derived
 * from the actual feature values or the user's saved profile.
 */
object Explainer {

    data class Explanation(val why: String, val suggestions: List<String>)

    /** Plain-language severity bands shared across screens. */
    fun severityBand(sev: Float): String = when {
        sev < 1.0f -> "very mild or no movement problems"
        sev < 2.5f -> "mild movement problems"
        sev < 3.5f -> "moderate movement problems"
        else -> "noticeably high movement problems"
    }

    fun explain(
        pred: ParkiMedModel.Prediction,
        perModality: FloatArray,
        sources: String,
        prefs: UserPrefs,
    ): Explanation {
        val pOn = pred.pOn
        val sev = pred.severity
        val labels = listOf("Voice", "Motion", "Tap", "Spiral")

        // --- why (detailed, plain language) ---
        val why = StringBuilder()
        if (pred.onOff == "ON") {
            why.append("Right now, your medication appears to be working well — there is a ")
            why.append("${"%.0f".format(pOn * 100)}% chance it is still active in your body")
        } else {
            why.append("Right now, your medication appears to have worn off — there is a ")
            why.append("${"%.0f".format((1f - pOn) * 100)}% chance it is no longer active in your body")
        }
        why.append(". The checks found ")
        why.append(severityBand(sev))
        why.append(" (score ${"%.1f".format(sev)} out of 5, where 0 means no problems and 5 means severe).")
        why.append(" The model was ")
        why.append("${"%.0f".format(pred.confidence * 100)}% confident")
        why.append(" in this reading because of the quality of the test you just did.")

        // Strongest contributing modality present in this run.
        var bestIdx = -1
        var bestVal = -1f
        perModality.forEachIndexed { i, v ->
            if (v != 0.5f && (bestIdx == -1 || abs(v - 0.5f) > abs(bestVal - 0.5f))) {
                bestIdx = i; bestVal = v
            }
        }
        if (bestIdx >= 0) {
            val testNames = listOf("Voice ('ahhh' sound)", "Hand movement", "Finger tapping", "Spiral drawing")
            why.append(" The clearest signal came from your ${testNames[bestIdx]} test.")
        }
        why.append(" Any test you did not perform was automatically ignored, so it cannot change this result.")

        // --- suggestions (plain, actionable) ---
        val s = mutableListOf<String>()
        if (pred.onOff == "OFF") {
            if (sev >= 3.5f) {
                s.add("Your movement problems are noticeably high right now. This usually means it is close to your next dose time — if the discomfort feels unusual or lasts long, call your doctor.")
            } else {
                s.add("Your symptoms look ${severityBand(sev)}. If you see this result several times in a row, tell your doctor — your dose timing may need adjusting.")
            }
            if (prefs.doseTime.isNotBlank()) {
                s.add("Your next dose is usually at ${prefs.doseTime}. Doing this same test 30–60 minutes after taking it shows you and your doctor exactly how well the medicine helps you.")
            }
            s.add("Try to rest, drink water, and avoid rushing — then re-test in 30–60 minutes to see whether you move back toward \"medication is working\".")
        } else {
            s.add("This is your \"good window\" — the time when your medicine works best. Testing regularly in this state helps your doctor understand your personal baseline.")
            if (sev >= 2f) {
                s.add("Even with the medicine working, some movement problems were detected — mention this at your next check-up; it may mean the dose needs a small review.")
            }
            s.add("Keep a simple routine: test once during your good window and once before your next dose — the pattern over days is what helps your doctor most.")
        }
        if (sources.contains("demo")) {
            s.add("This result came from a built-in practice demo, not your own recording — do a live test for a result about you.")
        }
        return Explanation(why.toString().trim(), s)
    }
}
