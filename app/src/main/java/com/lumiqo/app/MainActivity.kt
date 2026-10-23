package com.lumiqo.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.google.firebase.messaging.FirebaseMessaging
import com.lumiqo.app.data.LumiqoRepository
import com.lumiqo.app.model.PdfFile
import com.lumiqo.app.navigation.Dest
import com.lumiqo.app.service.PdfService
import com.lumiqo.app.ui.components.LumiqoBottomBar
import com.lumiqo.app.ui.screens.AboutScreen
import com.lumiqo.app.ui.screens.HomeScreen
import com.lumiqo.app.ui.screens.LibraryScreen
import com.lumiqo.app.ui.screens.NotificationScreen
import com.lumiqo.app.ui.screens.PermissionScreen
import com.lumiqo.app.ui.screens.PricingScreen
import com.lumiqo.app.ui.screens.ReaderScreen
import com.lumiqo.app.ui.screens.SettingsScreen
import com.lumiqo.app.ui.screens.SplashScreen
import com.lumiqo.app.ui.screens.ToolsScreen
import com.lumiqo.app.ui.theme.LumiqoTheme
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.round

class MainActivity : ComponentActivity(), PaymentResultWithDataListener {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Initialize Repository with Database
        LumiqoRepository.init(this)
        PdfService.init(this)

        // Sync Firestore notifications & subscribe to FCM topic
        LumiqoRepository.syncNotificationsFromFirestore()
        try {
            FirebaseMessaging.getInstance().subscribeToTopic("lumiqo_all")
        } catch (e: Exception) {
            e.printStackTrace()
        }

        enableEdgeToEdge()
        setContent {
            LumiqoTheme {
                LumiqoApp(intent = intent)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    /**
     * Secure Payment Success Handler
     * Note: In production, you must verify the signature on your backend.
     */
    override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
        val msg = "Payment Successful: $razorpayPaymentId"
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
        Log.d("LumiqoPayment", "Payment ID: ${paymentData?.paymentId}")
        Log.d("LumiqoPayment", "Signature: ${paymentData?.signature}")
        
        // Grant Premium access
        LumiqoRepository.setPremium(true)
    }

    override fun onPaymentError(errorCode: Int, response: String?, paymentData: PaymentData?) {
        val msg = "Payment Failed ($errorCode): $response"
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
        Log.e("LumiqoPayment", "Error Data: ${paymentData?.data}")
    }
}

@Composable
fun LumiqoApp(intent: Intent? = null) {
    val context = LocalContext.current
    val navController = rememberNavController()

    LaunchedEffect(intent) {
        intent?.let { handleNotificationIntent(it, navController) }
    }
    
    // File Picker Launcher
    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            uri?.let {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        it,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                    val metadata = getFileMetadata(context, it)
                    LumiqoRepository.addFile(metadata)
                    navController.navigate(Dest.Library.route)
                } catch (e: Exception) {
                    Toast.makeText(context, "Failed to open file: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    )

    val navBackStackEntry = navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry.value?.destination?.route

    val showBottomBar = currentRoute != Dest.Splash.route && 
                       currentRoute != Dest.Permission.route && 
                       currentRoute != Dest.Reader.route && 
                       currentRoute != Dest.Pricing.route

    Scaffold(
        bottomBar = { if (showBottomBar) LumiqoBottomBar(navController) }
    ) { padding ->
        LumiqoNavHost(
            navController = navController,
            onAddFile = { pickerLauncher.launch(arrayOf("application/pdf")) },
            modifier = if (showBottomBar) Modifier.padding(padding) else Modifier
        )
    }
}

@Composable
private fun LumiqoNavHost(
    navController: NavHostController, 
    onAddFile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    
    NavHost(
        navController = navController,
        startDestination = Dest.Splash.route,
        modifier = modifier
    ) {
        composable(Dest.Splash.route) {
            SplashScreen(onLoadingComplete = {
                val hasPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    true
                } else {
                    ContextCompat.checkSelfPermission(
                        context, 
                        Manifest.permission.READ_EXTERNAL_STORAGE
                    ) == PackageManager.PERMISSION_GRANTED
                }
                
                if (hasPermission) {
                    LumiqoRepository.scanFiles(context)
                    navController.navigate(Dest.Home.route) {
                        popUpTo(Dest.Splash.route) { inclusive = true }
                    }
                } else {
                    navController.navigate(Dest.Permission.route) {
                        popUpTo(Dest.Splash.route) { inclusive = true }
                    }
                }
            })
        }
        composable(Dest.Permission.route) {
            PermissionScreen(onPermissionGranted = {
                LumiqoRepository.scanFiles(context)
                navController.navigate(Dest.Home.route) {
                    popUpTo(Dest.Permission.route) { inclusive = true }
                }
            })
        }
        composable(Dest.Home.route) {
            HomeScreen(
                onFileClick = { id -> navController.navigate(Dest.Reader.build(id)) },
                onSeeAllRecent = { navController.navigate(Dest.Library.route) },
                onSeeAllFavorites = { navController.navigate(Dest.Library.route) },
                onToolClick = { navController.navigate(Dest.Tools.route) },
                onPremiumClick = { navController.navigate(Dest.Pricing.route) },
                onNotificationClick = { navController.navigate(Dest.Notifications.route) }
            )
        }
        composable(Dest.Notifications.route) {
            NotificationScreen(onBack = { navController.popBackStack() })
        }
        composable(Dest.Favorites.route) {
            LibraryScreen(
                onFileClick = { id -> navController.navigate(Dest.Reader.build(id)) },
                onAddClick = onAddFile,
                initialTab = "FAVORITES"
            )
        }
        composable(Dest.Library.route) {
            LibraryScreen(
                onFileClick = { id -> navController.navigate(Dest.Reader.build(id)) },
                onAddClick = onAddFile,
                initialTab = "ALL"
            )
        }
        composable(Dest.Tools.route) {
            ToolsScreen(
                onUpgradeClick = { navController.navigate(Dest.Pricing.route) },
                onOpenInReader = { fileId -> navController.navigate(Dest.Reader.build(fileId)) }
            )
        }
        composable(Dest.Pricing.route) {
            PricingScreen(onBack = { navController.popBackStack() })
        }
        composable(Dest.Settings.route) {
            SettingsScreen(onAboutClick = { navController.navigate(Dest.About.route) })
        }
        composable(Dest.About.route) {
            AboutScreen(onBack = { navController.popBackStack() })
        }
        composable(Dest.Reader.route) { backStackEntry ->
            val fileId = backStackEntry.arguments?.getString("fileId") ?: ""
            ReaderScreen(fileId = fileId, onBack = { navController.popBackStack() })
        }
    }
}

fun getFileMetadata(context: Context, uri: Uri): PdfFile {
    var name = "Unknown.pdf"
    var size = 0.0
    var pages = 1
    
    val mediaStoreId = if (uri.authority == "media" || uri.toString().contains("content://media/")) {
        uri.lastPathSegment?.takeIf { it.all { char -> char.isDigit() } }
    } else null

    val fileId = mediaStoreId ?: abs(uri.toString().hashCode()).toString()

    try {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex != -1) name = cursor.getString(nameIndex) ?: "Unknown.pdf"
                if (sizeIndex != -1) size = cursor.getLong(sizeIndex) / (1024.0 * 1024.0)
            }
        }
        
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                pages = renderer.pageCount
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
    
    return PdfFile(
        id = fileId,
        name = name,
        sizeMb = round(size * 10.0) / 10.0,
        dateLabel = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date()),
        uri = uri.toString(),
        pageCount = pages
    )
}

private fun handleNotificationIntent(intent: Intent, navController: NavHostController) {
    val notificationId = intent.getStringExtra("notification_id")
    val route = intent.getStringExtra("notification_route")

    if (!notificationId.isNullOrBlank()) {
        LumiqoRepository.markNotificationAsRead(notificationId)
    }

    if (!route.isNullOrBlank()) {
        val validRoutes = listOf("home", "library", "tools", "settings", "pricing", "about", "notifications")
        val isValid = validRoutes.any { route.startsWith(it) } || route.startsWith("reader/")
        if (isValid) {
            try {
                navController.navigate(route)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
