package com.lumiqo.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import com.lumiqo.app.data.StorageOpResult
import kotlinx.coroutines.launch
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.lumiqo.app.data.LumiqoRepository
import com.lumiqo.app.model.PdfFile
import com.lumiqo.app.ui.components.PdfFileRow
import com.lumiqo.app.ui.theme.*

private enum class LibraryTab { ALL, FOLDERS, FAVORITES, RECENTS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onFileClick: (String) -> Unit,
    onAddClick: () -> Unit,
    initialTab: String = "ALL"
) {
    var tab by remember(initialTab) {
        mutableStateOf(
            if (initialTab == "FAVORITES") LibraryTab.FAVORITES else LibraryTab.ALL
        )
    }
    var query by remember { mutableStateOf("") }
    var selectedFile by remember { mutableStateOf<PdfFile?>(null) }
    var renameTarget by remember { mutableStateOf<PdfFile?>(null) }
    var renameText by remember { mutableStateOf("") }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        LumiqoRepository.scanFiles(context)
    }

    var pendingDeleteFileId by remember { mutableStateOf<String?>(null) }
    var pendingRenameFileId by remember { mutableStateOf<String?>(null) }
    var pendingRenameNewName by remember { mutableStateOf<String?>(null) }

    val deleteLauncher = rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult(),
        onResult = { result ->
            if (result.resultCode == android.app.Activity.RESULT_OK) {
                pendingDeleteFileId?.let { id ->
                    LumiqoRepository.confirmDeletion(context, id)
                }
            }
            pendingDeleteFileId = null
        }
    )

    val renameLauncher = rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult(),
        onResult = { result ->
            if (result.resultCode == android.app.Activity.RESULT_OK) {
                val id = pendingRenameFileId
                val newName = pendingRenameNewName
                if (id != null && newName != null) {
                    LumiqoRepository.confirmRename(context, id, newName)
                }
            }
            pendingRenameFileId = null
            pendingRenameNewName = null
        }
    )

    val allFiles = LumiqoRepository.files
    val visibleFiles = remember(tab, query, allFiles) {
        val base = when (tab) {
            LibraryTab.ALL -> allFiles
            LibraryTab.FOLDERS -> allFiles
            LibraryTab.FAVORITES -> allFiles.filter { it.isFavorite }
            LibraryTab.RECENTS -> LumiqoRepository.recents()
        }
        if (query.isBlank()) base else base.filter { it.name.contains(query, ignoreCase = true) }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(16.dp))
            Text("Library", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search files", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    cursorColor = MaterialTheme.colorScheme.primary,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LibraryChip("All Files", tab == LibraryTab.ALL) { tab = LibraryTab.ALL }
                LibraryChip("Folders", tab == LibraryTab.FOLDERS) { tab = LibraryTab.FOLDERS }
                LibraryChip("Favorites", tab == LibraryTab.FAVORITES) { tab = LibraryTab.FAVORITES }
                LibraryChip("Recents", tab == LibraryTab.RECENTS) { tab = LibraryTab.RECENTS }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "${visibleFiles.size} file${if (visibleFiles.size == 1) "" else "s"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))

            if (visibleFiles.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No files found", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 90.dp)) {
                    items(visibleFiles, key = { it.id }) { file ->
                        PdfFileRow(
                            file = file,
                            onClick = { onFileClick(file.id) },
                            onFavoriteToggle = { LumiqoRepository.toggleFavorite(file.id) },
                            onMoreClick = { selectedFile = file }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onAddClick,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = Color.White,
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp).padding(bottom = 8.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Add file")
        }
    }

    // File options bottom sheet
    selectedFile?.let { file ->
        ModalBottomSheet(onDismissRequest = { selectedFile = null }, containerColor = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                Text(file.name, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Spacer(Modifier.height(16.dp))
                SheetAction(
                    icon = if (file.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                    label = if (file.isFavorite) "Remove from favorites" else "Add to favorites",
                    tint = LumiqoOrange
                ) {
                    LumiqoRepository.toggleFavorite(file.id)
                    selectedFile = null
                }
                SheetAction(icon = Icons.Filled.Edit, label = "Rename", tint = LumiqoBlue) {
                    renameTarget = file
                    renameText = file.name.removeSuffix(".pdf")
                    selectedFile = null
                }
                SheetAction(icon = Icons.Filled.Delete, label = "Delete", tint = LumiqoRed) {
                    val fileToDelete = file
                    selectedFile = null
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
                }
            }
        }
    }

    // Rename dialog
    renameTarget?.let { file ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Rename file", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val fileToRename = file
                    val newName = "${renameText.trim()}.pdf"
                    renameTarget = null
                    if (renameText.isNotBlank()) {
                        scope.launch {
                            val res = LumiqoRepository.renameFileInStorage(context, fileToRename, newName)
                            if (res is StorageOpResult.UserConsentRequired) {
                                pendingRenameFileId = fileToRename.id
                                pendingRenameNewName = newName
                                renameLauncher.launch(
                                    IntentSenderRequest.Builder(res.intentSender).build()
                                )
                            } else if (res is StorageOpResult.Error) {
                                Toast.makeText(context, "Error: ${res.exception.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }) { Text("Save", color = MaterialTheme.colorScheme.primary) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        )
    }
}

@Composable
private fun LibraryChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        onClick = onClick
    ) {
        Text(
            label,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun SheetAction(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge)
    }
}
