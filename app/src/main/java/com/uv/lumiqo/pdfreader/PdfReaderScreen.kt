package com.uv.lumiqo.pdfreader

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.ExperimentalFoundationApi
import kotlinx.coroutines.launch

// Reader Theme Options
enum class ReaderTheme(val bg: Color, val text: Color, val cardBg: Color) {
    DARK(Color(0xFF0A0A14), Color(0xFFE2E8F0), Color(0xFF151426)),
    LIGHT(Color(0xFFF1F5F9), Color(0xFF0F172A), Color(0xFFFFFFFF)),
    SEPIA(Color(0xFFF4EAD4), Color(0xFF433422), Color(0xFFFDFBF7))
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderScreen(
    pdfName: String,
    pdfUri: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Test opening the PDF using the MediaStore Uri
    LaunchedEffect(pdfUri) {
        try {
            context.contentResolver.openInputStream(Uri.parse(pdfUri))?.use {
                android.util.Log.d("PdfReaderScreen", "Successfully opened PDF stream: $pdfUri")
            }
        } catch (e: Exception) {
            android.util.Log.e("PdfReaderScreen", "Failed to open PDF stream: ${e.message}")
        }
    }

    // 1. Core PDF Content State
    val pages = remember(pdfName) { SimulatedPdfData.getPages(pdfName) }
    val pageCount = pages.size
    val pagerState = rememberPagerState(initialPage = 46) { pageCount } // starts at page 47 (0-indexed 46)
    val currentPageIndex = pagerState.currentPage
    val currentPageNumber = currentPageIndex + 1
    val currentPageData = pages.getOrElse(currentPageIndex) { pages[0] }

    // 3. Document Bookmarks
    val bookmarkedPages = remember { mutableStateListOf<Int>() }
    val isCurrentPageBookmarked = bookmarkedPages.contains(currentPageNumber)

    // 5. Reader Appearance Settings
    var readerTheme by remember { mutableStateOf(ReaderTheme.DARK) }

    // UI Root Container
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(readerTheme.bg)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // ==========================================
            // TOP BAR
            // ==========================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = readerTheme.text
                    )
                }

                Text(
                    text = pdfName,
                    color = readerTheme.text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )

                IconButton(
                    onClick = {
                        if (isCurrentPageBookmarked) {
                            bookmarkedPages.remove(currentPageNumber)
                            Toast.makeText(context, "Bookmark removed for Page $currentPageNumber", Toast.LENGTH_SHORT).show()
                        } else {
                            bookmarkedPages.add(currentPageNumber)
                            Toast.makeText(context, "Page $currentPageNumber bookmarked", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Icon(
                        imageVector = if (isCurrentPageBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "Bookmark",
                        tint = if (isCurrentPageBookmarked) Color(0xFF8B5CF6) else readerTheme.text
                    )
                }
            }

            // ==========================================
            // MAIN VIEWPORT (SWIPABLE PAGES)
            // ==========================================
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { pageIdx ->
                    val page = pages[pageIdx]
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        // PDF Document Page Card
                        Card(
                            colors = CardDefaults.cardColors(containerColor = readerTheme.cardBg),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(0.9f)
                                .shadow(8.dp, RoundedCornerShape(12.dp)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                // Content Layer
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp)
                                ) {
                                    // Page Number Header
                                    Text(
                                        text = page.pageNumber.toString(),
                                        fontSize = 32.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = readerTheme.text.copy(alpha = 0.85f)
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))

                                    // Chapter / Section Title
                                    Text(
                                        text = page.title,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = readerTheme.text
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))

                                    // Document Text
                                    Text(
                                        text = page.text,
                                        fontSize = 15.sp,
                                        color = readerTheme.text.copy(alpha = 0.75f),
                                        lineHeight = 24.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ==========================================
            // SLIDER & PAGE COUNTER
            // ==========================================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "$currentPageNumber / $pageCount",
                    color = readerTheme.text.copy(alpha = 0.9f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )

                Slider(
                    value = currentPageIndex.toFloat(),
                    onValueChange = { targetVal ->
                        coroutineScope.launch {
                            pagerState.scrollToPage(targetVal.toInt())
                        }
                    },
                    valueRange = 0f..(pageCount - 1).toFloat(),
                    steps = pageCount - 2,
                    colors = SliderDefaults.colors(
                        thumbColor = Color(0xFF8B5CF6),
                        activeTrackColor = Color(0xFF8B5CF6),
                        inactiveTrackColor = readerTheme.text.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(8.dp))


        }
    }
}
