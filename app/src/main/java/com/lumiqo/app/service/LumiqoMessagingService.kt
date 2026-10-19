package com.lumiqo.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.lumiqo.app.MainActivity
import com.lumiqo.app.R
import com.lumiqo.app.data.LumiqoRepository
import com.lumiqo.app.model.Notification
import java.util.UUID

class LumiqoMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        // 1. Extract payload fields
        val notificationId = remoteMessage.data["notificationId"] 
            ?: remoteMessage.messageId 
            ?: UUID.randomUUID().toString()

        val title = remoteMessage.notification?.title 
            ?: remoteMessage.data["title"] 
            ?: "Lumiqo Update"

        val message = remoteMessage.notification?.body 
            ?: remoteMessage.data["body"] 
            ?: remoteMessage.data["message"] 
            ?: ""

        val type = remoteMessage.data["type"] ?: "Info"
        val route = remoteMessage.data["route"] ?: remoteMessage.data["destination"]
        val imageUrl = remoteMessage.notification?.imageUrl?.toString() ?: remoteMessage.data["imageUrl"]

        if (title.isBlank() && message.isBlank()) {
            return
        }

        // 2. Persist to Room database so in-app Notification screen is updated
        LumiqoRepository.addNotification(
            Notification(
                id = notificationId,
                title = title,
                message = message,
                timestampMs = System.currentTimeMillis(),
                type = type,
                isRead = false,
                route = route,
                imageUrl = imageUrl
            )
        )

        // 3. Show system notification
        showSystemNotification(notificationId, title, message, route)
    }

    private fun showSystemNotification(id: String, title: String, message: String, route: String?) {
        val channelId = "lumiqo_notifications"
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Lumiqo Notifications",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "General Lumiqo app updates, reading stats, and announcements"
            }
            notificationManager.createNotificationChannel(channel)
        }

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("notification_id", id)
            if (!route.isNull_or_blank()) {
                putExtra("notification_route", route)
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notificationBuilder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)

        notificationManager.notify(id.hashCode(), notificationBuilder.build())
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("LumiqoFCM", "New FCM token generated: $token")
        // Automatically subscribe to general announcements topic
        try {
            FirebaseMessaging.getInstance().subscribeToTopic("lumiqo_all")
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

private fun String?.isNull_or_blank(): Boolean = this == null || this.trim().isEmpty()
