package com.lumiqo.app.ui.screens.tools.converters

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.lumiqo.app.service.PdfConverterEngine
import com.lumiqo.app.ui.theme.*
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreConvertersWorkflow(
    onBack: () -> Unit,
    onOpenInReader: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingTool by remember { mutableStateOf<String?>(null) }
    var isProcessing by remember { mutableStateOf(false) }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                val toolName = pendingTool ?: ""
                pendingTool = null
                scope.launch {
                    isProcessing = true
                    when (toolName) {
                        "PDF to Text" -> {
                            val file = PdfConverterEngine.convertPdfToText(context, uri)
                            isProcessing = false
                            if (file != null) {
                                shareFile(context, file, "text/plain")
                            } else {
                                Toast.makeText(context, "Failed to extract text", Toast.LENGTH_SHORT).show()
                            }
                        }
                        "PDF to HTML" -> {
                            val file = PdfConverterEngine.convertPdfToHtml(context, uri)
                            isProcessing = false
                            if (file != null) {
                                shareFile(context, file, "text/html")
                            } else {
                                Toast.makeText(context, "Failed to convert to HTML", Toast.LENGTH_SHORT).show()
                            }
                        }
                        "PDF to Grayscale" -> {
                            val outputUri = PdfConverterEngine.convertPdfToGrayscale(context, uri)
                            isProcessing = false
                            if (outputUri != null) {
                                Toast.makeText(context, "Grayscale PDF saved & added to Library", Toast.LENGTH_LONG).show()
                            } else {
                                Toast.makeText(context, "Failed to convert to Grayscale", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
            pendingTool = null
        }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("More Converters", color = MaterialTheme.colorScheme.onSurface) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onSurface)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                MoreConverterCard(
                    title = "PDF to Plain Text (.txt)",
                    description = "Extract raw text content into a text document",
                    icon = Icons.Filled.Description,
                    color = LumiqoBlue
                ) {
                    pendingTool = "PDF to Text"
                    docPicker.launch(arrayOf("application/pdf"))
                }

                MoreConverterCard(
                    title = "PDF to HTML (.html)",
                    description = "Export document into a styled web page",
                    icon = Icons.Filled.Code,
                    color = LumiqoGreen
                ) {
                    pendingTool = "PDF to HTML"
                    docPicker.launch(arrayOf("application/pdf"))
                }

                MoreConverterCard(
                    title = "PDF to Grayscale",
                    description = "Convert all colors to black & white for printing",
                    icon = Icons.Filled.ColorLens,
                    color = LumiqoPurpleLight
                ) {
                    pendingTool = "PDF to Grayscale"
                    docPicker.launch(arrayOf("application/pdf"))
                }
            }

            if (isProcessing) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(16.dp))
                            Text("Converting Document...", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreConverterCard(
    title: String,
    description: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(4.dp))
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun shareFile(context: Context, file: File, mimeType: String) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(shareIntent, "Share Converted File"))
}
