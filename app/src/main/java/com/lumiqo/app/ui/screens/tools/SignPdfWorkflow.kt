package com.lumiqo.app.ui.screens.tools

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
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
import androidx.compose.material3.Slider
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lumiqo.app.data.LumiqoRepository
import com.lumiqo.app.getFileMetadata
import com.lumiqo.app.service.PdfService
import com.lumiqo.app.service.SignaturePlacement
import com.lumiqo.app.ui.theme.LumiqoBlue
import com.lumiqo.app.ui.theme.LumiqoRed
import kotlinx.coroutines.launch
import java.io.File

data class LinePath(val path: Path, val strokeWidth: Float = 6f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignPdfWorkflow(
    sourceUri: Uri,
    onBack: () -> Unit,
    onOpenInReader: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val alwaysAskSaveLocation by LumiqoRepository.alwaysAskSaveLocation.collectAsState()

    var fileName by remember { mutableStateOf(PdfService.getFileName(context, sourceUri)) }
    var totalPages by remember { mutableIntStateOf(0) }

    val paths = remember { mutableStateListOf<LinePath>() }
    var currentPath by remember { mutableStateOf<Path?>(null) }
    var signatureBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var targetPage by remember { mutableIntStateOf(1) }
    var alignmentPreset by remember { mutableStateOf("Bottom-Right") }
    var signatureWidthRatio by remember { mutableFloatStateOf(0.35f) }

    var outputFileName by remember { mutableStateOf(fileName.removeSuffix(".pdf") + "_signed.pdf") }
    var isProcessing by remember { mutableStateOf(false) }
    var resultUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(sourceUri) {
        totalPages = PdfService.getPageCount(context, sourceUri)
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri ->
            if (uri != null) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val b = BitmapFactory.decodeStream(input)
                        signatureBitmap = b
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, "Could not load signature image", Toast.LENGTH_SHORT).show()
                }
            }
        }
    )

    fun createBitmapFromPaths(widthPx: Int = 800, heightPx: Int = 400): Bitmap {
        if (paths.isEmpty()) {
            return Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        }

        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var maxY = Float.MIN_VALUE

        paths.forEach { lp ->
            val bounds = lp.path.getBounds()
            if (!bounds.isEmpty) {
                if (bounds.left < minX) minX = bounds.left
                if (bounds.top < minY) minY = bounds.top
                if (bounds.right > maxX) maxX = bounds.right
                if (bounds.bottom > maxY) maxY = bounds.bottom
            }
        }

        val hasValidBounds = minX < maxX && minY < maxY
        val padding = 24f
        val w = if (hasValidBounds) ((maxX - minX) + padding * 2).toInt().coerceIn(120, 2000) else widthPx
        val h = if (hasValidBounds) ((maxY - minY) + padding * 2).toInt().coerceIn(60, 1000) else heightPx

        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bitmap)
        canvas.drawColor(android.graphics.Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        val paint = Paint().apply {
            color = android.graphics.Color.BLACK
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 8f
            isAntiAlias = true
        }

        if (hasValidBounds) {
            canvas.translate(-minX + padding, -minY + padding)
        }

        // Render Compose paths to Android Canvas
        paths.forEach { linePath ->
            paint.strokeWidth = linePath.strokeWidth.coerceAtLeast(6f)
            canvas.drawPath(linePath.path.asAndroidPath(), paint)
        }

        return bitmap
    }

    fun executeSign(destinationUri: Uri? = null) {
        val activeBitmap = signatureBitmap ?: createBitmapFromPaths()

        val (xRatio, yRatio) = when (alignmentPreset) {
            "Bottom-Left" -> 0.05f to 0.08f
            "Center" -> 0.32f to 0.42f
            "Top-Right" -> 0.6f to 0.78f
            else -> 0.6f to 0.08f // Bottom-Right default
        }

        val placement = SignaturePlacement(
            pageIndex = (targetPage - 1).coerceIn(0, (totalPages - 1).coerceAtLeast(0)),
            xRatio = xRatio,
            yRatio = yRatio,
            widthRatio = signatureWidthRatio,
            signatureBitmap = activeBitmap
        )

        scope.launch {
            isProcessing = true
            val output = PdfService.signPdf(context, sourceUri, listOf(placement), outputFileName)

            if (output != null && destinationUri != null) {
                val tempFile = File(context.cacheDir, "temp_sign_copy_${System.currentTimeMillis()}.pdf")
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
                Toast.makeText(context, "Failed to sign PDF.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
        if (destUri != null) {
            executeSign(destUri)
        }
    }

    if (resultUri != null) {
        ToolResultScreen(
            title = "PDF Signed",
            message = "Signature successfully applied to page $targetPage.",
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
                title = { Text("Sign PDF", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold) },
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

                Text("Draw Signature", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(8.dp))

                // Canvas Drawing Area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        val path = Path().apply { moveTo(offset.x, offset.y) }
                                        currentPath = path
                                        paths.add(LinePath(path))
                                    },
                                    onDrag = { change, _ ->
                                        currentPath?.lineTo(change.position.x, change.position.y)
                                        change.consume()
                                    },
                                    onDragEnd = {
                                        currentPath = null
                                    }
                                )
                            }
                    ) {
                        paths.forEach { linePath ->
                            drawPath(
                                path = linePath.path,
                                color = Color.Black,
                                style = Stroke(width = linePath.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }

                    if (paths.isEmpty() && signatureBitmap == null) {
                        Text(
                            "Draw signature here with finger/stylus",
                            color = Color.Gray.copy(alpha = 0.5f),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            paths.clear()
                            signatureBitmap = null
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Clear Canvas")
                    }

                    OutlinedButton(
                        onClick = {
                            if (paths.isNotEmpty()) {
                                paths.removeAt(paths.size - 1)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Undo")
                    }

                    OutlinedButton(
                        onClick = { imagePickerLauncher.launch("image/*") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Filled.Image, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Image")
                    }
                }

                Spacer(Modifier.height(16.dp))

                Text("Placement Settings", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(8.dp))

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Target Page Number", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(
                                    onClick = { if (targetPage > 1) targetPage-- },
                                    shape = RoundedCornerShape(8.dp)
                                ) { Text("-") }
                                Spacer(Modifier.width(8.dp))
                                Text("$targetPage", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { if (targetPage < totalPages) targetPage++ },
                                    shape = RoundedCornerShape(8.dp)
                                ) { Text("+") }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        Text("Position Preset", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Bottom-Right", "Bottom-Left", "Center", "Top-Right").forEach { preset ->
                                OutlinedButton(
                                    onClick = { alignmentPreset = preset },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (alignmentPreset == preset) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface
                                    )
                                ) {
                                    Text(preset, style = MaterialTheme.typography.labelSmall, fontWeight = if (alignmentPreset == preset) FontWeight.Bold else FontWeight.Normal)
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        Text("Signature Size: ${(signatureWidthRatio * 100).toInt()}% of page width", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        Slider(
                            value = signatureWidthRatio,
                            onValueChange = { signatureWidthRatio = it },
                            valueRange = 0.2f..0.6f,
                            colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary, activeTrackColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Informational Banner: Visual vs Cryptographic Digital Signatures
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = LumiqoBlue, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Visual Signature Overlay", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = LumiqoBlue)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "This applies a visual hand-drawn or image signature to your PDF page. It is distinct from a PKI cryptographic digital certificate.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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
                            executeSign(null)
                        }
                    },
                    enabled = (paths.isNotEmpty() || signatureBitmap != null) && !isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LumiqoBlue)
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign PDF", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                            Text("Applying signature to PDF...", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
