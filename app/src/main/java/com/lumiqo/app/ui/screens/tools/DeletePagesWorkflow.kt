package com.lumiqo.app.ui.screens.tools

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lumiqo.app.data.LumiqoRepository
import com.lumiqo.app.getFileMetadata
import com.lumiqo.app.service.PdfService
import com.lumiqo.app.ui.theme.LumiqoRed
import com.lumiqo.app.util.PageRangeParser
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeletePagesWorkflow(
    sourceUri: Uri,
    onBack: () -> Unit,
    onOpenInReader: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val alwaysAskSaveLocation by LumiqoRepository.alwaysAskSaveLocation.collectAsState()

    var fileName by remember { mutableStateOf(PdfService.getFileName(context, sourceUri)) }
    var totalPages by remember { mutableIntStateOf(0) }
    val selectedToDelete = remember { mutableStateListOf<Int>() }
    var rangeText by remember { mutableStateOf("") }
    var outputFileName by remember { mutableStateOf(fileName.removeSuffix(".pdf") + "_deleted.pdf") }

    var isProcessing by remember { mutableStateOf(false) }
    var resultUri by remember { mutableStateOf<Uri?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(sourceUri) {
        totalPages = PdfService.getPageCount(context, sourceUri)
    }

    fun executeDelete(destinationUri: Uri? = null) {
        if (selectedToDelete.isEmpty()) {
            Toast.makeText(context, "Select at least 1 page to delete", Toast.LENGTH_SHORT).show()
            return
        }
        if (selectedToDelete.size >= totalPages) {
            Toast.makeText(context, "Cannot delete all pages", Toast.LENGTH_SHORT).show()
            return
        }

        scope.launch {
            isProcessing = true
            val output = PdfService.deletePages(context, sourceUri, selectedToDelete.toSet(), outputFileName)
            
            if (output != null && destinationUri != null) {
                val tempFile = File(context.cacheDir, "temp_delete_copy_${System.currentTimeMillis()}.pdf")
                context.contentResolver.openInputStream(output)?.use { input ->
                    tempFile.outputStream().use { out -> input.copyTo(out) }
                }
                PdfService.saveTempFileToUri(context, tempFile, destinationUri)
                val metadata = getFileMetadata(context, destinationUri)
                LumiqoRepository.addFile(metadata)
                isProcessing = false
                resultUri = destinationUri
            } else if (output != null) {
                val metadata = getFileMetadata(context, output)
                LumiqoRepository.addFile(metadata)
                isProcessing = false
                resultUri = output
            } else {
                isProcessing = false
                Toast.makeText(context, "Failed to delete pages.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
        if (destUri != null) {
            executeDelete(destUri)
        }
    }

    if (resultUri != null) {
        ToolResultScreen(
            title = "Delete Pages Complete",
            message = "Successfully removed ${selectedToDelete.size} pages. ${totalPages - selectedToDelete.size} pages remain.",
            outputUris = listOf(resultUri!!),
            onDone = onBack,
            onOpenInReader = { uri ->
                val metadata = getFileMetadata(context, uri)
                LumiqoRepository.addFile(metadata)
                onOpenInReader(metadata.id)
            }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Delete Pages", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onSurface)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp)
            ) {
                // Info Summary Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = LumiqoRed, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(fileName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            val remaining = (totalPages - selectedToDelete.size).coerceAtLeast(0)
                            Text(
                                "Deleting ${selectedToDelete.size} of $totalPages pages ($remaining remaining)",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (remaining == 0) LumiqoRed else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Toolbar Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            selectedToDelete.clear()
                            for (i in 0 until totalPages) selectedToDelete.add(i)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Select All")
                    }

                    OutlinedButton(
                        onClick = { selectedToDelete.clear() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Clear")
                    }

                    OutlinedButton(
                        onClick = {
                            val current = selectedToDelete.toSet()
                            selectedToDelete.clear()
                            for (i in 0 until totalPages) {
                                if (i !in current) selectedToDelete.add(i)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Invert")
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Manual Range Text Box
                OutlinedTextField(
                    value = rangeText,
                    onValueChange = { input ->
                        rangeText = input
                        if (input.isBlank()) {
                            validationError = null
                        } else {
                            val parsed = PageRangeParser.parsePageNumbers(input, totalPages)
                            if (parsed.isSuccess) {
                                validationError = null
                                selectedToDelete.clear()
                                selectedToDelete.addAll(parsed.getOrThrow())
                            } else {
                                validationError = parsed.exceptionOrNull()?.message
                            }
                        }
                    },
                    label = { Text("Page Numbers to Delete (e.g. 2, 5-7)") },
                    placeholder = { Text("2, 5-7") },
                    isError = validationError != null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    )
                )

                if (validationError != null) {
                    Text(validationError!!, color = LumiqoRed, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                }

                Spacer(Modifier.height(12.dp))

                if (selectedToDelete.size >= totalPages && totalPages > 0) {
                    Text(
                        "Cannot delete all pages from the document.",
                        color = LumiqoRed,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Page Thumbnails Grid
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 100.dp)
                ) {
                    items(totalPages) { pageIdx ->
                        val isMarked = pageIdx in selectedToDelete
                        PageThumbnailCard(
                            sourceUri = sourceUri,
                            pageIndex = pageIdx,
                            isSelected = isMarked,
                            badgeColor = if (isMarked) LumiqoRed else MaterialTheme.colorScheme.primary,
                            badgeText = if (isMarked) "DELETE" else "Page ${pageIdx + 1}",
                            onClick = {
                                if (isMarked) selectedToDelete.remove(pageIdx)
                                else selectedToDelete.add(pageIdx)
                            }
                        )
                    }
                }
            }

            // Bottom Action Bar
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 12.dp
            ) {
                Button(
                    onClick = {
                        if (alwaysAskSaveLocation) {
                            createDocumentLauncher.launch(outputFileName)
                        } else {
                            executeDelete(null)
                        }
                    },
                    enabled = selectedToDelete.isNotEmpty() && selectedToDelete.size < totalPages && !isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LumiqoRed)
                ) {
                    Text("Delete ${selectedToDelete.size} Pages", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }

            if (isProcessing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(16.dp))
                            Text("Generating new PDF...", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PageThumbnailCard(
    sourceUri: Uri,
    pageIndex: Int,
    isSelected: Boolean,
    badgeColor: Color,
    badgeText: String,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    var bitmap by remember(sourceUri, pageIndex) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(sourceUri, pageIndex) { mutableStateOf(true) }

    LaunchedEffect(sourceUri, pageIndex) {
        bitmap = PdfService.renderThumbnail(context, sourceUri, pageIndex)
        isLoading = false
    }

    Box(
        modifier = Modifier
            .aspectRatio(0.72f)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = if (isSelected) badgeColor else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = badgeText,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.primary)
        } else {
            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = LumiqoRed)
        }

        if (isSelected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(badgeColor.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteSweep,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        // Badge at bottom
        Surface(
            color = badgeColor,
            shape = RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            Text(
                text = badgeText,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(vertical = 4.dp),
                textAlign = TextAlign.Center
            )
        }
    }
}
