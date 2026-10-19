package com.lumiqo.app.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface PdfDao {
    @Query("SELECT * FROM pdf_files ORDER BY lastAccessed DESC")
    fun getAllFiles(): Flow<List<PdfFileEntity>>

    @Query("SELECT * FROM pdf_files")
    suspend fun getAllFilesList(): List<PdfFileEntity>

    @Query("SELECT * FROM pdf_files WHERE isFavorite = 1 ORDER BY name ASC")
    fun getFavoriteFiles(): Flow<List<PdfFileEntity>>

    @Query("SELECT * FROM pdf_files ORDER BY lastAccessed DESC LIMIT 10")
    fun getRecentFiles(): Flow<List<PdfFileEntity>>

    @Query("SELECT * FROM pdf_files WHERE id = :id")
    suspend fun getFileById(id: String): PdfFileEntity?

    @Query("SELECT * FROM pdf_files WHERE uri = :uri LIMIT 1")
    suspend fun getFileByUri(uri: String): PdfFileEntity?

    @Query("SELECT * FROM pdf_files WHERE name = :name AND sizeMb = :sizeMb LIMIT 1")
    suspend fun getFileByNameAndSize(name: String, sizeMb: Double): PdfFileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFile(file: PdfFileEntity)

    @Update
    suspend fun updateFile(file: PdfFileEntity)

    @Delete
    suspend fun deleteFile(file: PdfFileEntity)

    @Query("DELETE FROM pdf_files WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM pdf_files WHERE id LIKE 'd%'")
    suspend fun deleteDummyFiles()

    @Query("DELETE FROM pdf_files WHERE rowid NOT IN (SELECT MIN(rowid) FROM pdf_files GROUP BY name, sizeMb)")
    suspend fun removeDuplicates()
}
