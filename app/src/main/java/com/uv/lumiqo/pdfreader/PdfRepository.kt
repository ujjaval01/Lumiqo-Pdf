package com.uv.lumiqo.pdfreader

import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.File
import java.util.Locale

class PdfRepository(private val context: Context) {

    private val sharedPrefs = context.getSharedPreferences("pdf_prefs", Context.MODE_PRIVATE)

    // Formats file size in bytes to a human-readable string
    fun formatFileSize(sizeInBytes: Long): String {
        if (sizeInBytes <= 0) return "0 Bytes"
        val units = arrayOf("Bytes", "KB", "MB", "GB", "TB")
        val digitGroups = (Math.log10(sizeInBytes.toDouble()) / Math.log10(1024.0)).toInt()
        return String.format(Locale.US, "%.1f %s", sizeInBytes / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
    }

    // Fetches all PDFs from MediaStore, merges them with favorite/recent stats
    fun scanPdfs(): List<PdfModel> {
        val pdfList = PdfScanner.scanPdfs(context)
        val favoriteUris = sharedPrefs.getStringSet("favorites", emptySet()) ?: emptySet()
        
        // Recents map of UriString -> Timestamp
        val recentsMap = getRecentsMap()

        for (pdf in pdfList) {
            pdf.isFavorite = favoriteUris.contains(pdf.uriString)
            pdf.lastReadTime = recentsMap[pdf.uriString] ?: 0L
            pdf.pageCount = sharedPrefs.getInt("pages_${pdf.uriString}", 0)
        }

        return pdfList
    }

    // Resolves and caches PDF page count dynamically
    fun getOrResolvePageCount(pdf: PdfModel): Int {
        val cached = sharedPrefs.getInt("pages_${pdf.uriString}", 0)
        if (cached > 0) return cached

        val count = resolvePageCount(pdf.uriString)
        if (count > 0) {
            sharedPrefs.edit().putInt("pages_${pdf.uriString}", count).apply()
        }
        return count
    }

    private fun resolvePageCount(uriString: String): Int {
        var pfd: android.os.ParcelFileDescriptor? = null
        var renderer: android.graphics.pdf.PdfRenderer? = null
        try {
            pfd = context.contentResolver.openFileDescriptor(Uri.parse(uriString), "r")
            if (pfd != null) {
                renderer = android.graphics.pdf.PdfRenderer(pfd)
                return renderer.pageCount
            }
        } catch (e: Exception) {
            // Ignore
        } finally {
            try {
                renderer?.close()
            } catch (e: Exception) {}
            try {
                pfd?.close()
            } catch (e: Exception) {}
        }
        return 0
    }

    // Toggles favorite status of a PDF
    fun toggleFavorite(uriString: String): Boolean {
        val favorites = sharedPrefs.getStringSet("favorites", emptySet())?.toMutableSet() ?: mutableSetOf()
        val isFav: Boolean
        if (favorites.contains(uriString)) {
            favorites.remove(uriString)
            isFav = false
        } else {
            favorites.add(uriString)
            isFav = true
        }
        sharedPrefs.edit().putStringSet("favorites", favorites).apply()
        return isFav
    }

    // Adds PDF to recents list
    fun addToRecent(uriString: String) {
        val recentsMap = getRecentsMap().toMutableMap()
        recentsMap[uriString] = System.currentTimeMillis()
        saveRecentsMap(recentsMap)
    }

    // Renames a PDF in MediaStore. Returns a PendingIntent if permission is required (Android 10+)
    fun renamePdf(uriString: String, newName: String): PendingIntent? {
        val uri = Uri.parse(uriString)
        val contentResolver = context.contentResolver
        val extension = if (newName.lowercase().endsWith(".pdf")) "" else ".pdf"
        val finalName = newName + extension

        val values = ContentValues().apply {
            put(MediaStore.Files.FileColumns.DISPLAY_NAME, finalName)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                contentResolver.update(uri, values, null, null)
            } catch (securityException: SecurityException) {
                return MediaStore.createWriteRequest(contentResolver, listOf(uri))
            }
        } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
            try {
                contentResolver.update(uri, values, null, null)
            } catch (securityException: SecurityException) {
                if (securityException is android.app.RecoverableSecurityException) {
                    return securityException.userAction.actionIntent
                } else {
                    throw securityException
                }
            }
        } else {
            contentResolver.update(uri, values, null, null)
        }
        return null
    }

    // Deletes a PDF from MediaStore. Returns a PendingIntent if permission is required (Android 10+)
    fun deletePdf(uriString: String): PendingIntent? {
        val uri = Uri.parse(uriString)
        val contentResolver = context.contentResolver

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return MediaStore.createDeleteRequest(contentResolver, listOf(uri))
        } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
            try {
                contentResolver.delete(uri, null, null)
            } catch (securityException: SecurityException) {
                if (securityException is android.app.RecoverableSecurityException) {
                    return securityException.userAction.actionIntent
                } else {
                    throw securityException
                }
            }
        } else {
            contentResolver.delete(uri, null, null)
        }
        return null
    }

    // Helper functions for Recents
    private fun getRecentsMap(): Map<String, Long> {
        val recentsStr = sharedPrefs.getString("recents", "") ?: ""
        if (recentsStr.isEmpty()) return emptyMap()

        val map = mutableMapOf<String, Long>()
        val lines = recentsStr.split("\n")
        for (line in lines) {
            val parts = line.split("|")
            if (parts.size == 2) {
                val uri = parts[0]
                val timestamp = parts[1].toLongOrNull() ?: 0L
                map[uri] = timestamp
            }
        }
        return map
    }

    private fun saveRecentsMap(map: Map<String, Long>) {
        val sb = StringBuilder()
        for ((uri, ts) in map) {
            sb.append(uri).append("|").append(ts).append("\n")
        }
        sharedPrefs.edit().putString("recents", sb.toString().trim()).apply()
    }
}
