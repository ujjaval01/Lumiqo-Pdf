package com.lumiqo.app.ui.screens.tools

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lumiqo.app.data.LumiqoRepository
import com.lumiqo.app.getFileMetadata
import com.lumiqo.app.service.PdfService
import com.lumiqo.app.ui.theme.LumiqoBlue
import com.lumiqo.app.ui.theme.LumiqoRed
import com.lumiqo.app.util.PageRangeParser
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtractPagesWorkflow(
    sourceUri: Uri,
    onBack: () -> Unit,
    onOpenInReader: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val alwaysAskSaveLocation by LumiqoRepository.alwaysAskSaveLocation.collectAsState()

    var fileName by remember { mutableStateOf(PdfService.getFileName(context, sourceUri)) }
    var totalPages by remember { mutableIntStateOf(0) }
    val pagesToExtract = remember { mutableStateListOf<Int>() }
    var rangeText by remember { mutableStateOf("") }
    var splitIntoSeparate by remember { mutableStateOf(false) }
    var outputFileName by remember { mutableStateOf(fileName.removeSuffix(".pdf") + "_extracted.pdf") }

    var isProcessing by remember { mutableStateOf(false) }
    var resultUris by remember { mutableStateOf<List<Uri>?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(sourceUri) {
        totalPages = PdfService.getPageCount(context, sourceUri)
    }

    fun executeExtract(destinationUri: Uri? = null) {
        if (pagesToExtract.isEmpty()) {
            Toast.makeText(context, "Select at least 1 page to extract", Toast.LENGTH_SHORT).show()
            return
        }

        scope.launch {
            isProcessing = true
            val created = PdfService.extractPages(context, sourceUri, pagesToExtract, outputFileName, splitIntoSeparate)
            
            if (created.isNotEmpty() && destinationUri != null && !splitIntoSeparate) {
                val tempFile = File(context.cacheDir, "temp_extract_copy_${System.currentTimeMillis()}.pdf")
                context.contentResolver.openInputStream(created.first())?.use { input ->
                    tempFile.outputStream().use { out -> input.copyTo(out) }
                }
                PdfService.saveTempFileToUri(context, tempFile, destinationUri)
                val metadata = getFileMetadata(context, destinationUri)
                LumiqoRepository.addFile(metadata)
                isProcessing = false
                resultUris = listOf(destinationUri)
            } else if (created.isNotEmpty()) {
                created.forEach { uri ->
                    val metadata = getFileMetadata(context, uri)
                    LumiqoRepository.addFile(metadata)
                }
                isProcessing = false
                resultUris = created
            } else {
                isProcessing = false
                Toast.makeText(context, "Failed to extract pages.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
        if (destUri != null) {
            executeExtract(destUri)
        }
    }

    if (resultUris != null) {
        ToolResultScreen(
            title = "Extract Complete",
            message = "Successfully extracted ${pagesToExtract.size} page(s) into ${resultUris!!.size} PDF file(s).",
            outputUris = resultUris!!,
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
                title = { Text("Extract Pages", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold) },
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
                            Text(
                                "Selected ${pagesToExtract.size} of $totalPages pages to extract",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            pagesToExtract.clear()
                            for (i in 0 until totalPages) pagesToExtract.add(i)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Select All")
                    }

                    OutlinedButton(
                        onClick = { pagesToExtract.clear() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Clear")
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Range input box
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
                                pagesToExtract.clear()
                                pagesToExtract.addAll(parsed.getOrThrow())
                            } else {
                                validationError = parsed.exceptionOrNull()?.message
                            }
                        }
                    },
                    label = { Text("Pages to Extract (e.g. 1, 3, 5-8)") },
                    placeholder = { Text("1, 3, 5-8") },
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

                // Separate files option toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Save as separate files", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text("Create 1 PDF file per extracted page", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = splitIntoSeparate,
                        onCheckedChange = { splitIntoSeparate = it }
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Grid View of Page Thumbnails
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 100.dp)
                ) {
                    items(totalPages) { pageIdx ->
                        val isSelected = pageIdx in pagesToExtract
                        PageThumbnailCard(
                            sourceUri = sourceUri,
                            pageIndex = pageIdx,
                            isSelected = isSelected,
                            badgeColor = if (isSelected) LumiqoBlue else MaterialTheme.colorScheme.surfaceVariant,
                            badgeText = if (isSelected) "EXTRACT" else "Page ${pageIdx + 1}",
                            onClick = {
                                if (isSelected) pagesToExtract.remove(pageIdx)
                                else pagesToExtract.add(pageIdx)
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
                        if (alwaysAskSaveLocation && !splitIntoSeparate) {
                            createDocumentLauncher.launch(outputFileName)
                        } else {
                            if (alwaysAskSaveLocation && splitIntoSeparate) {
                                Toast.makeText(context, "Saving separate page files to Documents/Lumiqo", Toast.LENGTH_SHORT).show()
                            }
                            executeExtract(null)
                        }
                    },
                    enabled = pagesToExtract.isNotEmpty() && !isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LumiqoBlue)
                ) {
                    Text("Extract ${pagesToExtract.size} Pages", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                            Text("Extracting PDF pages...", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
