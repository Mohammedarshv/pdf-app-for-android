package com.example.data.repository

import android.content.Context
import com.example.data.database.*
import com.example.data.model.PdfFileModel
import com.example.utils.PdfUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class PdfRepository(private val pdfDao: PdfDao) {

    // Database flows mapping Room content
    val favorites: Flow<List<FavoritePdf>> = pdfDao.getFavorites()
    val recents: Flow<List<RecentPdf>> = pdfDao.getRecents()

    fun getBookmarks(filePath: String): Flow<List<PdfBookmark>> = pdfDao.getBookmarks(filePath)

    suspend fun insertFavorite(favorite: FavoritePdf) = withContext(Dispatchers.IO) {
        pdfDao.insertFavorite(favorite)
    }

    suspend fun deleteFavorite(filePath: String) = withContext(Dispatchers.IO) {
        pdfDao.deleteFavorite(filePath)
    }

    fun isFavoriteFlow(filePath: String): Flow<Boolean> = pdfDao.isFavoriteFlow(filePath)

    suspend fun isFavoriteDirect(filePath: String): Boolean = withContext(Dispatchers.IO) {
        pdfDao.isFavoriteDirect(filePath)
    }

    suspend fun insertRecent(recent: RecentPdf) = withContext(Dispatchers.IO) {
        pdfDao.insertRecent(recent)
    }

    suspend fun deleteRecent(filePath: String) = withContext(Dispatchers.IO) {
        pdfDao.deleteRecent(filePath)
    }

    suspend fun clearRecents() = withContext(Dispatchers.IO) {
        pdfDao.clearRecents()
    }

    suspend fun insertBookmark(bookmark: PdfBookmark) = withContext(Dispatchers.IO) {
        pdfDao.insertBookmark(bookmark)
    }

    suspend fun deleteBookmark(id: Long) = withContext(Dispatchers.IO) {
        pdfDao.deleteBookmark(id)
    }

    suspend fun getSetting(name: String, defaultValue: String): String = withContext(Dispatchers.IO) {
        pdfDao.getSetting(name)?.value ?: defaultValue
    }

    suspend fun insertSetting(name: String, value: String) = withContext(Dispatchers.IO) {
        pdfDao.insertSetting(AppSetting(name, value))
    }

    /**
     * Scans directories, maps features dynamically, and queries Favorites & Locks status to return complete models.
     */
    suspend fun scanLocalPdfs(context: Context): List<PdfFileModel> = withContext(Dispatchers.IO) {
        PdfUtils.initDefaultPdfs(context) // Ensure samples are live
        val pdfFiles = PdfUtils.scanPdfFiles(context)

        pdfFiles.map { file ->
            val isFav = pdfDao.isFavoriteDirect(file.absolutePath)
            
            // Check passcode setting
            val passcodeSettingKey = "lock_passcode_${file.absolutePath}"
            val savedPasscode = pdfDao.getSetting(passcodeSettingKey)?.value

            val isLockedNew = !savedPasscode.isNullOrEmpty()

            val pageCount = PdfUtils.getPageCount(file)

            PdfFileModel(
                title = file.name,
                filePath = file.absolutePath,
                size = file.length(),
                lastModified = file.lastModified(),
                pageCount = pageCount,
                isFavorite = isFav,
                isLocked = isLockedNew,
                userPasscode = savedPasscode
            )
        }
    }
}
