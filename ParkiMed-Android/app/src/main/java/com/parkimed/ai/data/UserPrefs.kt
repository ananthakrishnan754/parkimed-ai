package com.parkimed.ai.data

import android.content.Context

/**
 * Central preferences store (SharedPreferences). Holds the AI API key,
 * patient profile collected during onboarding, and user settings.
 * Nothing here is ever synced or logged.
 */
class UserPrefs(context: Context) {

    private val sp = context.getSharedPreferences("parkimed_prefs", Context.MODE_PRIVATE)

    // --- AI ---
    /** Returns the stored key, or the project default if the user hasn't set one. */
    var apiKey: String
        get() = sp.getString(KEY_API, null).takeUnless { it.isNullOrBlank() } ?: DEFAULT_API_KEY
        set(v) = sp.edit().putString(KEY_API, v.trim()).apply()

    var aiEnabled: Boolean
        get() = sp.getBoolean(KEY_AI_ENABLED, true)
        set(v) = sp.edit().putBoolean(KEY_AI_ENABLED, v).apply()

    // --- Patient profile (onboarding) ---
    var patientName: String
        get() = sp.getString(KEY_NAME, "").orEmpty()
        set(v) = sp.edit().putString(KEY_NAME, v.trim()).apply()

    var patientAge: Int
        get() = sp.getInt(KEY_AGE, 0)
        set(v) = sp.edit().putInt(KEY_AGE, v).apply()

    var diagnosisYear: Int
        get() = sp.getInt(KEY_DIAG_YEAR, 0)
        set(v) = sp.edit().putInt(KEY_DIAG_YEAR, v).apply()

    var medicationName: String
        get() = sp.getString(KEY_MED, "").orEmpty()
        set(v) = sp.edit().putString(KEY_MED, v.trim()).apply()

    var medicationDose: String
        get() = sp.getString(KEY_DOSE, "").orEmpty()
        set(v) = sp.edit().putString(KEY_DOSE, v.trim()).apply()

    var doseTime: String
        get() = sp.getString(KEY_DOSE_TIME, "08:00").orEmpty()
        set(v) = sp.edit().putString(KEY_DOSE_TIME, v).apply()

    var onboardingDone: Boolean
        get() = sp.getBoolean(KEY_ONBOARDED, false)
        set(v) = sp.edit().putBoolean(KEY_ONBOARDED, v).apply()

    /** Dose reminder alarm times as "HH:MM" strings. */
    fun getAlarms(): Set<String> {
        val stored = sp.getStringSet(KEY_ALARMS, null)
        return stored ?: setOf(doseTime.ifBlank { "08:00" })
    }

    fun setAlarms(alarms: Set<String>) =
        sp.edit().putStringSet(KEY_ALARMS, alarms).apply()

    /** Personal voice baseline captured at first use (16 features "a,b,.."). */
    var baselineVoice: String
        get() = sp.getString(KEY_BASELINE_VOICE, "").orEmpty()
        set(v) = sp.edit().putString(KEY_BASELINE_VOICE, v).apply()

    /** The user's declared medication state at baseline capture ("ON"/"OFF"). */
    var baselineState: String
        get() = sp.getString(KEY_BASELINE_STATE, "").orEmpty()
        set(v) = sp.edit().putString(KEY_BASELINE_STATE, v).apply()

    val hasVoiceBaseline: Boolean get() = baselineVoice.isNotBlank() && baselineState.isNotBlank()

    /** Previous take's raw features (16 slots) for take-to-take averaging. */
    var lastVoiceRaw: String
        get() = sp.getString(KEY_LAST_VOICE, "").orEmpty()
        set(v) = sp.edit().putString(KEY_LAST_VOICE, v).apply()

    val hasLastVoiceRaw: Boolean get() = lastVoiceRaw.isNotBlank()

    val hasApiKey: Boolean get() = apiKey.isNotBlank()
    val profileSummary: String
        get() = buildString {
            if (patientName.isNotBlank()) append("Patient: $patientName. ")
            if (patientAge > 0) append("Age: $patientAge. ")
            if (diagnosisYear > 0) append("Diagnosed: $diagnosisYear. ")
            if (medicationName.isNotBlank()) {
                append("Medication: $medicationName")
                if (medicationDose.isNotBlank()) append(" $medicationDose")
                append(". ")
            }
            if (doseTime.isNotBlank()) append("Dose time: $doseTime.")
        }.trim()

    companion object {
        /**
         * Default AI key injected from local.properties at build time
         * (never committed). A key entered in Settings overrides this.
         */
        private val DEFAULT_API_KEY =
            com.parkimed.ai.BuildConfig.DEFAULT_AI_KEY
        private const val KEY_API = "ai_api_key"
        private const val KEY_AI_ENABLED = "ai_enabled"
        private const val KEY_NAME = "patient_name"
        private const val KEY_AGE = "patient_age"
        private const val KEY_DIAG_YEAR = "diagnosis_year"
        private const val KEY_MED = "medication_name"
        private const val KEY_DOSE = "medication_dose"
        private const val KEY_DOSE_TIME = "dose_time"
        private const val KEY_ONBOARDED = "onboarding_done"
        private const val KEY_ALARMS = "dose_alarm_times"
        private const val KEY_BASELINE_VOICE = "baseline_voice_16"
        private const val KEY_BASELINE_STATE = "baseline_voice_state"
        private const val KEY_LAST_VOICE = "last_voice_raw_16"
    }
}
