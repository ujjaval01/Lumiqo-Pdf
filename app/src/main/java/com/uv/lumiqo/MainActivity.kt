package com.uv.lumiqo

import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Window
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.uv.lumiqo.navigationbar.HomeScreen
import com.uv.lumiqo.navigationbar.LibraryScreen
import com.uv.lumiqo.navigationbar.SettingScreen
import com.uv.lumiqo.navigationbar.ToolScreen
import com.uv.lumiqo.pdfreader.PdfModel
import com.uv.lumiqo.pdfreader.PdfReaderScreen
import com.uv.lumiqo.pdfreader.PdfViewModel
import com.uv.lumiqo.pdfreader.PendingAction
import com.uv.lumiqo.ui.theme.LumiqoTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

// Screens mapping
sealed interface Screen {
    object Main : Screen
    data class PdfReader(val pdfUri: String, val displayName: String) : Screen
}

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: PdfViewModel
    private var pendingRenameInfo: Pair<String, String>? = null
    private var contentObserver: ContentObserver? = null

    // Launcher for MediaStore write/delete authorization requests on Android 10+
    private val intentSenderLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            pendingRenameInfo?.let { (uri, name) ->
                viewModel.onRenameApproved(uri, name)
            }
            pendingRenameInfo = null
            viewModel.scanPdfs()
            Toast.makeText(this, "Action completed successfully", Toast.LENGTH_SHORT).show()
        } else {
            pendingRenameInfo = null
            Toast.makeText(this, "Permission denied for action", Toast.LENGTH_SHORT).show()
        }
    }

    // Launcher for Storage Permission (Android 12 and below)
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.scanPdfs()
        } else {
            Toast.makeText(this, "Storage permission is required to list files.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        viewModel = PdfViewModel(applicationContext)

        // Listen for actions that require user consent (Android 10+)
        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.pendingAction.collectLatest { action ->
                    when (action) {
                        is PendingAction.Delete -> {
                            val request = IntentSenderRequest.Builder(action.pendingIntent.intentSender).build()
                            intentSenderLauncher.launch(request)
                        }
                        is PendingAction.Rename -> {
                            pendingRenameInfo = Pair(action.pdfUri, action.newName)
                            val request = IntentSenderRequest.Builder(action.pendingIntent.intentSender).build()
                            intentSenderLauncher.launch(request)
                        }
                    }
                }
            }
        }

        // Register ContentObserver to automatically refresh PDF list when MediaStore changes
        registerPdfContentObserver()

        // Handle permissions based on API level
        checkAndRequestStoragePermission()

        setContent {
            LumiqoTheme(darkTheme = true) {
                var currentScreen by remember { mutableStateOf<Screen>(Screen.Main) }

                when (val screen = currentScreen) {
                    is Screen.Main -> {
                        MainContainer(
                            viewModel = viewModel,
                            onOpenPdf = { pdf ->
                                viewModel.openPdf(pdf)
                                currentScreen = Screen.PdfReader(pdf.uriString, pdf.displayName)
                            }
                        )
                    }
                    is Screen.PdfReader -> {
                        PdfReaderScreen(
                            pdfName = screen.displayName,
                            pdfUri = screen.pdfUri,
                            onBack = {
                                currentScreen = Screen.Main
                                viewModel.scanPdfs() // Refresh lists on back
                            }
                        )
                    }
                }
            }
        }
    }

    private fun registerPdfContentObserver() {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                super.onChange(selfChange, uri)
                // Automatically refresh PDF list on background thread
                viewModel.scanPdfs()
            }
        }
        contentObserver = observer
        try {
            contentResolver.registerContentObserver(
                MediaStore.Files.getContentUri("external"),
                true,
                observer
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        contentObserver?.let {
            contentResolver.unregisterContentObserver(it)
        }
    }

    private fun checkAndRequestStoragePermission() {
        // Android 13+ (API 33+) does not use READ_EXTERNAL_STORAGE for document scanning
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.READ_EXTERNAL_STORAGE
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(android.Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }
    }
}

@Composable
fun MainContainer(
    viewModel: PdfViewModel,
    onOpenPdf: (PdfModel) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(1) } // Default to Library screen (index 1)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar(
                containerColor = Color(0xFF151426),
                tonalElevation = 8.dp
            ) {
                // Home Item
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                    label = { Text("Home") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color(0xFF8B5CF6),
                        selectedTextColor = Color(0xFF8B5CF6),
                        unselectedIconColor = Color(0xFF94A3B8),
                        unselectedTextColor = Color(0xFF94A3B8),
                        indicatorColor = Color(0xFF8B5CF6).copy(alpha = 0.15f)
                    )
                )

                // Library Item
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.LibraryBooks, contentDescription = "Library") },
                    label = { Text("Library") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color(0xFF8B5CF6),
                        selectedTextColor = Color(0xFF8B5CF6),
                        unselectedIconColor = Color(0xFF94A3B8),
                        unselectedTextColor = Color(0xFF94A3B8),
                        indicatorColor = Color(0xFF8B5CF6).copy(alpha = 0.15f)
                    )
                )

                // Tools Item
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Window, contentDescription = "Tools") },
                    label = { Text("Tools") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color(0xFF8B5CF6),
                        selectedTextColor = Color(0xFF8B5CF6),
                        unselectedIconColor = Color(0xFF94A3B8),
                        unselectedTextColor = Color(0xFF94A3B8),
                        indicatorColor = Color(0xFF8B5CF6).copy(alpha = 0.15f)
                    )
                )

                // Settings Item
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                    label = { Text("Settings") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color(0xFF8B5CF6),
                        selectedTextColor = Color(0xFF8B5CF6),
                        unselectedIconColor = Color(0xFF94A3B8),
                        unselectedTextColor = Color(0xFF94A3B8),
                        indicatorColor = Color(0xFF8B5CF6).copy(alpha = 0.15f)
                    )
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> HomeScreen(viewModel = viewModel, onContinueReading = onOpenPdf)
                1 -> LibraryScreen(viewModel = viewModel, onOpenPdf = onOpenPdf)
                2 -> ToolScreen()
                3 -> SettingScreen()
            }
        }
    }
}