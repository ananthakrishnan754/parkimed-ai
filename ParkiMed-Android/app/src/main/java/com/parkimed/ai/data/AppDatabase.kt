package com.parkimed.ai.data

import android.content.Context
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [AssessmentRecord::class, PillLog::class], version = 3, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun assessmentDao(): AssessmentDao
    abstract fun pillLogDao(): PillLogDao
}

/**
 * Offline-first helper: every model prediction is stored locally first,
 * then uploaded to Firebase by SyncWorker when the device is online.
 */
class LocalStore(context: Context) {
    private val dao = AppDatabaseProvider.get(context).assessmentDao()

    suspend fun save(record: AssessmentRecord) = dao.insert(record)
    suspend fun recent(limit: Int) = dao.recent(limit)
    private val pillDao = AppDatabaseProvider.get(context).pillLogDao()

    suspend fun logPill(handVerified: Boolean, pillVerified: Boolean) =
        pillDao.insert(
            PillLog(
                timestamp = System.currentTimeMillis(),
                handVerified = handVerified,
                pillVerified = pillVerified,
            ),
        )
    suspend fun pillLogs(): List<PillLog> = pillDao.all()
    suspend fun pillCountSince(since: Long): Int = pillDao.countSince(since)

    /** Adherence over the last [days] days: doses logged / doses expected (1/day). */
    suspend fun adherencePercent(days: Int = 7): Int {
        val since = System.currentTimeMillis() - days * 24L * 60 * 60 * 1000
        val taken = pillCountSince(since)
        return ((taken.toFloat() / days) * 100).toInt().coerceIn(0, 100)
    }

    suspend fun history() = dao.all()
    suspend fun markPosted(id: Long) = dao.markPosted(id)

    /**
     * Persists a completed assessment. [perModality] order is
     * (voiceP, motionP, tapP, spiralP); 0.5 = modality not used.
     */
    suspend fun record(
        pred: com.parkimed.ai.model.ParkiMedModel.Prediction,
        sources: String,
        perModality: FloatArray,
    ) {
        dao.insert(
            AssessmentRecord(
                timestamp = System.currentTimeMillis(),
                onOff = pred.onOff,
                severity = pred.severity,
                confidence = pred.confidence,
                voiceP = perModality.getOrElse(0) { 0.5f },
                motionP = perModality.getOrElse(1) { 0.5f },
                tapP = perModality.getOrElse(2) { 0.5f },
                spiralP = perModality.getOrElse(3) { 0.5f },
                sourcesUsed = sources,
            )
        )
    }
}