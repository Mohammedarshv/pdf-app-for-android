package com.example.data.model

data class PdfFileModel(
    val title: String,
    val filePath: String,
    val size: Long,
    val lastModified: Long,
    val pageCount: Int = 0,
    val isFavorite: Boolean = false,
    val isLocked: Boolean = false,
    val userPasscode: String? = null // For simulated password protection
)
