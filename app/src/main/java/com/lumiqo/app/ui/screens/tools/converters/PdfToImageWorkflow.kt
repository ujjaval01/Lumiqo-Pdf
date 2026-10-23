package com.lumiqo.app.ui.screens.tools.converters

import android.content.ContentValues
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.lumiqo.app.service.PdfConverterEngine
import com.lumiqo.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfToImageWorkflow(
    sourceUri: Uri,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var format by remember { mutableStateOf("JPEG") }
    var dpi by remember { mutableIntStateOf(150) }
    var quality by remember { mutableFloatStateOf(90f) }

    var isProcessing by remember { mutableStateOf(false) }
    var isSavingToGallery by remember { mutableStateOf(false) }
    var convertedFiles by remember { mutableStateOf<List<File>?>(null) }
    var totalPages by remember { mutableIntStateOf(0) }

    LaunchedEffect(sourceUri) {
        withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openFileDescriptor(sourceUri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        totalPages = renderer.pageCount
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun saveAllToGallery(files: List<File>) {
        scope.launch {
            isSavingToGallery = true
            var savedCount = 0
            withContext(Dispatchers.IO) {
                files.forEach { file ->
                    val mimeType = if (file.name.endsWith(".png", ignoreCase = true)) "image/png" else "image/jpeg"
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
                        put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Lumiqo")
                            put(MediaStore.Images.Media.IS_PENDING, 1)
                        }
                    }
                    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    if (uri != null) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            file.inputStream().use { input -> input.copyTo(out) }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            values.clear()
                            values.put(MediaStore.Images.Media.IS_PENDING, 0)
                            context.contentResolver.update(uri, values, null, null)
                        }
                        savedCount++
                    }
                }
            }
            isSavingToGallery = false
            Toast.makeText(context, "Saved $savedCount image(s) to Pictures/Lumiqo", Toast.LENGTH_LONG).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PDF to Image", color = MaterialTheme.colorScheme.onSurface) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onSurface)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        bottomBar = {
            if (convertedFiles == null) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding()
                ) {
                    Button(
                        onClick = {
                            scope.launch {
                                isProcessing = true
                                val pagesToConvert = if (totalPages > 0) (1..totalPages).toList() else (1..50).toList()
                                val files = PdfConverterEngine.convertPdfToImages(
                                    context = context,
                                    uri = sourceUri,
                                    selectedPages = pagesToConvert,
                                    format = format,
                                    dpi = dpi,
                                    quality = quality.toInt()
                                )
                                isProcessing = false
                                if (files.isNotEmpty()) {
                                    convertedFiles = files
                                } else {
                                    Toast.makeText(context, "Conversion failed", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(18.dp).height(54.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LumiqoOrange),
                        shape = RoundedCornerShape(16.dp),
                        enabled = !isProcessing
                    ) {
                        if (isProcessing) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                        } else {
                            Text(if (totalPages > 0) "Convert All $totalPages Pages to Images" else "Convert Pages to Images", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        if (convertedFiles != null) {
            val files = convertedFiles!!
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = LumiqoGreen, modifier = Modifier.size(60.dp))
                Spacer(Modifier.height(12.dp))
                Text("Conversion Complete!", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text("Generated ${files.size} image file(s)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                
                Spacer(Modifier.height(20.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(files) { file ->
                        val bitmap = remember(file) { BitmapFactory.decodeFile(file.absolutePath) }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = null,
                                        modifier = Modifier.height(120.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(file.name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { saveAllToGallery(files) },
                        modifier = Modifier.weight(1f).height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LumiqoGreen),
                        shape = RoundedCornerShape(14.dp),
                        enabled = !isSavingToGallery
                    ) {
                        if (isSavingToGallery) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                        } else {
                            Text("Save to Gallery", fontWeight = FontWeight.Bold)
                        }
                    }

                    Button(
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                                type = "image/*"
                                val uris = files.map { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it) }
                                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Images"))
                        },
                        modifier = Modifier.weight(1f).height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(LumiqoOrange.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Image, null, tint = LumiqoOrange, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text("Output Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                Text("Configure image format & resolution", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        Spacer(Modifier.height(20.dp))

                        Text("Format", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                            FilterChip(
                                selected = format == "JPEG",
                                onClick = { format = "JPEG" },
                                label = { Text("JPEG (.jpg)") }
                            )
                            FilterChip(
                                selected = format == "PNG",
                                onClick = { format = "PNG" },
                                label = { Text("PNG (.png)") }
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        Text("Resolution (DPI)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                            FilterChip(selected = dpi == 100, onClick = { dpi = 100 }, label = { Text("100 DPI (Fast)") })
                            FilterChip(selected = dpi == 150, onClick = { dpi = 150 }, label = { Text("150 DPI (Balanced)") })
                            FilterChip(selected = dpi == 300, onClick = { dpi = 300 }, label = { Text("300 DPI (High)") })
                        }

                        if (format == "JPEG") {
                            Spacer(Modifier.height(16.dp))
                            Text("JPEG Quality: ${quality.toInt()}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Slider(
                                value = quality,
                                onValueChange = { quality = it },
                                valueRange = 50f..100f,
                                colors = SliderDefaults.colors(thumbColor = LumiqoOrange, activeTrackColor = LumiqoOrange)
                            )
                        }
                    }
                }
            }
        }
    }
}
