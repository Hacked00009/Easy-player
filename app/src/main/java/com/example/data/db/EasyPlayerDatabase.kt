package com.example.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "video_history")
data class VideoHistoryEntity(
    @PrimaryKey val uriString: String,
    val title: String,
    val folderName: String,
    val positionMs: Long,
    val durationMs: Long,
    val isCompleted: Boolean,
    val audioDelayMs: Long = 0L,
    val subtitleDelayMs: Long = 0L,
    val externalSubtitleUri: String? = null,
    val lastAspectRatio: String? = null,
    val lastPlayedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "eq_presets")
data class EqualizerPresetEntity(
    @PrimaryKey val name: String,
    val bandLevelsCsv: String,
    val bassBoost: Int,
    val virtualizer: Int,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Dao
interface VideoHistoryDao {
    @Query("SELECT * FROM video_history ORDER BY lastPlayedAtMs DESC")
    fun observeAllHistory(): Flow<List<VideoHistoryEntity>>

    @Query("SELECT * FROM video_history WHERE uriString = :uriString LIMIT 1")
    suspend fun getByUri(uriString: String): VideoHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: VideoHistoryEntity)

    @Query("DELETE FROM video_history WHERE uriString = :uriString")
    suspend fun deleteByUri(uriString: String)
}

@Dao
interface EqualizerPresetDao {
    @Query("SELECT * FROM eq_presets ORDER BY updatedAtMs DESC")
    fun observePresets(): Flow<List<EqualizerPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(preset: EqualizerPresetEntity)
}

@Database(
    entities = [VideoHistoryEntity::class, EqualizerPresetEntity::class],
    version = 1,
    exportSchema = false
)
abstract class EasyPlayerDatabase : RoomDatabase() {
    abstract fun videoHistoryDao(): VideoHistoryDao
    abstract fun equalizerPresetDao(): EqualizerPresetDao

    companion object {
        @Volatile
        private var INSTANCE: EasyPlayerDatabase? = null

        fun getInstance(context: Context): EasyPlayerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    EasyPlayerDatabase::class.java,
                    "easy_player.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
