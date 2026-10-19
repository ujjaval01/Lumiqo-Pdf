package com.lumiqo.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumiqo.app.data.LumiqoRepository
import com.lumiqo.app.data.StorageOpResult
import com.lumiqo.app.model.PdfFile
import com.lumiqo.app.ui.components.PdfFileGridCard
import com.lumiqo.app.ui.components.PdfFileRow
import com.lumiqo.app.ui.components.SectionHeader
import com.lumiqo.app.ui.theme.LumiqoBlue
import com.lumiqo.app.ui.theme.LumiqoGreen
import com.lumiqo.app.ui.theme.LumiqoOrange
import com.lumiqo.app.ui.theme.LumiqoPurple
import com.lumiqo.app.ui.theme.LumiqoPurpleLight
import com.lumiqo.app.ui.theme.LumiqoRed
import kotlinx.coroutines.launch
import java.util.Calendar

data class AvailableQuickTool(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val color: Color
)

val allEligibleQuickTools = listOf(
    AvailableQuickTool("merge_pdf", "Merge", Icons.AutoMirrored.Filled.MergeType, LumiqoPurple),
    AvailableQuickTool("image_to_pdf", "Scan", Icons.Filled.QrCodeScanner, LumiqoGreen),
    AvailableQuickTool("protect_pdf", "Protect", Icons.Filled.Lock, LumiqoOrange),
    AvailableQuickTool("compress_pdf", "Compress", Icons.Filled.Compress, LumiqoGreen),
    AvailableQuickTool("split_pdf", "Split", Icons.AutoMirrored.Filled.CallSplit, LumiqoOrange),
    AvailableQuickTool("delete_pages", "Delete", Icons.Filled.DeleteSweep, LumiqoRed),
    AvailableQuickTool("extract_pages", "Extract", Icons.Filled.ContentCut, LumiqoBlue),
    AvailableQuickTool("reorder_pages", "Reorder", Icons.Filled.Reorder, LumiqoPurple),
    AvailableQuickTool("unlock_pdf", "Unlock", Icons.Filled.LockOpen, LumiqoOrange),
    AvailableQuickTool("watermark", "Watermark", Icons.Filled.WaterDrop, LumiqoGreen),
    AvailableQuickTool("sign_pdf", "Sign", Icons.Filled.Edit, LumiqoBlue),
    AvailableQuickTool("pdf_to_image", "To Image", Icons.Filled.Image, LumiqoOrange)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onFileClick: (String) -> Unit,
    onSeeAllRecent: () -> Unit,
    onSeeAllFavorites: () -> Unit,
    onToolClick: () -> Unit,
    onPremiumClick: () -> Unit,
    onNotificationClick: () -> Unit
) {
    val context = LocalContext.current
    val continueFile = LumiqoRepository.continueReadingFile()
    val recents = LumiqoRepository.recents()
    val favorites = LumiqoRepository.favorites()
    val scrollState = rememberScrollState()
    
    val dailyGoal by LumiqoRepository.dailyGoalMinutes.collectAsState()
    val todayReadingSeconds by LumiqoRepository.todayReadingSeconds.collectAsState()
    val quickToolsList by LumiqoRepository.quickToolsList.collectAsState()
    
    var selectedFileForMenu by remember { mutableStateOf<PdfFile?>(null) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var showToolsCustomizerDialog by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    var pendingDeleteFileId by remember { mutableStateOf<String?>(null) }

    val deleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
        onResult = { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                pendingDeleteFileId?.let { id ->
                    LumiqoRepository.confirmDeletion(context, id)
                }
            }
            pendingDeleteFileId = null
        }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Fixed Top Header Box
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(top = 12.dp, bottom = 12.dp)
            ) {
                HomeHeader(
                    onNotificationClick = onNotificationClick,
                    onPremiumClick = onPremiumClick
                )
            }
        }

        // Scrollable Content Below Header
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 18.dp)
        ) {
            Spacer(Modifier.height(5.dp))

            // Quick Tools Header & Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Quick Tools",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = { showToolsCustomizerDialog = true }) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = "Customize Quick Tools",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))

            QuickToolsSection(
                selectedToolIds = quickToolsList,
                onToolClick = onToolClick
            )

            Spacer(Modifier.height(24.dp))

            if (continueFile != null) {
                SectionHeader("Continue Reading", "View all", onSeeAllRecent)
                Spacer(Modifier.height(12.dp))
                ContinueReadingCard(continueFile, onFileClick)
                Spacer(Modifier.height(24.dp))
            }

            // Stats Card
            ReadingStatsCard(
                todaySeconds = todayReadingSeconds,
                targetMinutes = dailyGoal,
                onClick = { showGoalDialog = true }
            )
            Spacer(Modifier.height(24.dp))

            SectionHeader("Recent Files", "View all", onSeeAllRecent)
            Spacer(Modifier.height(8.dp))
            Column {
                recents.take(5).forEach { file ->
                    PdfFileRow(
                        file = file,
                        onClick = { onFileClick(file.id) },
                        onFavoriteToggle = { LumiqoRepository.toggleFavorite(file.id) },
                        onMoreClick = { selectedFileForMenu = file }
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            SectionHeader("Favorites", "View all", onSeeAllFavorites)
            Spacer(Modifier.height(12.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(favorites) { file ->
                    PdfFileGridCard(
                        file = file,
                        onClick = { onFileClick(file.id) },
                        modifier = Modifier.width(140.dp)
                    )
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    // Quick Tools Customizer Dialog
    if (showToolsCustomizerDialog) {
        QuickToolsCustomizerDialog(
            currentToolIds = quickToolsList,
            onDismiss = { showToolsCustomizerDialog = false },
            onSave = { newIds ->
                LumiqoRepository.setQuickTools(newIds)
                showToolsCustomizerDialog = false
                Toast.makeText(context, "Quick Tools updated!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Goal Edit Dialog
    if (showGoalDialog) {
        var goalInput by remember { mutableStateOf(dailyGoal.toString()) }
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            icon = {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(LumiqoPurple.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Timer, contentDescription = null, tint = LumiqoPurpleLight, modifier = Modifier.size(28.dp))
                }
            },
            title = { 
                Text(
                    "Set Daily Goal", 
                    color = MaterialTheme.colorScheme.onSurface, 
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                ) 
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "Choose target reading minutes per day:", 
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(10, 15, 30, 45, 60).forEach { mins ->
                            OutlinedButton(
                                onClick = { goalInput = mins.toString() },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (goalInput == mins.toString()) LumiqoPurple.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Text("${mins}m", style = MaterialTheme.typography.labelSmall, fontWeight = if (goalInput == mins.toString()) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = goalInput,
                        onValueChange = { if (it.all { char -> char.isDigit() }) goalInput = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(130.dp),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.headlineMedium.copy(
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold,
                            color = LumiqoPurpleLight
                        ),
                        suffix = { Text("mins", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LumiqoPurple,
                            unfocusedBorderColor = MaterialTheme.colorScheme.surfaceVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val newGoal = goalInput.toIntOrNull() ?: 30
                        LumiqoRepository.setDailyGoal(newGoal)
                        showGoalDialog = false
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LumiqoPurple),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Save Goal", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showGoalDialog = false },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(28.dp)
        )
    }

    // File Options Menu
    selectedFileForMenu?.let { file ->
        ModalBottomSheet(
            onDismissRequest = { selectedFileForMenu = null },
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.onSurfaceVariant) }
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(LumiqoRed.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, null, tint = LumiqoRed, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(file.name, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(20.dp))
                
                MenuAction(
                    icon = if (file.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                    label = if (file.isFavorite) "Remove from favorites" else "Add to favorites",
                    onClick = {
                        LumiqoRepository.toggleFavorite(file.id)
                        selectedFileForMenu = null
                    }
                )
                MenuAction(icon = Icons.Filled.Share, label = "Share file", onClick = {
                    selectedFileForMenu = null
                    if (file.uri != null) {
                        try {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_STREAM, Uri.parse(file.uri))
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share PDF"))
                        } catch (e: Exception) {
                            Toast.makeText(context, "Cannot share this file", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Toast.makeText(context, "Cannot share this file", Toast.LENGTH_SHORT).show()
                    }
                })
                MenuAction(icon = Icons.Filled.Info, label = "File details", onClick = {
                    Toast.makeText(context, "${file.name}\nSize: ${file.sizeMb}MB\nPages: ${file.pageCount}", Toast.LENGTH_LONG).show()
                    selectedFileForMenu = null
                })
                MenuAction(icon = Icons.Filled.Delete, label = "Delete", tint = LumiqoRed, onClick = {
                    val fileToDelete = file
                    selectedFileForMenu = null
                    scope.launch {
                        val res = LumiqoRepository.deleteFileFromStorage(context, fileToDelete)
                        if (res is StorageOpResult.UserConsentRequired) {
                            pendingDeleteFileId = fileToDelete.id
                            deleteLauncher.launch(
                                IntentSenderRequest.Builder(res.intentSender).build()
                            )
                        } else if (res is StorageOpResult.Error) {
                            Toast.makeText(context, "Error: ${res.exception.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                })
            }
        }
    }
}

@Composable
fun QuickToolsCustomizerDialog(
    currentToolIds: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    val selectedIds = remember { mutableStateListOf<String>().apply { addAll(currentToolIds.take(4)) } }
    var warningMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text("Customize Quick Tools", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    "Select exactly 4 quick tools to display on the Home screen:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))

                // Preview Row
                Text("Selected (${selectedIds.size}/4):", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    selectedIds.forEachIndexed { index, id ->
                        val tool = allEligibleQuickTools.find { it.id == id }
                        if (tool != null) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(tool.icon, null, tint = tool.color, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.height(2.dp))
                                    Text(tool.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Row {
                                        if (index > 0) {
                                            IconButton(
                                                onClick = {
                                                    val temp = selectedIds[index]
                                                    selectedIds[index] = selectedIds[index - 1]
                                                    selectedIds[index - 1] = temp
                                                },
                                                modifier = Modifier.size(20.dp)
                                            ) {
                                                Icon(Icons.Filled.KeyboardArrowUp, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                        if (index < selectedIds.size - 1) {
                                            IconButton(
                                                onClick = {
                                                    val temp = selectedIds[index]
                                                    selectedIds[index] = selectedIds[index + 1]
                                                    selectedIds[index + 1] = temp
                                                },
                                                modifier = Modifier.size(20.dp)
                                            ) {
                                                Icon(Icons.Filled.KeyboardArrowDown, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    for (i in selectedIds.size until 4) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                if (warningMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(warningMessage!!, color = LumiqoRed, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(16.dp))

                // List of all eligible tools
                allEligibleQuickTools.forEach { tool ->
                    val isChecked = tool.id in selectedIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                warningMessage = null
                                if (isChecked) {
                                    selectedIds.remove(tool.id)
                                } else {
                                    if (selectedIds.size >= 4) {
                                        warningMessage = "Maximum 4 quick tools allowed. Unselect one first."
                                    } else {
                                        selectedIds.add(tool.id)
                                    }
                                }
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { check ->
                                warningMessage = null
                                if (!check) {
                                    selectedIds.remove(tool.id)
                                } else {
                                    if (selectedIds.size >= 4) {
                                        warningMessage = "Maximum 4 quick tools allowed. Unselect one first."
                                    } else {
                                        selectedIds.add(tool.id)
                                    }
                                }
                            },
                            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(tool.icon, null, tint = tool.color, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(tool.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedIds.size != 4) {
                        warningMessage = "Please select exactly 4 tools."
                        return@Button
                    }
                    onSave(selectedIds.toList())
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Save Tools")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    selectedIds.clear()
                    selectedIds.addAll(LumiqoRepository.defaultQuickTools)
                    warningMessage = null
                }) {
                    Text("Reset Default", color = LumiqoOrange)
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    )
}

@Composable
private fun MenuAction(icon: ImageVector, label: String, tint: Color = Color.Unspecified, onClick: () -> Unit) {
    val finalTint = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurface else tint
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = finalTint.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, color = finalTint, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun HomeHeader(onNotificationClick: () -> Unit, onPremiumClick: () -> Unit) {
    val greeting = when (Calendar.getInstance()[Calendar.HOUR_OF_DAY]) {
        in 0..11 -> "Good Morning"
        in 12..16 -> "Good Afternoon"
        else -> "Good Evening"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                greeting,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Lumiqo Reader",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
        Row {
            IconButton(
                onClick = onNotificationClick,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Icon(Icons.Outlined.Notifications, contentDescription = "Notifications", tint = MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = onPremiumClick,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
            ) {
                Icon(Icons.Filled.WorkspacePremium, contentDescription = "Premium", tint = LumiqoOrange)
            }
        }
    }
}

@Composable
private fun QuickToolsSection(
    selectedToolIds: List<String>,
    onToolClick: () -> Unit
) {
    val displayedTools = remember(selectedToolIds) {
        selectedToolIds.mapNotNull { id -> allEligibleQuickTools.find { it.id == id } }
            .take(4)
            .ifEmpty { allEligibleQuickTools.take(4) }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        displayedTools.forEach { tool ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { onToolClick() }
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(tool.color.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(tool.icon, contentDescription = tool.label, tint = tool.color, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.height(8.dp))
                Text(tool.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun ContinueReadingCard(file: PdfFile, onFileClick: (String) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onFileClick(file.id) },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(MaterialTheme.colorScheme.primary, LumiqoPurpleLight)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    file.name,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Page ${ (file.progressPercent * file.pageCount) / 100 } of ${file.pageCount}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${file.progressPercent}%",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { file.progressPercent / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ReadingStatsCard(
    todaySeconds: Long,
    targetMinutes: Int,
    onClick: () -> Unit
) {
    val activeMins = (todaySeconds / 60L).toInt()
    val targetSeconds = (targetMinutes * 60L).coerceAtLeast(1L)
    val progressFloat = (todaySeconds.toFloat() / targetSeconds.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progressFloat,
        animationSpec = tween(durationMillis = 800)
    )

    val message = when {
        progressFloat >= 1f -> "Daily goal completed! Excellent work."
        progressFloat >= 0.5f -> "${(targetMinutes - activeMins).coerceAtLeast(1)} mins left • Keep it up!"
        else -> "${(targetMinutes - activeMins).coerceAtLeast(1)} mins left • Start reading today!"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Daily Goal", 
                    style = MaterialTheme.typography.labelLarge, 
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "$activeMins / $targetMinutes mins", 
                    style = MaterialTheme.typography.headlineSmall, 
                    fontWeight = FontWeight.ExtraBold, 
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(8.dp))
                Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.size(64.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeWidth = 6.dp,
                    strokeCap = StrokeCap.Round
                )
                Text(
                    "${(animatedProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
