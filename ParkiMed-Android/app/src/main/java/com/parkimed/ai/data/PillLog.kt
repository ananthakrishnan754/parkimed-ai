package com.parkimed.ai.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query

/** One confirmed pill intake (camera hand-check + user confirm). */
@Entity(tableName = "pill_logs")
data class PillLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val handVerified: Boolean,   // MediaPipe hand detected in frame
)

@Dao
interface PillLogDao {
    @Insert
    suspend fun insert(log: PillLog): Long

    @Query("SELECT * FROM pill_logs ORDER BY timestamp DESC")
    suspend fun all(): List<PillLog>

    @Query("SELECT COUNT(*) FROM pill_logs WHERE timestamp >= :since")
    suspend fun countSince(since: Long): Int
}
