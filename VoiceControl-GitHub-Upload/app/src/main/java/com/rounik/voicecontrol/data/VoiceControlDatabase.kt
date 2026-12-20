package com.rounik.voicecontrol.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "command_aliases",
    indices = [Index(value = ["phrase"], unique = true)]
)
data class CommandAliasEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val phrase: String,
    val actionName: String,
    val defaultTarget: String? = null,
    val isCustom: Boolean = true
)

@Entity(tableName = "command_history")
data class CommandHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long = System.currentTimeMillis(),
    val rawSpeech: String,
    val normalizedText: String,
    val actionName: String,
    val targetText: String?,
    val confidence: Float,
    val succeeded: Boolean,
    val feedbackMessage: String
)

@Dao
interface CommandAliasDao {
    @Query("SELECT * FROM command_aliases ORDER BY isCustom DESC, phrase ASC")
    fun observeAll(): Flow<List<CommandAliasEntity>>

    @Query("SELECT * FROM command_aliases")
    suspend fun getAll(): List<CommandAliasEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(alias: CommandAliasEntity): Long

    @Query("DELETE FROM command_aliases WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface CommandHistoryDao {
    @Query("SELECT * FROM command_history ORDER BY timestampMs DESC LIMIT 50")
    fun observeRecent(): Flow<List<CommandHistoryEntity>>

    @Insert
    suspend fun insert(entry: CommandHistoryEntity)

    @Query("DELETE FROM command_history")
    suspend fun clearAll()
}

@Database(
    entities = [CommandAliasEntity::class, CommandHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class VoiceControlDatabase : RoomDatabase() {
    abstract fun commandAliasDao(): CommandAliasDao
    abstract fun commandHistoryDao(): CommandHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: VoiceControlDatabase? = null

        fun getInstance(context: Context): VoiceControlDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VoiceControlDatabase::class.java,
                    "voice_control.db"
                ).build().also { INSTANCE = it }
            }
    }
}
