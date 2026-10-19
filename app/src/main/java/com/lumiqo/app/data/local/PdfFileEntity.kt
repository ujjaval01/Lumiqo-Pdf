package com.lumiqo.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.lumiqo.app.model.PdfFile

@Entity(tableName = "pdf_files")
data class PdfFileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sizeMb: Double,
    val dateLabel: String,
    val uri: String?,
    val pageCount: Int,
    val isFavorite: Boolean,
    val progressPercent: Int,
    val folder: String,
    val lastAccessed: Long = System.currentTimeMillis()
)

fun PdfFileEntity.toModel() = PdfFile(
    id = id,
    name = name,
    sizeMb = sizeMb,
    dateLabel = dateLabel,
    uri = uri,
    pageCount = pageCount,
    isFavorite = isFavorite,
    progressPercent = progressPercent,
    folder = folder
)

fun PdfFile.toEntity(lastAccessed: Long = System.currentTimeMillis()) = PdfFileEntity(
    id = id,
    name = name,
    sizeMb = sizeMb,
    dateLabel = dateLabel,
    uri = uri,
    pageCount = pageCount,
    isFavorite = isFavorite,
    progressPercent = progressPercent,
    folder = folder,
    lastAccessed = lastAccessed
)
