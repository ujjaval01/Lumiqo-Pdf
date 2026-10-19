package com.lumiqo.app.ui.screens.tools

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lumiqo.app.data.LumiqoRepository
import com.lumiqo.app.getFileMetadata
import com.lumiqo.app.service.CompressResult
import com.lumiqo.app.service.CompressionLevel
import com.lumiqo.app.service.PdfService
import com.lumiqo.app.ui.theme.LumiqoRed
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompressPdfWorkflow(
    sourceUri: Uri,
    onBack: () -> Unit,
    onOpenInReader: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val alwaysAskSaveLocation by LumiqoRepository.alwaysAskSaveLocation.collectAsState()

    var fileName by remember { mutableStateOf(PdfService.getFileName(context, sourceUri)) }
    var fileSizeMb by remember { mutableDoubleStateOf(PdfService.getFileSizeMb(context, sourceUri)) }
    var totalPages by remember { mutableIntStateOf(0) }
    var selectedLevel by remember { mutableStateOf(CompressionLevel.MEDIUM) }
    var outputFileName by remember { mutableStateOf(fileName.removeSuffix(".pdf") + "_compressed.pdf") }

    var isProcessing by remember { mutableStateOf(false) }
    var compressResult by remember { mutableStateOf<CompressResult?>(null) }

    LaunchedEffect(sourceUri) {
        totalPages = PdfService.getPageCount(context, sourceUri)
    }

    fun executeCompress(destinationUri: Uri? = null) {
        scope.launch {
            isProcessing = true
            val result = PdfService.compressPdf(context, sourceUri, selectedLevel, outputFileName)
            
            if (result.outputUri != null && destinationUri != null) {
                val tempFile = File(context.cacheDir, "temp_compress_copy_${System.currentTimeMillis()}.pdf")
                context.contentResolver.openInputStream(result.outputUri)?.use { input ->
                    tempFile.outputStream().use { output -> input.copyTo(output) }
                }
                PdfService.saveTempFileToUri(context, tempFile, destinationUri)
                val metadata = getFileMetadata(context, destinationUri)
                LumiqoRepository.addFile(metadata)
                isProcessing = false
                compressResult = result.copy(outputUri = destinationUri)
            } else if (result.outputUri != null) {
                val metadata = getFileMetadata(context, result.outputUri)
                LumiqoRepository.addFile(metadata)
                isProcessing = false
                compressResult = result
            } else {
                isProcessing = false
                Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
        if (destUri != null) {
            executeCompress(destUri)
        }
    }

    if (compressResult?.outputUri != null) {
        ToolResultScreen(
            title = "Compression Complete",
            message = compressResult!!.message,
            outputUris = listOf(compressResult!!.outputUri!!),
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
                title = { Text("Compress PDF", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold) },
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
                // Source File Details Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = LumiqoRed, modifier = Modifier.size(36.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(fileName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("$totalPages pages • $fileSizeMb MB", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                Text(
                    "Select Compression Level",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(12.dp))

                // Compression Levels
                CompressionLevelCard(
                    title = "Low Compression",
                    description = "High quality • Slight file size reduction (~10-25%)",
                    level = CompressionLevel.LOW,
                    selectedLevel = selectedLevel,
                    onSelect = { selectedLevel = it }
                )
                Spacer(Modifier.height(10.dp))

                CompressionLevelCard(
                    title = "Medium Compression",
                    description = "Recommended • Balanced image quality and file size (~30-50%)",
                    level = CompressionLevel.MEDIUM,
                    selectedLevel = selectedLevel,
                    onSelect = { selectedLevel = it }
                )
                Spacer(Modifier.height(10.dp))

                CompressionLevelCard(
                    title = "High Compression",
                    description = "Max size reduction • Reduced image resolution (~50-70%)",
                    level = CompressionLevel.HIGH,
                    selectedLevel = selectedLevel,
                    onSelect = { selectedLevel = it }
                )

                Spacer(Modifier.height(20.dp))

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
            }

            // Bottom Action Button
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
                            executeCompress(null)
                        }
                    },
                    enabled = !isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Compress PDF", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                            Text("Compressing PDF images and streams...", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompressionLevelCard(
    title: String,
    description: String,
    level: CompressionLevel,
    selectedLevel: CompressionLevel,
    onSelect: (CompressionLevel) -> Unit
) {
    val isSelected = level == selectedLevel
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable { onSelect(level) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = isSelected,
                onClick = { onSelect(level) },
                colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(2.dp))
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
