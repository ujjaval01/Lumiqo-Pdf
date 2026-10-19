package com.lumiqo.app

import com.lumiqo.app.data.local.NotificationEntity
import com.lumiqo.app.data.local.toEntity
import com.lumiqo.app.data.local.toModel
import com.lumiqo.app.model.Notification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationUnitTest {

    @Test
    fun testFormattedTime_justNow() {
        val now = System.currentTimeMillis()
        val notification = Notification(
            id = "n1",
            title = "Test",
            message = "Test message",
            timestampMs = now - 1000 // 1 sec ago
        )
        assertEquals("Just now", notification.getFormattedTime())
    }

    @Test
    fun testFormattedTime_minutesAgo() {
        val now = System.currentTimeMillis()
        val notification = Notification(
            id = "n2",
            title = "Test",
            message = "Test message",
            timestampMs = now - (15 * 60 * 1000) // 15 mins ago
        )
        assertEquals("15 min ago", notification.getFormattedTime())
    }

    @Test
    fun testFormattedTime_hoursAgo() {
        val now = System.currentTimeMillis()
        val notification = Notification(
            id = "n3",
            title = "Test",
            message = "Test message",
            timestampMs = now - (2 * 60 * 60 * 1000) // 2 hours ago
        )
        assertEquals("2 hours ago", notification.getFormattedTime())
    }

    @Test
    fun testReadStateTransitions() {
        val initial = Notification(
            id = "n4",
            title = "Promo",
            message = "New offer available",
            isRead = false
        )
        assertFalse(initial.isRead)

        val readState = initial.copy(isRead = true)
        assertTrue(readState.isRead)

        val unreadState = readState.copy(isRead = false)
        assertFalse(unreadState.isRead)
    }

    @Test
    fun testEntityToModelMapping() {
        val entity = NotificationEntity(
            id = "n5",
            title = "Cloud Backup",
            message = "Your documents were backed up successfully",
            timestampMs = 1700000000000L,
            type = "Update",
            isRead = true,
            route = "settings",
            imageUrl = "https://example.com/icon.png"
        )

        val model = entity.toModel()
        assertEquals("n5", model.id)
        assertEquals("Cloud Backup", model.title)
        assertEquals("Your documents were backed up successfully", model.message)
        assertEquals(1700000000000L, model.timestampMs)
        assertEquals("Update", model.type)
        assertTrue(model.isRead)
        assertEquals("settings", model.route)
        assertEquals("https://example.com/icon.png", model.imageUrl)

        val backToEntity = model.toEntity()
        assertEquals(entity, backToEntity)
    }

    @Test
    fun testRouteValidation() {
        val validRoutes = listOf("home", "library", "tools", "settings", "pricing", "about", "notifications")
        
        fun isValidRoute(route: String?): Boolean {
            if (route.isNullOrBlank()) return false
            return validRoutes.any { route.startsWith(it) } || route.startsWith("reader/")
        }

        assertTrue(isValidRoute("library"))
        assertTrue(isValidRoute("reader/file_123"))
        assertTrue(isValidRoute("pricing"))
        assertFalse(isValidRoute("malicious_external_uri"))
        assertFalse(isValidRoute(null))
        assertFalse(isValidRoute(""))
    }
}
