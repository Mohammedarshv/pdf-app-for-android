package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoritePdf(
    @PrimaryKey val filePath: String,
    val title: String,
    val size: Long,
    val lastModified: Long
)

@Entity(tableName = "recents")
data class RecentPdf(
    @PrimaryKey val filePath: String,
    val title: String,
    val size: Long,
    val lastModified: Long,
    val lastAccessed: Long = System.currentTimeMillis()
)

@Entity(tableName = "bookmarks")
data class PdfBookmark(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val filePath: String,
    val pageNumber: Int,
    val label: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "settings")
data class AppSetting(
    @PrimaryKey val name: String,
    val value: String
)
