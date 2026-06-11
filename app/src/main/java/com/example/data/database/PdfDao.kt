package com.example.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface PdfDao {
    // Favorites
    @Query("SELECT * FROM favorites ORDER BY title ASC")
    fun getFavorites(): Flow<List<FavoritePdf>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(favorite: FavoritePdf)

    @Query("DELETE FROM favorites WHERE filePath = :filePath")
    suspend fun deleteFavorite(filePath: String)

    @Query("SELECT COUNT(*) > 0 FROM favorites WHERE filePath = :filePath")
    fun isFavoriteFlow(filePath: String): Flow<Boolean>

    @Query("SELECT COUNT(*) > 0 FROM favorites WHERE filePath = :filePath")
    suspend fun isFavoriteDirect(filePath: String): Boolean

    // Recents
    @Query("SELECT * FROM recents ORDER BY lastAccessed DESC LIMIT 50")
    fun getRecents(): Flow<List<RecentPdf>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecent(recent: RecentPdf)

    @Query("DELETE FROM recents WHERE filePath = :filePath")
    suspend fun deleteRecent(filePath: String)

    @Query("DELETE FROM recents")
    suspend fun clearRecents()

    // Bookmarks
    @Query("SELECT * FROM bookmarks WHERE filePath = :filePath ORDER BY pageNumber ASC")
    fun getBookmarks(filePath: String): Flow<List<PdfBookmark>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: PdfBookmark)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: Long)

    // Settings
    @Query("SELECT * FROM settings WHERE name = :name")
    suspend fun getSetting(name: String): AppSetting?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSetting(setting: AppSetting)
}
