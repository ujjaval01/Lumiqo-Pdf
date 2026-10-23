package com.lumiqo.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Brightness7
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StarRate
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumiqo.app.data.LumiqoRepository
import com.lumiqo.app.ui.theme.LumiqoRed
import kotlin.math.round

@Composable
fun SettingsScreen(onAboutClick: () -> Unit) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    val currentTheme by LumiqoRepository.themeOption.collectAsState()
    val readingDirection by LumiqoRepository.readingDirection.collectAsState()
    val pageViewOption by LumiqoRepository.pageViewOption.collectAsState()
    val keepScreenOn by LumiqoRepository.keepScreenOn.collectAsState()

    val alwaysAskSaveLocation by LumiqoRepository.alwaysAskSaveLocation.collectAsState()
    val customSavePath by LumiqoRepository.customSavePath.collectAsState()

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                val folderName = treeUri.lastPathSegment?.substringAfterLast(":")?.takeIf { it.isNotEmpty() } ?: "Custom Folder"
                LumiqoRepository.setCustomSaveLocation("Documents/$folderName", treeUri.toString())
                Toast.makeText(context, "Default save folder set: $folderName", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                val folderName = treeUri.lastPathSegment?.substringAfterLast(":")?.takeIf { it.isNotEmpty() } ?: "Custom Folder"
                LumiqoRepository.setCustomSaveLocation("Documents/$folderName", treeUri.toString())
                Toast.makeText(context, "Default save folder set: $folderName", Toast.LENGTH_SHORT).show()
            }
        }
    }

    var langMenu by remember { mutableStateOf(false) }
    var pageViewMenu by remember { mutableStateOf(false) }
    var directionMenu by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var showWhatsNew by remember { mutableStateOf(false) }
    var showClearCacheConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(scrollState)
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Text(
            "Settings",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(20.dp))

        SettingsGroup("Display & Personalization") {
            ThemeSegmentedRow(
                currentTheme = currentTheme,
                onThemeSelected = { LumiqoRepository.setTheme(it) }
            )
            SettingsDivider()
            SettingsRow(Icons.Filled.Language, "Language", "English") { langMenu = true }
        }

        if (langMenu) {
            AlertDialog(
                onDismissRequest = { langMenu = false },
                title = { Text("Coming Soon", color = MaterialTheme.colorScheme.onSurface) },
                text = { Text("Multi-language support is being developed and will be available in the next major update.", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                confirmButton = {
                    TextButton(onClick = { langMenu = false }) { Text("Got it", color = MaterialTheme.colorScheme.primary) }
                },
                containerColor = MaterialTheme.colorScheme.surface
            )
        }

        Spacer(Modifier.height(24.dp))

        SettingsGroup("Storage & Save Location") {
            SettingsSwitchRow(
                icon = Icons.Filled.FolderOpen,
                label = "Always Ask Where to Save",
                checked = alwaysAskSaveLocation
            ) {
                LumiqoRepository.setAlwaysAskSaveLocation(it)
            }
            SettingsDivider()
            SettingsRow(
                icon = Icons.Filled.Folder,
                label = "Default Save Folder",
                value = customSavePath
            ) {
                folderPickerLauncher.launch(null)
            }
        }

        Spacer(Modifier.height(24.dp))

        SettingsGroup("Reading Preferences") {
            SettingsRow(Icons.Filled.ViewColumn, "Default Page View", pageViewOption) { pageViewMenu = true }
            SettingsDropdownAnchor(pageViewMenu, { pageViewMenu = false }, listOf("Fit Width", "Fit Page", "Original Size")) {
                LumiqoRepository.setPageViewOption(it); pageViewMenu = false
            }
            SettingsDivider()
            SettingsRow(Icons.Filled.SwapVert, "Reading Direction", readingDirection) { directionMenu = true }
            SettingsDropdownAnchor(directionMenu, { directionMenu = false }, listOf("Vertical", "Horizontal")) {
                LumiqoRepository.setReadingDirection(it); directionMenu = false
            }
            SettingsDivider()
            SettingsSwitchRow(Icons.Filled.Brightness7, "Keep Screen On", keepScreenOn) {
                LumiqoRepository.setKeepScreenOn(it)
            }
        }

        Spacer(Modifier.height(24.dp))

        SettingsGroup("Data & Storage") {
            SettingsRow(
                Icons.Filled.CleaningServices,
                "Clear Cache",
                "${roundTo1(LumiqoRepository.cacheSizeMb.value)} MB"
            ) { showClearCacheConfirm = true }
            SettingsDivider()
            SettingsRow(Icons.Filled.Backup, "Backup & Restore", "Cloud sync") {
                Toast.makeText(context, "Cloud sync is a premium feature", Toast.LENGTH_SHORT).show()
            }
        }

        Spacer(Modifier.height(24.dp))

        SettingsGroup("Support") {
            SettingsRow(Icons.Filled.StarRate, "Rate Lumiqo", "Support us") {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.lumiqo.app"))
                try { context.startActivity(intent) } catch (e: Exception) {
                    Toast.makeText(context, "Play Store not found", Toast.LENGTH_SHORT).show()
                }
            }
            SettingsDivider()
            SettingsRow(Icons.Filled.Share, "Share App", "") {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "Check out Lumiqo, the ultimate PDF reader: https://lumiqo.app")
                }
                context.startActivity(Intent.createChooser(intent, "Share via"))
            }
            SettingsDivider()
            SettingsRow(Icons.Filled.Feedback, "Send Feedback", "ujvl.dev@gmail.com") {
                val intent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("mailto:ujvl.dev@gmail.com")
                    putExtra(Intent.EXTRA_SUBJECT, "Lumiqo Feedback")
                }
                try { context.startActivity(intent) } catch (e: Exception) {
                    Toast.makeText(context, "Email app not found", Toast.LENGTH_SHORT).show()
                }
            }
            SettingsDivider()
            SettingsRow(Icons.AutoMirrored.Filled.HelpOutline, "Help Center", "FAQs") {
                showHelp = true
            }
        }

        Spacer(Modifier.height(24.dp))

        SettingsGroup("Legal") {
            SettingsRow(Icons.Filled.PrivacyTip, "Privacy Policy", "") {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://lumiqoo.vercel.app/privacy.html"))
                context.startActivity(intent)
            }
            SettingsDivider()
            SettingsRow(Icons.Filled.Gavel, "Terms & Conditions", "") {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://lumiqoo.vercel.app/terms.html"))
                context.startActivity(intent)
            }
            SettingsDivider()
            SettingsRow(Icons.Filled.Code, "Open Source Licenses", "") {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://lumiqoo.vercel.app/licenses.html"))
                context.startActivity(intent)
            }
        }

        Spacer(Modifier.height(24.dp))

        SettingsGroup("About") {
            SettingsRow(Icons.Filled.Info, "About Lumiqo", "v1.0.0") { onAboutClick() }
            SettingsDivider()
            SettingsRow(Icons.Filled.NewReleases, "What's New", "") { showWhatsNew = true }
        }

        Spacer(Modifier.height(32.dp))

        // Reset section
        Button(
            onClick = { Toast.makeText(context, "Settings reset to defaults", Toast.LENGTH_SHORT).show() },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = LumiqoRed, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text("Reset to Defaults", color = LumiqoRed, fontWeight = FontWeight.SemiBold)
        }

        Spacer(Modifier.height(110.dp))
    }

    if (showClearCacheConfirm) {
        AlertDialog(
            onDismissRequest = { showClearCacheConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Clear cache?", color = MaterialTheme.colorScheme.onSurface) },
            text = { Text("This will free up ${roundTo1(LumiqoRepository.cacheSizeMb.value)} MB of cached thumbnails and temp data. This action cannot be undone.", color = MaterialTheme.colorScheme.onSurfaceVariant) },
            confirmButton = {
                TextButton(onClick = { LumiqoRepository.clearCache(); showClearCacheConfirm = false }) {
                    Text("Clear", color = LumiqoRed)
                }
            },
            dismissButton = { TextButton(onClick = { showClearCacheConfirm = false }) { Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        )
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.HelpOutline, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text("Help Center", color = MaterialTheme.colorScheme.onSurface)
                }
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    HelpItem("How do I open a PDF?", "Select a PDF from your device storage using the '+' button in the Library.")
                    HelpItem("Why can't I find my PDF?", "Ensure storage permission is granted to the app in Android Settings.")
                    HelpItem("How do I add favorites?", "Tap the star icon on any file row or while viewing a PDF.")
                    HelpItem("How do I enable dark mode?", "Go to Settings > Display & Personalization > Theme and select 'Dark'.")

                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))
                    Spacer(Modifier.height(16.dp))

                    Text("App Info", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    AppInfoRow("Package", "com.lumiqo.app")
                    AppInfoRow("Version", "1.0.0")
                    AppInfoRow("Build", "1")
                    AppInfoRow("OS Version", "Android ${Build.VERSION.RELEASE}")
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelp = false }) {
                    Text("Close", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (showWhatsNew) {
        AlertDialog(
            onDismissRequest = { showWhatsNew = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("What's New", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column {
                    Text("Version 1.0.0", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    Text("• Initial Release", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("• Fast PDF Viewing", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("• Favorites Support", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("• Recent Files", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("• Dark Theme", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(onClick = { showWhatsNew = false }) {
                    Text("Awesome", color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }
}

@Composable
private fun ThemeSegmentedRow(
    currentTheme: String,
    onThemeSelected: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Palette,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(16.dp))
        Text(
            text = "Theme",
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )

        // 3-Button Segmented Control: Left = Dark, Mid = System, Right = Light
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.clip(RoundedCornerShape(50))
        ) {
            Row(
                modifier = Modifier.padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Button: Dark
                ThemeSegmentButton(
                    label = "Dark",
                    icon = Icons.Filled.DarkMode,
                    selected = currentTheme == "Dark",
                    onClick = { onThemeSelected("Dark") }
                )

                // Middle Button: System
                ThemeSegmentButton(
                    label = "System",
                    icon = Icons.Filled.BrightnessAuto,
                    selected = currentTheme == "System",
                    onClick = { onThemeSelected("System") }
                )

                // Right Button: Light
                ThemeSegmentButton(
                    label = "Light",
                    icon = Icons.Filled.LightMode,
                    selected = currentTheme == "Light",
                    onClick = { onThemeSelected("Light") }
                )
            }
        }
    }
}

@Composable
private fun ThemeSegmentButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "segmentBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "segmentContent"
    )

    Surface(
        shape = RoundedCornerShape(50),
        color = bgColor,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun HelpItem(question: String, answer: String) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(question, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(answer, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AppInfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
        Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

private fun roundTo1(v: Double): Double = round(v * 10) / 10.0

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(
            title,
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 4.dp)
        )
        Spacer(Modifier.height(10.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    }
}

@Composable
private fun SettingsRow(icon: ImageVector, label: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(16.dp))
        Text(label, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (value.isNotEmpty()) {
            Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.width(8.dp))
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SettingsSwitchRow(icon: ImageVector, label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(16.dp))
        Text(label, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.1f), thickness = 0.8.dp, modifier = Modifier.padding(horizontal = 18.dp))
}

@Composable
private fun SettingsDropdownAnchor(
    expanded: Boolean,
    onDismiss: () -> Unit,
    options: List<String>,
    onSelect: (String) -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.background(MaterialTheme.colorScheme.surface).width(200.dp)
    ) {
        options.forEach { option ->
            DropdownMenuItem(
                text = { Text(option, color = MaterialTheme.colorScheme.onSurface) },
                onClick = { onSelect(option) }
            )
        }
    }
}
