package com.lumiqo.app.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PdfFile(
    val id: String,
    val name: String,
    val sizeMb: Double,
    val dateLabel: String,
    val uri: String? = null,
    val pageCount: Int = 1,
    val isFavorite: Boolean = false,
    val progressPercent: Int = 0,
    val folder: String = "All Files"
)

data class ToolItem(
    val title: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val color: androidx.compose.ui.graphics.Color,
    val comingSoon: Boolean = false
)

data class Notification(
    val id: String,
    val title: String,
    val message: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val type: String = "Info", // Info, Update, Offer, Alert
    val isRead: Boolean = false,
    val route: String? = null,
    val imageUrl: String? = null
) {
    fun getFormattedTime(): String {
        val now = System.currentTimeMillis()
        val diffMs = now - timestampMs
        if (diffMs < 0) return "Just now"
        
        val diffSec = diffMs / 1000
        val diffMin = diffSec / 60
        val diffHours = diffMin / 60
        val diffDays = diffHours / 24

        return when {
            diffMin < 1 -> "Just now"
            diffMin < 60 -> "$diffMin min ago"
            diffHours < 24 -> "$diffHours ${if (diffHours == 1L) "hour" else "hours"} ago"
            diffDays < 7 -> "$diffDays ${if (diffDays == 1L) "day" else "days"} ago"
            else -> SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(timestampMs))
        }
    }
}
