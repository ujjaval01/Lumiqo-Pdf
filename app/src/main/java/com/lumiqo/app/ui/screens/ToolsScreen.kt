package com.lumiqo.app.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumiqo.app.data.LumiqoRepository
import com.lumiqo.app.ui.screens.tools.CompressPdfWorkflow
import com.lumiqo.app.ui.screens.tools.DeletePagesWorkflow
import com.lumiqo.app.ui.screens.tools.ExtractPagesWorkflow
import com.lumiqo.app.ui.screens.tools.MergePdfWorkflow
import com.lumiqo.app.ui.screens.tools.ProtectPdfWorkflow
import com.lumiqo.app.ui.screens.tools.ReorderPagesWorkflow
import com.lumiqo.app.ui.screens.tools.SignPdfWorkflow
import com.lumiqo.app.ui.screens.tools.SplitPdfWorkflow
import com.lumiqo.app.ui.screens.tools.UnlockPdfWorkflow
import com.lumiqo.app.ui.screens.tools.WatermarkWorkflow
import com.lumiqo.app.ui.screens.tools.converters.ImageToPdfWorkflow
import com.lumiqo.app.ui.screens.tools.converters.MoreConvertersWorkflow
import com.lumiqo.app.ui.screens.tools.converters.PdfToExcelWorkflow
import com.lumiqo.app.ui.screens.tools.converters.PdfToImageWorkflow
import com.lumiqo.app.ui.screens.tools.converters.PdfToPptWorkflow
import com.lumiqo.app.ui.screens.tools.converters.PdfToWordWorkflow
import com.lumiqo.app.ui.theme.LumiqoBlue
import com.lumiqo.app.ui.theme.LumiqoGreen
import com.lumiqo.app.ui.theme.LumiqoOrange
import com.lumiqo.app.ui.theme.LumiqoPurple
import com.lumiqo.app.ui.theme.LumiqoPurpleLight
import com.lumiqo.app.ui.theme.LumiqoRed

private data class ToolEntry(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val bg: Color,
    val tint: Color,
    val isMultiSelect: Boolean = false,
    val comingSoon: Boolean = false,
    val isPremium: Boolean = true
)

private val organizeTools = listOf(
    ToolEntry("Merge PDF", "Combine multiple PDFs into one", Icons.Filled.CallMerge, LumiqoPurple.copy(alpha = 0.18f), LumiqoPurpleLight, isMultiSelect = true, isPremium = false),
    ToolEntry("Split PDF", "Separate a PDF into multiple files", Icons.Filled.CallSplit, LumiqoOrange.copy(alpha = 0.18f), LumiqoOrange, isPremium = false),
    ToolEntry("Compress PDF", "Reduce the file size of your PDF", Icons.Filled.Compress, LumiqoGreen.copy(alpha = 0.18f), LumiqoGreen, isPremium = false),
    ToolEntry("Delete Pages", "Remove specific pages from PDF", Icons.Filled.DeleteSweep, LumiqoRed.copy(alpha = 0.18f), LumiqoRed, isPremium = false),
    ToolEntry("Extract Pages", "Get specific pages as a new PDF", Icons.Filled.ContentCut, LumiqoBlue.copy(alpha = 0.18f), LumiqoBlue, isPremium = false),
    ToolEntry("Reorder Pages", "Change the order of pages", Icons.Filled.Reorder, LumiqoPurple.copy(alpha = 0.18f), LumiqoPurpleLight, isPremium = false)
)

private val convertTools = listOf(
    ToolEntry("PDF to Image", "Convert pages to JPG or PNG", Icons.Filled.Image, LumiqoOrange.copy(alpha = 0.18f), LumiqoOrange, isPremium = false),
    ToolEntry("Image to PDF", "Convert images into a PDF file", Icons.Filled.PictureAsPdf, LumiqoRed.copy(alpha = 0.18f), LumiqoRed, isMultiSelect = true, isPremium = false),
    ToolEntry("PDF to Word", "Turn PDF into editable DOCX", Icons.Filled.Description, LumiqoBlue.copy(alpha = 0.18f), LumiqoBlue, isPremium = false),
    ToolEntry("PDF to Excel", "Convert tables to spreadsheets", Icons.Filled.TableChart, LumiqoGreen.copy(alpha = 0.18f), LumiqoGreen, isPremium = false),
    ToolEntry("PDF to PPT", "Convert to PowerPoint slides", Icons.Filled.Slideshow, LumiqoOrange.copy(alpha = 0.18f), LumiqoOrange, isPremium = false),
    ToolEntry("More Converters", "OCR, HTML to PDF, etc.", Icons.Filled.Add, LumiqoPurple.copy(alpha = 0.18f), LumiqoPurpleLight, isPremium = false)
)

private val securityTools = listOf(
    ToolEntry("Protect PDF", "Add a password to your file", Icons.Filled.Lock, LumiqoPurple.copy(alpha = 0.18f), LumiqoPurpleLight, isPremium = false),
    ToolEntry("Unlock PDF", "Remove password protection", Icons.Filled.LockOpen, LumiqoOrange.copy(alpha = 0.18f), LumiqoOrange, isPremium = false),
    ToolEntry("Watermark", "Add text or image over pages", Icons.Filled.WaterDrop, LumiqoGreen.copy(alpha = 0.18f), LumiqoGreen, isPremium = false),
    ToolEntry("Sign PDF", "Add your signature to document", Icons.Filled.Edit, LumiqoBlue.copy(alpha = 0.18f), LumiqoBlue, isPremium = false)
)

sealed class ActiveWorkflow {
    data class Merge(val initialUris: List<Uri>) : ActiveWorkflow()
    data class Split(val sourceUri: Uri) : ActiveWorkflow()
    data class Compress(val sourceUri: Uri) : ActiveWorkflow()
    data class Delete(val sourceUri: Uri) : ActiveWorkflow()
    data class Extract(val sourceUri: Uri) : ActiveWorkflow()
    data class Reorder(val sourceUri: Uri) : ActiveWorkflow()
    data class Protect(val sourceUri: Uri) : ActiveWorkflow()
    data class Unlock(val sourceUri: Uri) : ActiveWorkflow()
    data class Watermark(val sourceUri: Uri) : ActiveWorkflow()
    data class Sign(val sourceUri: Uri) : ActiveWorkflow()

    // Converter Workflows
    data class PdfToImage(val sourceUri: Uri) : ActiveWorkflow()
    data class ImageToPdf(val initialUris: List<Uri>) : ActiveWorkflow()
    data class PdfToWord(val sourceUri: Uri) : ActiveWorkflow()
    data class PdfToExcel(val sourceUri: Uri) : ActiveWorkflow()
    data class PdfToPpt(val sourceUri: Uri) : ActiveWorkflow()
    data object MoreConverters : ActiveWorkflow()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(
    onUpgradeClick: () -> Unit,
    onOpenInReader: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val isPremiumUser by LumiqoRepository.isPremium.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedTool by remember { mutableStateOf<ToolEntry?>(null) }
    var showPremiumDialog by remember { mutableStateOf(false) }

    var activeWorkflow by remember { mutableStateOf<ActiveWorkflow?>(null) }
    var pendingSingleTool by remember { mutableStateOf<String?>(null) }

    // Multi-image picker for Image to PDF
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                activeWorkflow = ActiveWorkflow.ImageToPdf(uris)
            }
        }
    )

    // Multi-file picker for Merge PDF
    val mergePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                if (uris.size < 2) {
                    Toast.makeText(context, "Select at least 2 files to merge", Toast.LENGTH_SHORT).show()
                } else {
                    activeWorkflow = ActiveWorkflow.Merge(uris)
                }
            }
        }
    )

    // Single-file picker for tools
    val singleDocPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                when (pendingSingleTool) {
                    "Split PDF" -> activeWorkflow = ActiveWorkflow.Split(uri)
                    "Compress PDF" -> activeWorkflow = ActiveWorkflow.Compress(uri)
                    "Delete Pages" -> activeWorkflow = ActiveWorkflow.Delete(uri)
                    "Extract Pages" -> activeWorkflow = ActiveWorkflow.Extract(uri)
                    "Reorder Pages" -> activeWorkflow = ActiveWorkflow.Reorder(uri)
                    "Protect PDF" -> activeWorkflow = ActiveWorkflow.Protect(uri)
                    "Unlock PDF" -> activeWorkflow = ActiveWorkflow.Unlock(uri)
                    "Watermark" -> activeWorkflow = ActiveWorkflow.Watermark(uri)
                    "Sign PDF" -> activeWorkflow = ActiveWorkflow.Sign(uri)
                    "PDF to Image" -> activeWorkflow = ActiveWorkflow.PdfToImage(uri)
                    "PDF to Word" -> activeWorkflow = ActiveWorkflow.PdfToWord(uri)
                    "PDF to Excel" -> activeWorkflow = ActiveWorkflow.PdfToExcel(uri)
                    "PDF to PPT" -> activeWorkflow = ActiveWorkflow.PdfToPpt(uri)
                }
            }
            pendingSingleTool = null
        }
    )

    // Render active workflow full-screen
    if (activeWorkflow != null) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            when (val wf = activeWorkflow!!) {
                is ActiveWorkflow.Merge -> {
                    MergePdfWorkflow(
                        initialUris = wf.initialUris,
                        onBack = { activeWorkflow = null },
                        onOpenInReader = onOpenInReader
                    )
                }
                is ActiveWorkflow.Split -> {
                    SplitPdfWorkflow(
                        sourceUri = wf.sourceUri,
                        onBack = { activeWorkflow = null },
                        onOpenInReader = onOpenInReader
                    )
                }
                is ActiveWorkflow.Compress -> {
                    CompressPdfWorkflow(
                        sourceUri = wf.sourceUri,
                        onBack = { activeWorkflow = null },
                        onOpenInReader = onOpenInReader
                    )
                }
                is ActiveWorkflow.Delete -> {
                    DeletePagesWorkflow(
                        sourceUri = wf.sourceUri,
                        onBack = { activeWorkflow = null },
                        onOpenInReader = onOpenInReader
                    )
                }
                is ActiveWorkflow.Extract -> {
                    ExtractPagesWorkflow(
                        sourceUri = wf.sourceUri,
                        onBack = { activeWorkflow = null },
                        onOpenInReader = onOpenInReader
                    )
                }
                is ActiveWorkflow.Reorder -> {
                    ReorderPagesWorkflow(
                        sourceUri = wf.sourceUri,
                        onBack = { activeWorkflow = null },
                        onOpenInReader = onOpenInReader
                    )
                }
                is ActiveWorkflow.Protect -> {
                    ProtectPdfWorkflow(
                        sourceUri = wf.sourceUri,
                        onBack = { activeWorkflow = null },
                        onOpenInReader = onOpenInReader
                    )
                }
                is ActiveWorkflow.Unlock -> {
                    UnlockPdfWorkflow(
                        sourceUri = wf.sourceUri,
                        onBack = { activeWorkflow = null },
                        onOpenInReader = onOpenInReader
                    )
                }
                is ActiveWorkflow.Watermark -> {
                    WatermarkWorkflow(
                        sourceUri = wf.sourceUri,
                        onBack = { activeWorkflow = null },
                        onOpenInReader = onOpenInReader
                    )
                }
                is ActiveWorkflow.Sign -> {
                    SignPdfWorkflow(
                        sourceUri = wf.sourceUri,
                        onBack = { activeWorkflow = null },
                        onOpenInReader = onOpenInReader
                    )
                }
                is ActiveWorkflow.PdfToImage -> {
                    PdfToImageWorkflow(
                        sourceUri = wf.sourceUri,
                        onBack = { activeWorkflow = null }
                    )
                }
                is ActiveWorkflow.ImageToPdf -> {
                    ImageToPdfWorkflow(
                        initialUris = wf.initialUris,
                        onBack = { activeWorkflow = null },
                        onOpenInReader = onOpenInReader
                    )
                }
                is ActiveWorkflow.PdfToWord -> {
                    PdfToWordWorkflow(
                        sourceUri = wf.sourceUri,
                        onBack = { activeWorkflow = null }
                    )
                }
                is ActiveWorkflow.PdfToExcel -> {
                    PdfToExcelWorkflow(
                        sourceUri = wf.sourceUri,
                        onBack = { activeWorkflow = null }
                    )
                }
                is ActiveWorkflow.PdfToPpt -> {
                    PdfToPptWorkflow(
                        sourceUri = wf.sourceUri,
                        onBack = { activeWorkflow = null }
                    )
                }
                is ActiveWorkflow.MoreConverters -> {
                    MoreConvertersWorkflow(
                        onBack = { activeWorkflow = null },
                        onOpenInReader = onOpenInReader
                    )
                }
            }
        }
        return
    }

    val allTools = (organizeTools + convertTools + securityTools).filter {
        it.title.contains(searchQuery, ignoreCase = true) || it.description.contains(searchQuery, ignoreCase = true)
    }

    fun onExecuteTool(tool: ToolEntry) {
        when (tool.title) {
            "Merge PDF" -> mergePickerLauncher.launch(arrayOf("application/pdf"))
            "Image to PDF" -> imagePickerLauncher.launch(arrayOf("image/*"))
            "More Converters" -> activeWorkflow = ActiveWorkflow.MoreConverters
            "PDF to Image", "PDF to Word", "PDF to Excel", "PDF to PPT",
            "Split PDF", "Compress PDF", "Delete Pages", "Extract Pages", "Reorder Pages",
            "Protect PDF", "Unlock PDF", "Watermark", "Sign PDF" -> {
                pendingSingleTool = tool.title
                singleDocPickerLauncher.launch(arrayOf("application/pdf"))
            }
            else -> {
                Toast.makeText(context, "${tool.title} ready!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
        ) {
            item {
                Text("Tools", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))

                // Tool Search
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search tools...", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)) },
                    leadingIcon = { Icon(Icons.Filled.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = Color.Transparent,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    )
                )
                Spacer(Modifier.height(24.dp))
            }

            if (searchQuery.isEmpty()) {
                if (organizeTools.isNotEmpty()) {
                    item { ToolSectionHeader("Organize PDF") }
                    items(organizeTools.chunked(2)) { rowItems ->
                        ToolRow(rowItems) { tool ->
                            handleToolClick(tool, isPremiumUser, { selectedTool = it }, { showPremiumDialog = true }, { onExecuteTool(tool) })
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }

                if (convertTools.isNotEmpty()) {
                    item { ToolSectionHeader("Convert PDF") }
                    items(convertTools.chunked(2)) { rowItems ->
                        ToolRow(rowItems) { tool ->
                            handleToolClick(tool, isPremiumUser, { selectedTool = it }, { showPremiumDialog = true }, { onExecuteTool(tool) })
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }

                if (securityTools.isNotEmpty()) {
                    item { ToolSectionHeader("Security & Sign") }
                    items(securityTools.chunked(2)) { rowItems ->
                        ToolRow(rowItems) { tool ->
                            handleToolClick(tool, isPremiumUser, { selectedTool = it }, { showPremiumDialog = true }, { onExecuteTool(tool) })
                        }
                    }
                }
            } else {
                item { ToolSectionHeader("Search Results") }
                items(allTools.chunked(2)) { rowItems ->
                    ToolRow(rowItems) { tool ->
                        handleToolClick(tool, isPremiumUser, { selectedTool = it }, { showPremiumDialog = true }, { onExecuteTool(tool) })
                    }
                }
            }

            item { Spacer(Modifier.height(110.dp)) }
        }
    }

    // Coming Soon Dialog
    if (selectedTool?.comingSoon == true) {
        AlertDialog(
            onDismissRequest = { selectedTool = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(selectedTool?.title ?: "", color = MaterialTheme.colorScheme.onSurface) },
            text = { Text("This tool is currently in development and will be available in a future update.", color = MaterialTheme.colorScheme.onSurfaceVariant) },
            confirmButton = {
                TextButton(onClick = { selectedTool = null }) { Text("Got it", color = MaterialTheme.colorScheme.primary) }
            }
        )
    }

    // Premium Dialog
    if (showPremiumDialog) {
        AlertDialog(
            onDismissRequest = { showPremiumDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = { Icon(Icons.Filled.Update, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp)) },
            title = { Text("Premium Features", color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center) },
            text = {
                Text(
                    "This feature requires Lumiqo Premium. Upgrade to unlock all advanced tools!",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPremiumDialog = false
                        onUpgradeClick()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Upgrade Now", color = Color.White)
                }
            }
        )
    }
}

private fun handleToolClick(
    tool: ToolEntry,
    isPremium: Boolean,
    onComingSoon: (ToolEntry) -> Unit,
    onPremium: () -> Unit,
    onExecute: () -> Unit
) {
    if (tool.comingSoon) {
        onComingSoon(tool)
    } else if (tool.isPremium && !isPremium) {
        onPremium()
    } else {
        onExecute()
    }
}

@Composable
private fun ToolSectionHeader(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun ToolRow(items: List<ToolEntry>, onToolClick: (ToolEntry) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items.forEach { tool ->
            ToolCard(tool, Modifier.weight(1f), onToolClick)
        }
        if (items.size == 1) {
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun ToolCard(tool: ToolEntry, modifier: Modifier, onToolClick: (ToolEntry) -> Unit) {
    Card(
        onClick = { onToolClick(tool) },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (tool.isPremium && !tool.comingSoon) {
                Icon(
                    Icons.Filled.WorkspacePremium,
                    contentDescription = "Premium",
                    tint = LumiqoOrange.copy(alpha = 0.7f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(16.dp)
                )
            }

            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.Start
            ) {
                val iconBg = if (tool.bg == Color.Unspecified) {
                    MaterialTheme.colorScheme.surfaceVariant
                } else {
                    tool.bg
                }
                val iconTint = if (tool.tint == Color.Unspecified) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    tool.tint
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(tool.icon, contentDescription = tool.title, tint = iconTint, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    tool.title,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    tool.description,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    lineHeight = 14.sp,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
