package com.lumiqo.app.service

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.util.Matrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.Locale

enum class CompressionLevel {
    LOW,
    MEDIUM,
    HIGH
}

data class CompressResult(
    val outputUri: Uri?,
    val originalSizeBytes: Long,
    val compressedSizeBytes: Long,
    val isSmaller: Boolean,
    val message: String
)

data class UnlockResult(
    val outputUri: Uri?,
    val isSuccess: Boolean,
    val errorMessage: String? = null
)

enum class WatermarkType { TEXT, IMAGE }

data class WatermarkOptions(
    val type: WatermarkType,
    val text: String = "CONFIDENTIAL",
    val imageBitmap: Bitmap? = null,
    val fontSize: Float = 42f,
    val colorHex: Int = 0x80808080.toInt(),
    val opacity: Float = 0.35f,
    val rotationDegrees: Float = 45f,
    val selectedPages: Set<Int> = emptySet(),
    val targetPagesMode: String = "All Pages"
)

data class SignaturePlacement(
    val pageIndex: Int = 0,
    val xRatio: Float = 0.6f,
    val yRatio: Float = 0.1f,
    val widthRatio: Float = 0.35f,
    val signatureBitmap: Bitmap
)

object PdfService {

    fun init(context: Context) {
        try {
            PDFBoxResourceLoader.init(context)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun getPageCount(context: Context, uri: Uri): Int = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    return@withContext renderer.pageCount
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return@withContext 0
    }

    suspend fun isPdfEncrypted(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return@withContext false
            val doc = try {
                PDDocument.load(inputStream)
            } catch (e: InvalidPasswordException) {
                inputStream.close()
                return@withContext true
            }
            val isEncrypted = doc.isEncrypted
            doc.close()
            inputStream.close()
            return@withContext isEncrypted
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext false
        }
    }

    suspend fun renderThumbnail(
        context: Context,
        uri: Uri,
        pageIndex: Int,
        targetWidth: Int = 200,
        targetHeight: Int = 280
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex in 0 until renderer.pageCount) {
                        renderer.openPage(pageIndex).use { page ->
                            val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            return@withContext bitmap
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return@withContext null
    }

    suspend fun mergePdfs(context: Context, uris: List<Uri>, outputFileName: String): Uri? = withContext(Dispatchers.IO) {
        if (uris.size < 2) return@withContext null
        val openStreams = mutableListOf<InputStream>()
        val tempFile = File(context.cacheDir, "temp_merge_${System.currentTimeMillis()}.pdf")
        try {
            val merger = PDFMergerUtility()
            val outputStream = FileOutputStream(tempFile)
            
            merger.destinationStream = outputStream
            
            uris.forEach { uri ->
                val inputStream = context.contentResolver.openInputStream(uri)
                if (inputStream != null) {
                    openStreams.add(inputStream)
                    merger.addSource(inputStream)
                }
            }

            if (openStreams.size < 2) {
                outputStream.close()
                return@withContext null
            }
            
            merger.mergeDocuments(MemoryUsageSetting.setupMainMemoryOnly())
            outputStream.close()
            
            val cleanName = if (outputFileName.endsWith(".pdf", ignoreCase = true)) outputFileName else "$outputFileName.pdf"
            saveFileToPublicStorage(context, tempFile, cleanName)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        } finally {
            openStreams.forEach { stream ->
                try { stream.close() } catch (e: Exception) { e.printStackTrace() }
            }
            if (tempFile.exists()) {
                tempFile.delete()
            }
        }
    }

    suspend fun splitPdf(
        context: Context,
        sourceUri: Uri,
        ranges: List<IntRange>,
        outputBaseName: String
    ): List<Uri> = withContext(Dispatchers.IO) {
        val createdUris = mutableListOf<Uri>()
        try {
            val inputStream = context.contentResolver.openInputStream(sourceUri) ?: return@withContext emptyList()
            val sourceDoc = PDDocument.load(inputStream)
            inputStream.close()

            val cleanBaseName = outputBaseName.removeSuffix(".pdf").removeSuffix(".PDF")

            for ((index, range) in ranges.withIndex()) {
                val newDoc = PDDocument()
                for (pageIndex in range) {
                    if (pageIndex in 0 until sourceDoc.numberOfPages) {
                        newDoc.addPage(sourceDoc.getPage(pageIndex))
                    }
                }

                val tempFile = File(context.cacheDir, "temp_split_${index}_${System.currentTimeMillis()}.pdf")
                newDoc.save(tempFile)
                newDoc.close()

                val fileName = "${cleanBaseName}_part_${index + 1}.pdf"
                val savedUri = saveFileToPublicStorage(context, tempFile, fileName)
                if (savedUri != null) {
                    createdUris.add(savedUri)
                }
            }
            sourceDoc.close()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return@withContext createdUris
    }

    suspend fun compressPdf(
        context: Context,
        sourceUri: Uri,
        level: CompressionLevel,
        outputFileName: String
    ): CompressResult = withContext(Dispatchers.IO) {
        try {
            val originalStream = context.contentResolver.openInputStream(sourceUri)
                ?: return@withContext CompressResult(null, 0L, 0L, false, "Could not open source PDF.")
            
            val pfd = context.contentResolver.openFileDescriptor(sourceUri, "r")
            val originalSizeBytes = pfd?.statSize ?: 0L
            pfd?.close()

            val sourceDoc = PDDocument.load(originalStream)
            originalStream.close()

            val maxDimension = when (level) {
                CompressionLevel.LOW -> 2400
                CompressionLevel.MEDIUM -> 1600
                CompressionLevel.HIGH -> 1000
            }

            val jpegQuality = when (level) {
                CompressionLevel.LOW -> 80
                CompressionLevel.MEDIUM -> 60
                CompressionLevel.HIGH -> 40
            }

            for (page in sourceDoc.pages) {
                val resources = page.resources ?: continue
                for (name in resources.xObjectNames) {
                    try {
                        val xobject = resources.getXObject(name)
                        if (xobject is PDImageXObject) {
                            var bitmap = xobject.image
                            if (bitmap != null) {
                                val width = bitmap.width
                                val height = bitmap.height
                                if (width > maxDimension || height > maxDimension) {
                                    val scale = maxDimension.toFloat() / maxOf(width, height).toFloat()
                                    val newW = (width * scale).toInt().coerceAtLeast(1)
                                    val newH = (height * scale).toInt().coerceAtLeast(1)
                                    bitmap = Bitmap.createScaledBitmap(bitmap, newW, newH, true)
                                }

                                val hasAlpha = bitmap.hasAlpha()
                                val baos = ByteArrayOutputStream()
                                if (hasAlpha) {
                                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
                                } else {
                                    bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, baos)
                                }
                                val compressedBytes = baos.toByteArray()
                                val newXObject = if (hasAlpha) {
                                    LosslessFactory.createFromImage(sourceDoc, bitmap)
                                } else {
                                    JPEGFactory.createFromByteArray(sourceDoc, compressedBytes)
                                }
                                resources.put(name, newXObject)
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }

            val tempFile = File(context.cacheDir, "temp_compress_${System.currentTimeMillis()}.pdf")
            sourceDoc.save(tempFile)
            sourceDoc.close()

            val compressedSizeBytes = tempFile.length()
            val isSmaller = compressedSizeBytes < originalSizeBytes

            val cleanOutputName = if (outputFileName.endsWith(".pdf", ignoreCase = true)) outputFileName else "$outputFileName.pdf"
            val outputUri = saveFileToPublicStorage(context, tempFile, cleanOutputName)

            val reductionPercent = if (originalSizeBytes > 0 && isSmaller) {
                ((originalSizeBytes - compressedSizeBytes).toDouble() / originalSizeBytes.toDouble() * 100.0)
            } else 0.0

            val message = if (isSmaller) {
                String.format(Locale.getDefault(), "Size reduced by %.1f%%!", reductionPercent)
            } else {
                "Document is already fully optimized."
            }

            CompressResult(
                outputUri = outputUri,
                originalSizeBytes = originalSizeBytes,
                compressedSizeBytes = compressedSizeBytes,
                isSmaller = isSmaller,
                message = message
            )
        } catch (e: Exception) {
            e.printStackTrace()
            CompressResult(null, 0L, 0L, false, "Compression failed: ${e.message}")
        }
    }

    suspend fun deletePages(
        context: Context,
        sourceUri: Uri,
        pagesToDelete: Set<Int>,
        outputFileName: String
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            val inputStream = context.contentResolver.openInputStream(sourceUri) ?: return@withContext null
            val sourceDoc = PDDocument.load(inputStream)
            inputStream.close()

            val totalPages = sourceDoc.numberOfPages
            if (pagesToDelete.size >= totalPages) {
                sourceDoc.close()
                return@withContext null
            }

            val newDoc = PDDocument()
            for (i in 0 until totalPages) {
                if (i !in pagesToDelete) {
                    newDoc.addPage(sourceDoc.getPage(i))
                }
            }

            val tempFile = File(context.cacheDir, "temp_delete_${System.currentTimeMillis()}.pdf")
            newDoc.save(tempFile)
            newDoc.close()
            sourceDoc.close()

            val cleanName = if (outputFileName.endsWith(".pdf", ignoreCase = true)) outputFileName else "$outputFileName.pdf"
            saveFileToPublicStorage(context, tempFile, cleanName)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun extractPages(
        context: Context,
        sourceUri: Uri,
        pagesToExtract: List<Int>,
        outputFileName: String,
        splitIntoSeparateFiles: Boolean
    ): List<Uri> = withContext(Dispatchers.IO) {
        val createdUris = mutableListOf<Uri>()
        try {
            val inputStream = context.contentResolver.openInputStream(sourceUri) ?: return@withContext emptyList()
            val sourceDoc = PDDocument.load(inputStream)
            inputStream.close()

            if (!splitIntoSeparateFiles) {
                val newDoc = PDDocument()
                for (pageIdx in pagesToExtract) {
                    if (pageIdx in 0 until sourceDoc.numberOfPages) {
                        newDoc.addPage(sourceDoc.getPage(pageIdx))
                    }
                }
                val tempFile = File(context.cacheDir, "temp_extract_${System.currentTimeMillis()}.pdf")
                newDoc.save(tempFile)
                newDoc.close()

                val cleanName = if (outputFileName.endsWith(".pdf", ignoreCase = true)) outputFileName else "$outputFileName.pdf"
                val savedUri = saveFileToPublicStorage(context, tempFile, cleanName)
                if (savedUri != null) {
                    createdUris.add(savedUri)
                }
            } else {
                val cleanBaseName = outputFileName.removeSuffix(".pdf").removeSuffix(".PDF")
                for ((index, pageIdx) in pagesToExtract.withIndex()) {
                    if (pageIdx in 0 until sourceDoc.numberOfPages) {
                        val newDoc = PDDocument()
                        newDoc.addPage(sourceDoc.getPage(pageIdx))

                        val tempFile = File(context.cacheDir, "temp_extract_${index}_${System.currentTimeMillis()}.pdf")
                        newDoc.save(tempFile)
                        newDoc.close()

                        val fileName = "${cleanBaseName}_page_${pageIdx + 1}.pdf"
                        val savedUri = saveFileToPublicStorage(context, tempFile, fileName)
                        if (savedUri != null) {
                            createdUris.add(savedUri)
                        }
                    }
                }
            }

            sourceDoc.close()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return@withContext createdUris
    }

    suspend fun reorderPages(
        context: Context,
        sourceUri: Uri,
        newOrder: List<Int>,
        outputFileName: String
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            val inputStream = context.contentResolver.openInputStream(sourceUri) ?: return@withContext null
            val sourceDoc = PDDocument.load(inputStream)
            inputStream.close()

            if (newOrder.size != sourceDoc.numberOfPages) {
                sourceDoc.close()
                return@withContext null
            }

            val newDoc = PDDocument()
            for (pageIdx in newOrder) {
                if (pageIdx in 0 until sourceDoc.numberOfPages) {
                    newDoc.addPage(sourceDoc.getPage(pageIdx))
                }
            }

            val tempFile = File(context.cacheDir, "temp_reorder_${System.currentTimeMillis()}.pdf")
            newDoc.save(tempFile)
            newDoc.close()
            sourceDoc.close()

            val cleanName = if (outputFileName.endsWith(".pdf", ignoreCase = true)) outputFileName else "$outputFileName.pdf"
            saveFileToPublicStorage(context, tempFile, cleanName)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun protectPdf(
        context: Context,
        sourceUri: Uri,
        userPassword: String,
        ownerPassword: String = userPassword,
        canPrint: Boolean = true,
        canCopy: Boolean = true,
        canModify: Boolean = false,
        outputFileName: String
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            val inputStream = context.contentResolver.openInputStream(sourceUri) ?: return@withContext null
            val doc = PDDocument.load(inputStream)
            inputStream.close()

            val ap = AccessPermission()
            ap.setCanPrint(canPrint)
            ap.setCanExtractContent(canCopy)
            ap.setCanModify(canModify)

            val policy = StandardProtectionPolicy(ownerPassword, userPassword, ap)
            policy.encryptionKeyLength = 128
            doc.protect(policy)

            val tempFile = File(context.cacheDir, "temp_protect_${System.currentTimeMillis()}.pdf")
            doc.save(tempFile)
            doc.close()

            val cleanName = if (outputFileName.endsWith(".pdf", ignoreCase = true)) outputFileName else "$outputFileName.pdf"
            saveFileToPublicStorage(context, tempFile, cleanName)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun unlockPdf(
        context: Context,
        sourceUri: Uri,
        password: String,
        outputFileName: String
    ): UnlockResult = withContext(Dispatchers.IO) {
        try {
            val inputStream = context.contentResolver.openInputStream(sourceUri)
                ?: return@withContext UnlockResult(null, false, "Could not open source file.")

            val doc = try {
                PDDocument.load(inputStream, password)
            } catch (e: InvalidPasswordException) {
                inputStream.close()
                return@withContext UnlockResult(null, false, "Incorrect password. Please try again.")
            }
            inputStream.close()

            if (doc.isEncrypted) {
                doc.setAllSecurityToBeRemoved(true)
            }

            val tempFile = File(context.cacheDir, "temp_unlock_${System.currentTimeMillis()}.pdf")
            doc.save(tempFile)
            doc.close()

            val cleanName = if (outputFileName.endsWith(".pdf", ignoreCase = true)) outputFileName else "$outputFileName.pdf"
            val savedUri = saveFileToPublicStorage(context, tempFile, cleanName)

            if (savedUri != null) {
                UnlockResult(savedUri, true, "PDF unlocked successfully.")
            } else {
                UnlockResult(null, false, "Failed to save unlocked PDF.")
            }
        } catch (e: Exception) {
            e.printStackTrace()
            UnlockResult(null, false, "Error unlocking PDF: ${e.message}")
        }
    }

    suspend fun watermarkPdf(
        context: Context,
        sourceUri: Uri,
        options: WatermarkOptions,
        outputFileName: String
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            val inputStream = context.contentResolver.openInputStream(sourceUri) ?: return@withContext null
            val doc = PDDocument.load(inputStream)
            inputStream.close()

            val totalPages = doc.numberOfPages

            val targetIndices = when (options.targetPagesMode) {
                "Odd Pages" -> (0 until totalPages).filter { it % 2 == 0 }.toSet()
                "Even Pages" -> (0 until totalPages).filter { it % 2 != 0 }.toSet()
                "Custom Pages" -> if (options.selectedPages.isNotEmpty()) options.selectedPages else (0 until totalPages).toSet()
                else -> (0 until totalPages).toSet()
            }

            for (pageIdx in targetIndices) {
                if (pageIdx !in 0 until totalPages) continue
                val page = doc.getPage(pageIdx)
                val mediaBox = page.mediaBox
                val pageWidth = mediaBox.width
                val pageHeight = mediaBox.height

                val contentStream = PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true)

                val graphicsState = PDExtendedGraphicsState().apply {
                    nonStrokingAlphaConstant = options.opacity
                    strokingAlphaConstant = options.opacity
                }
                contentStream.setGraphicsStateParameters(graphicsState)

                if (options.type == WatermarkType.TEXT) {
                    val font = PDType1Font.HELVETICA_BOLD
                    contentStream.setFont(font, options.fontSize)

                    val r = ((options.colorHex shr 16) and 0xFF) / 255f
                    val g = ((options.colorHex shr 8) and 0xFF) / 255f
                    val b = (options.colorHex and 0xFF) / 255f
                    contentStream.setNonStrokingColor(r, g, b)

                    val stringWidth = font.getStringWidth(options.text) / 1000f * options.fontSize
                    val stringHeight = font.fontDescriptor.capHeight / 1000f * options.fontSize

                    val centerX = pageWidth / 2f
                    val centerY = pageHeight / 2f

                    contentStream.beginText()
                    val rad = Math.toRadians(options.rotationDegrees.toDouble()).toFloat()
                    val matrix = Matrix.getRotateInstance(rad.toDouble(), centerX, centerY)
                    matrix.concatenate(Matrix.getTranslateInstance(-stringWidth / 2f, -stringHeight / 2f))
                    contentStream.setTextMatrix(matrix)
                    contentStream.showText(options.text)
                    contentStream.endText()
                } else if (options.type == WatermarkType.IMAGE && options.imageBitmap != null) {
                    val pdImage = LosslessFactory.createFromImage(doc, options.imageBitmap)
                    val imgWidth = pageHeight * 0.4f
                    val imgHeight = imgWidth * (options.imageBitmap.height.toFloat() / options.imageBitmap.width.toFloat())
                    val x = (pageWidth - imgWidth) / 2f
                    val y = (pageHeight - imgHeight) / 2f

                    contentStream.drawImage(pdImage, x, y, imgWidth, imgHeight)
                }

                contentStream.close()
            }

            val tempFile = File(context.cacheDir, "temp_watermark_${System.currentTimeMillis()}.pdf")
            doc.save(tempFile)
            doc.close()

            val cleanName = if (outputFileName.endsWith(".pdf", ignoreCase = true)) outputFileName else "$outputFileName.pdf"
            saveFileToPublicStorage(context, tempFile, cleanName)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun signPdf(
        context: Context,
        sourceUri: Uri,
        placements: List<SignaturePlacement>,
        outputFileName: String
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            val inputStream = context.contentResolver.openInputStream(sourceUri) ?: return@withContext null
            val doc = PDDocument.load(inputStream)
            inputStream.close()

            val totalPages = doc.numberOfPages

            for (placement in placements) {
                if (placement.pageIndex !in 0 until totalPages) continue
                val page = doc.getPage(placement.pageIndex)
                val mediaBox = page.mediaBox
                val pageWidth = mediaBox.width
                val pageHeight = mediaBox.height

                val pdImage = LosslessFactory.createFromImage(doc, placement.signatureBitmap)

                val signWidth = pageWidth * placement.widthRatio
                val aspectRatio = placement.signatureBitmap.height.toFloat() / placement.signatureBitmap.width.toFloat()
                val signHeight = signWidth * aspectRatio

                val x = pageWidth * placement.xRatio
                val y = pageHeight * placement.yRatio

                val contentStream = PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true)
                contentStream.drawImage(pdImage, x, y, signWidth, signHeight)
                contentStream.close()
            }

            val tempFile = File(context.cacheDir, "temp_sign_${System.currentTimeMillis()}.pdf")
            doc.save(tempFile)
            doc.close()

            val cleanName = if (outputFileName.endsWith(".pdf", ignoreCase = true)) outputFileName else "$outputFileName.pdf"
            saveFileToPublicStorage(context, tempFile, cleanName)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun saveTempFileToUri(context: Context, file: File, destinationUri: Uri): Boolean {
        return try {
            context.contentResolver.openOutputStream(destinationUri)?.use { outputStream ->
                file.inputStream().use { inputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
            file.delete()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun saveFileToPublicStorage(context: Context, file: File, fileName: String): Uri? {
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOCUMENTS + "/Lumiqo")
            }
        }

        val resolver = context.contentResolver
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Files.getContentUri("external")
        }

        val uri = resolver.insert(collection, contentValues)

        return uri?.also { 
            resolver.openOutputStream(it)?.use { outputStream ->
                file.inputStream().use { inputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
            file.delete()
        }
    }

    fun openPdf(context: Context, uri: Uri) {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun sharePdf(context: Context, uri: Uri, title: String = "Share PDF") {
        try {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getFileName(context: Context, uri: Uri): String {
        var result = "Document.pdf"
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx != -1) {
                        result = cursor.getString(nameIdx)
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return result
    }

    fun getFileSizeMb(context: Context, uri: Uri): Double {
        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                val size = pfd.statSize
                return Math.round((size / (1024.0 * 1024.0)) * 10.0) / 10.0
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return 0.0
    }
}
