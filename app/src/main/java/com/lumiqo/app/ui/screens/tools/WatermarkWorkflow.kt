package com.lumiqo.app.ui.screens.tools

import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.WaterDrop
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import com.lumiqo.app.service.WatermarkOptions
import com.lumiqo.app.service.WatermarkType
import com.lumiqo.app.ui.theme.LumiqoGreen
import com.lumiqo.app.ui.theme.LumiqoRed
import com.lumiqo.app.util.PageRangeParser
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatermarkWorkflow(
    sourceUri: Uri,
    onBack: () -> Unit,
    onOpenInReader: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val alwaysAskSaveLocation by LumiqoRepository.alwaysAskSaveLocation.collectAsState()

    var fileName by remember { mutableStateOf(PdfService.getFileName(context, sourceUri)) }
    var totalPages by remember { mutableIntStateOf(0) }

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Text, 1: Image
    var watermarkText by remember { mutableStateOf("CONFIDENTIAL") }
    var fontSize by remember { mutableFloatStateOf(42f) }
    var opacity by remember { mutableFloatStateOf(0.35f) }
    var rotation by remember { mutableFloatStateOf(45f) }

    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var targetPagesMode by remember { mutableStateOf("All Pages") } // "All Pages", "Odd Pages", "Even Pages", "Custom Pages"
    var customPagesText by remember { mutableStateOf("") }

    var outputFileName by remember { mutableStateOf(fileName.removeSuffix(".pdf") + "_watermarked.pdf") }
    var isProcessing by remember { mutableStateOf(false) }
    var resultUri by remember { mutableStateOf<Uri?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(sourceUri) {
        totalPages = PdfService.getPageCount(context, sourceUri)
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri -> selectedImageUri = uri }
    )

    fun executeWatermark(destinationUri: Uri? = null) {
        val customIndices = if (targetPagesMode == "Custom Pages" && customPagesText.isNotBlank()) {
            val parseResult = PageRangeParser.parsePageNumbers(customPagesText, totalPages)
            if (parseResult.isFailure) {
                validationError = parseResult.exceptionOrNull()?.message
                return
            }
            parseResult.getOrThrow().toSet()
        } else emptySet()

        val imageBitmap = if (selectedTab == 1 && selectedImageUri != null) {
            try {
                context.contentResolver.openInputStream(selectedImageUri!!)?.use { input ->
                    BitmapFactory.decodeStream(input)
                }
            } catch (e: Exception) {
                null
            }
        } else null

        if (selectedTab == 1 && imageBitmap == null) {
            Toast.makeText(context, "Please select an image for watermark", Toast.LENGTH_SHORT).show()
            return
        }

        val options = WatermarkOptions(
            type = if (selectedTab == 0) WatermarkType.TEXT else WatermarkType.IMAGE,
            text = watermarkText,
            imageBitmap = imageBitmap,
            fontSize = fontSize,
            opacity = opacity,
            rotationDegrees = rotation,
            selectedPages = customIndices,
            targetPagesMode = targetPagesMode
        )

        scope.launch {
            isProcessing = true
            val output = PdfService.watermarkPdf(context, sourceUri, options, outputFileName)

            if (output != null && destinationUri != null) {
                val tempFile = File(context.cacheDir, "temp_wm_copy_${System.currentTimeMillis()}.pdf")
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
                Toast.makeText(context, "Failed to apply watermark.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
        if (destUri != null) {
            executeWatermark(destUri)
        }
    }

    if (resultUri != null) {
        ToolResultScreen(
            title = "Watermark Applied",
            message = "Watermark successfully overlaid onto your document.",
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
                title = { Text("Watermark PDF", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold) },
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
                    .verticalScroll(rememberScrollState())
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
                            Text("$totalPages Total Pages", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Tab Row for Text vs Image
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Text Watermark", fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Image Watermark", fontWeight = FontWeight.Bold) }
                    )
                }

                Spacer(Modifier.height(16.dp))

                if (selectedTab == 0) {
                    OutlinedTextField(
                        value = watermarkText,
                        onValueChange = { watermarkText = it },
                        label = { Text("Watermark Text") },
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

                    Spacer(Modifier.height(12.dp))

                    Text("Font Size: ${fontSize.toInt()} pt", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    Slider(
                        value = fontSize,
                        onValueChange = { fontSize = it },
                        valueRange = 18f..72f,
                        colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary, activeTrackColor = MaterialTheme.colorScheme.primary)
                    )

                    Spacer(Modifier.height(8.dp))

                    Text("Rotation Angle", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0f to "0°", 45f to "45° Diagonal", 90f to "90° Vertical", -45f to "-45°").forEach { (deg, label) ->
                            OutlinedButton(
                                onClick = { rotation = deg },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (rotation == deg) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = if (rotation == deg) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = { imagePickerLauncher.launch("image/*") },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (selectedImageUri != null) "Image Selected (Tap to Change)" else "Select Watermark Image")
                    }
                }

                Spacer(Modifier.height(16.dp))

                Text("Opacity: ${(opacity * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                Slider(
                    value = opacity,
                    onValueChange = { opacity = it },
                    valueRange = 0.1f..0.9f,
                    colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary, activeTrackColor = MaterialTheme.colorScheme.primary)
                )

                Spacer(Modifier.height(16.dp))

                Text("Target Pages", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("All Pages", "Odd Pages", "Even Pages", "Custom Pages").forEach { mode ->
                        OutlinedButton(
                            onClick = { targetPagesMode = mode },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (targetPagesMode == mode) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Text(mode, style = MaterialTheme.typography.labelSmall, fontWeight = if (targetPagesMode == mode) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }

                if (targetPagesMode == "Custom Pages") {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customPagesText,
                        onValueChange = {
                            customPagesText = it
                            validationError = null
                        },
                        label = { Text("Target Page Numbers (e.g., 1, 3-5)") },
                        placeholder = { Text("1, 3-5") },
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
                }

                Spacer(Modifier.height(16.dp))

                OutlinedTextField(
                    value = outputFileName,
                    onValueChange = { outputFileName = it },
                    label = { Text("Output Filename") },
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

                Spacer(Modifier.height(100.dp))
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
                            executeWatermark(null)
                        }
                    },
                    enabled = !isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LumiqoGreen)
                ) {
                    Icon(Icons.Filled.WaterDrop, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Apply Watermark", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                            Text("Applying watermark...", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
