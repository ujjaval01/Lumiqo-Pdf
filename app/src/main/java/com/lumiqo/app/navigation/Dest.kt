package com.lumiqo.app.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Dest(val route: String) {
    data object Splash : Dest("splash")
    data object Permission : Dest("permission")
    data object Home : Dest("home")
    data object Favorites : Dest("favorites")
    data object Scan : Dest("scan")
    data object Library : Dest("library")
    data object Tools : Dest("tools")
    data object Settings : Dest("settings")
    data object Pricing : Dest("pricing")
    data object About : Dest("about")
    data object Notifications : Dest("notifications")
    data object Reader : Dest("reader/{fileId}") {
        fun build(fileId: String) = "reader/$fileId"
    }
}

data class BottomNavSpec(
    val dest: Dest,
    val label: String,
    val filledIcon: ImageVector,
    val outlinedIcon: ImageVector
)

val bottomNavItems = listOf(
    BottomNavSpec(Dest.Home, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    BottomNavSpec(Dest.Library, "Library", Icons.Filled.AutoStories, Icons.Outlined.AutoStories),
    BottomNavSpec(Dest.Scan, "Scan", Icons.Filled.DocumentScanner, Icons.Outlined.DocumentScanner),
    BottomNavSpec(Dest.Tools, "Tools", Icons.Filled.Build, Icons.Outlined.Build),
    BottomNavSpec(Dest.Settings, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
)
