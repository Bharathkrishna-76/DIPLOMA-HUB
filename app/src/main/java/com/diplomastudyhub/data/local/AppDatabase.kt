package com.diplomastudyhub.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface CachedMaterialDao {
    @Query("SELECT * FROM cached_materials WHERE status = 'PUBLISHED' ORDER BY uploadedAtMillis DESC")
    fun observePublishedMaterials(): Flow<List<CachedMaterialEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CachedMaterialEntity>)

    @Query("DELETE FROM cached_materials")
    suspend fun clearAll()
}

@Dao
interface CachedBookmarkDao {
    @Query("SELECT * FROM cached_bookmarks WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeBookmarksForUser(userId: String): Flow<List<CachedBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CachedBookmarkEntity>)

    @Query("DELETE FROM cached_bookmarks WHERE userId = :userId")
    suspend fun clearForUser(userId: String)

    @Query("DELETE FROM cached_bookmarks WHERE id = :bookmarkId")
    suspend fun deleteById(bookmarkId: String)
}

@Database(
    entities = [CachedMaterialEntity::class, CachedBookmarkEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class DiplomaCacheDatabase : RoomDatabase() {
    abstract fun cachedMaterialDao(): CachedMaterialDao
    abstract fun cachedBookmarkDao(): CachedBookmarkDao

    companion object {
        @Volatile
        private var instance: DiplomaCacheDatabase? = null

        fun getInstance(context: Context): DiplomaCacheDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DiplomaCacheDatabase::class.java,
                    "diploma_study_hub_cache.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
