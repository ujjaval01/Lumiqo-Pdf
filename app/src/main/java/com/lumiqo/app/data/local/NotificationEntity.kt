package com.lumiqo.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.lumiqo.app.model.Notification

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val message: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val type: String = "Info",
    val isRead: Boolean = false,
    val route: String? = null,
    val imageUrl: String? = null
)

fun NotificationEntity.toModel(): Notification = Notification(
    id = id,
    title = title,
    message = message,
    timestampMs = timestampMs,
    type = type,
    isRead = isRead,
    route = route,
    imageUrl = imageUrl
)

fun Notification.toEntity(): NotificationEntity = NotificationEntity(
    id = id,
    title = title,
    message = message,
    timestampMs = timestampMs,
    type = type,
    isRead = isRead,
    route = route,
    imageUrl = imageUrl
)
