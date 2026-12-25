package com.example.data.storage

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "recent_activity")
data class RecentActivityEntity(
    @PrimaryKey val key: String,
    val title: String,
    val subtitle: String,
    val source: String,
    val uriOrPath: String,
    val mimeType: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: NoteEntity): Long

    @Delete
    suspend fun delete(note: NoteEntity)
}

@Dao
interface RecentActivityDao {
    @Query("SELECT * FROM recent_activity ORDER BY timestampMs DESC LIMIT 20")
    fun observeRecent(): Flow<List<RecentActivityEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun record(item: RecentActivityEntity)

    @Query("DELETE FROM recent_activity")
    suspend fun clearAll()
}

@Database(
    entities = [NoteEntity::class, RecentActivityEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class DeskOsDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun recentActivityDao(): RecentActivityDao

    companion object {
        @Volatile
        private var instance: DeskOsDatabase? = null

        fun getInstance(context: Context): DeskOsDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DeskOsDatabase::class.java,
                    "deskostv.db",
                ).fallbackToDestructiveMigration(true).build().also { instance = it }
            }
    }
}
