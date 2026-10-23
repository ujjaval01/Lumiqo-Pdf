package com.lumiqo.app.data

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import com.lumiqo.app.data.local.LumiqoDatabase
import com.lumiqo.app.data.local.NotificationEntity
import com.lumiqo.app.data.local.toEntity
import com.lumiqo.app.data.local.toModel
import com.lumiqo.app.model.Notification
import com.lumiqo.app.model.PdfFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class StorageOpResult {
    data object Success : StorageOpResult()
    data class Error(val exception: Exception) : StorageOpResult()
    data class UserConsentRequired(val intentSender: IntentSender) : StorageOpResult()
}

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "lumiqo_prefs")

/**
 * Production-level Repository with Room Database persistence.
 */
object LumiqoRepository {

    private lateinit var database: LumiqoDatabase
    private lateinit var appContext: Context
    private val repositoryScope = CoroutineScope(Dispatchers.IO)

    private val PREMIUM_KEY = booleanPreferencesKey("is_premium")
    private val DAILY_GOAL_KEY = intPreferencesKey("daily_goal_minutes")
    private val MINUTES_READ_KEY = intPreferencesKey("minutes_read_today")
    private val THEME_KEY = stringPreferencesKey("theme_option")
    private val READING_DIRECTION_KEY = stringPreferencesKey("reading_direction")
    private val PAGE_VIEW_KEY = stringPreferencesKey("page_view_option")
    private val KEEP_SCREEN_ON_KEY = booleanPreferencesKey("keep_screen_on")
    private val ALWAYS_ASK_SAVE_LOCATION_KEY = booleanPreferencesKey("always_ask_save_location")
    private val CUSTOM_SAVE_PATH_KEY = stringPreferencesKey("custom_save_path")
    private val CUSTOM_SAVE_URI_KEY = stringPreferencesKey("custom_save_uri")
    private val QUICK_TOOLS_KEY = stringPreferencesKey("quick_tools_list")
    private val TODAY_DATE_KEY = stringPreferencesKey("today_date")
    private val TODAY_READING_SECONDS_KEY = longPreferencesKey("today_reading_seconds")

    val defaultQuickTools = listOf("merge_pdf", "image_to_pdf", "protect_pdf", "compress_pdf")

    private val _quickToolsList = MutableStateFlow(defaultQuickTools)
    val quickToolsList = _quickToolsList.asStateFlow()

    private val _todayReadingSeconds = MutableStateFlow(0L)
    val todayReadingSeconds = _todayReadingSeconds.asStateFlow()

    // Observable flows for the UI
    val allFilesFlow: Flow<List<PdfFile>> by lazy { 
        database.pdfDao().getAllFiles().map { list -> list.map { it.toModel() } }
    }
    
    val favoriteFilesFlow: Flow<List<PdfFile>> by lazy {
        database.pdfDao().getFavoriteFiles().map { list -> list.map { it.toModel() } }
    }

    val recentFilesFlow: Flow<List<PdfFile>> by lazy {
        database.pdfDao().getRecentFiles().map { list -> list.map { it.toModel() } }
    }

    // Premium status flow
    private val _isPremium = MutableStateFlow(false)
    val isPremium = _isPremium.asStateFlow()

    // Daily Goal flows
    private val _dailyGoalMinutes = MutableStateFlow(30)
    val dailyGoalMinutes = _dailyGoalMinutes.asStateFlow()

    private val _minutesReadToday = MutableStateFlow(15)
    val minutesReadToday = _minutesReadToday.asStateFlow()

    private val _themeOption = MutableStateFlow("System")
    val themeOption = _themeOption.asStateFlow()

    private val _readingDirection = MutableStateFlow("Vertical")
    val readingDirection = _readingDirection.asStateFlow()

    private val _pageViewOption = MutableStateFlow("Fit Width")
    val pageViewOption = _pageViewOption.asStateFlow()

    private val _keepScreenOn = MutableStateFlow(true)
    val keepScreenOn = _keepScreenOn.asStateFlow()

    private val _alwaysAskSaveLocation = MutableStateFlow(true)
    val alwaysAskSaveLocation = _alwaysAskSaveLocation.asStateFlow()

    private val _customSavePath = MutableStateFlow("Documents/Lumiqo")
    val customSavePath = _customSavePath.asStateFlow()

    private val _customSaveUri = MutableStateFlow("")
    val customSaveUri = _customSaveUri.asStateFlow()

    @Volatile
    private var initialized = false

    private var settingsJob: Job? = null
    private var legacySyncJob: Job? = null

    // Notification flows from Room DB
    val notificationsFlow: Flow<List<Notification>> by lazy {
        database.notificationDao().getAllNotifications().map { list -> list.map { it.toModel() } }
    }

    val unreadNotificationCount: Flow<Int> by lazy {
        database.notificationDao().getUnreadCount()
    }

    // For compatibility with current UI code during migration
    val files = mutableStateListOf<PdfFile>()
    val recentIds = mutableStateListOf<String>()

    val languageOption = mutableStateOf("English")
    val cacheSizeMb = mutableStateOf(45.6)

    fun init(context: Context) {
        // Guard against double-init: launching duplicate collectors would leak
        // memory and re-register the MediaStore content observer.
        if (initialized) return
        initialized = true

        appContext = context.applicationContext
        database = LumiqoDatabase.getDatabase(appContext)
        registerObserver(appContext)
        
        // Initialize default notifications in Room if empty
        repositoryScope.launch {
            database.notificationDao().getAllNotifications().collect { list ->
                if (list.isEmpty()) {
                    val initialNotifications = listOf(
                        NotificationEntity(
                            id = "welcome_1",
                            title = "Welcome to Lumiqo!",
                            message = "Thank you for choosing Lumiqo for your PDF reading needs. Start by adding some files to your library.",
                            timestampMs = System.currentTimeMillis(),
                            type = "Info",
                            isRead = false,
                            route = "library"
                        ),
                        NotificationEntity(
                            id = "update_1",
                            title = "Lumiqo Premium Coming Soon",
                            message = "Stay tuned for upcoming premium features including PDF conversion and cloud sync!",
                            timestampMs = System.currentTimeMillis() - 7200000,
                            type = "Update",
                            isRead = true,
                            route = "pricing"
                        )
                    )
                    database.notificationDao().insertNotifications(initialNotifications)
                }
            }
        }

        // Load settings status. DataStore.data is a hot, never-completing flow;
        // collecting it for the lifetime of the process is the intended usage.
        // The collector is tracked so it can be cancelled via shutdown().
        settingsJob = repositoryScope.launch {
            appContext.dataStore.data.collect { prefs ->
                _isPremium.value = prefs[PREMIUM_KEY] ?: false
                _dailyGoalMinutes.value = prefs[DAILY_GOAL_KEY] ?: 30
                _themeOption.value = prefs[THEME_KEY] ?: "System"
                _readingDirection.value = prefs[READING_DIRECTION_KEY] ?: "Vertical"
                _pageViewOption.value = prefs[PAGE_VIEW_KEY] ?: "Fit Width"
                _keepScreenOn.value = prefs[KEEP_SCREEN_ON_KEY] ?: true
                _alwaysAskSaveLocation.value = prefs[ALWAYS_ASK_SAVE_LOCATION_KEY] ?: true
                _customSavePath.value = prefs[CUSTOM_SAVE_PATH_KEY] ?: "Documents/Lumiqo"
                _customSaveUri.value = prefs[CUSTOM_SAVE_URI_KEY] ?: ""

                val savedToolsStr = prefs[QUICK_TOOLS_KEY] ?: ""
                if (savedToolsStr.isNotBlank()) {
                    _quickToolsList.value = savedToolsStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                } else {
                    _quickToolsList.value = defaultQuickTools
                }

                val savedDate = prefs[TODAY_DATE_KEY] ?: ""
                val currentDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                if (savedDate == currentDate) {
                    val savedSecs = prefs[TODAY_READING_SECONDS_KEY] ?: 0L
                    _todayReadingSeconds.value = savedSecs
                    _minutesReadToday.value = (savedSecs / 60L).toInt()
                } else {
                    _todayReadingSeconds.value = 0L
                    _minutesReadToday.value = 0
                }
            }
        }

        // Sync the legacy lists with the database
        legacySyncJob = repositoryScope.launch {
            allFilesFlow.collect { list ->
                withContext(Dispatchers.Main) {
                    files.clear()
                    files.addAll(list)
                }
            }
        }
    }

    /**
     * Shuts down long-running collectors started by [init]. Safe to call
     * multiple times; useful for tests and process cleanup.
     */
    fun shutdown() {
        settingsJob?.cancel()
        legacySyncJob?.cancel()
        settingsJob = null
        legacySyncJob = null
    }

    fun setPremium(enabled: Boolean) {
        repositoryScope.launch {
            appContext.dataStore.edit { it[PREMIUM_KEY] = enabled }
        }
    }

    fun setDailyGoal(minutes: Int) {
        repositoryScope.launch {
            appContext.dataStore.edit { it[DAILY_GOAL_KEY] = minutes }
        }
    }

    fun setQuickTools(toolIds: List<String>) {
        val cleanList = toolIds.take(4)
        _quickToolsList.value = cleanList
        repositoryScope.launch {
            appContext.dataStore.edit { prefs ->
                prefs[QUICK_TOOLS_KEY] = cleanList.joinToString(",")
            }
        }
    }

    fun addActiveReadingSeconds(seconds: Long) {
        if (seconds <= 0) return
        val newTotal = _todayReadingSeconds.value + seconds
        _todayReadingSeconds.value = newTotal
        _minutesReadToday.value = (newTotal / 60L).toInt()
        repositoryScope.launch {
            appContext.dataStore.edit { prefs ->
                val currentDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                prefs[TODAY_DATE_KEY] = currentDate
                prefs[TODAY_READING_SECONDS_KEY] = newTotal
            }
        }
    }

    fun checkDateAndResetIfNeeded(currentDate: String) {
        repositoryScope.launch {
            appContext.dataStore.data.first().let { prefs ->
                val savedDate = prefs[TODAY_DATE_KEY] ?: ""
                if (savedDate.isNotEmpty() && savedDate != currentDate) {
                    _todayReadingSeconds.value = 0L
                    _minutesReadToday.value = 0
                    appContext.dataStore.edit { p ->
                        p[TODAY_DATE_KEY] = currentDate
                        p[TODAY_READING_SECONDS_KEY] = 0L
                    }
                }
            }
        }
    }

    fun setTheme(theme: String) {
        repositoryScope.launch {
            appContext.dataStore.edit { it[THEME_KEY] = theme }
        }
    }

    fun setReadingDirection(direction: String) {
        repositoryScope.launch {
            appContext.dataStore.edit { it[READING_DIRECTION_KEY] = direction }
        }
    }

    fun setPageViewOption(option: String) {
        repositoryScope.launch {
            appContext.dataStore.edit { it[PAGE_VIEW_KEY] = option }
        }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        repositoryScope.launch {
            appContext.dataStore.edit { it[KEEP_SCREEN_ON_KEY] = enabled }
        }
    }

    fun setAlwaysAskSaveLocation(enabled: Boolean) {
        repositoryScope.launch {
            appContext.dataStore.edit { it[ALWAYS_ASK_SAVE_LOCATION_KEY] = enabled }
        }
    }

    fun setCustomSaveLocation(path: String, uriString: String) {
        repositoryScope.launch {
            appContext.dataStore.edit { prefs ->
                prefs[CUSTOM_SAVE_PATH_KEY] = path
                prefs[CUSTOM_SAVE_URI_KEY] = uriString
            }
        }
    }

    fun addNotification(notification: Notification) {
        repositoryScope.launch {
            database.notificationDao().insertNotification(notification.toEntity())
        }
    }

    fun markNotificationAsRead(id: String) {
        repositoryScope.launch {
            database.notificationDao().markAsRead(id)
        }
    }

    fun markNotificationAsUnread(id: String) {
        repositoryScope.launch {
            database.notificationDao().setReadState(id, false)
        }
    }

    fun markAllNotificationsAsRead() {
        repositoryScope.launch {
            database.notificationDao().markAllAsRead()
        }
    }

    fun deleteNotification(id: String) {
        repositoryScope.launch {
            database.notificationDao().deleteById(id)
        }
    }

    fun clearAllNotifications() {
        repositoryScope.launch {
            database.notificationDao().clearAll()
        }
    }

    fun syncNotificationsFromFirestore() {
        // Use the coroutine-aware await() instead of nesting an
        // addOnlistener inside a launch. The callback form leaks the
        // listener and re-fires on every invocation.
        repositoryScope.launch {
            try {
                val snapshot = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("notifications")
                    .limit(50)
                    .get()
                    .await()

                val remoteEntities = snapshot.documents.mapNotNull { doc ->
                    val id = doc.getString("notificationId") ?: doc.id
                    val title = doc.getString("title") ?: return@mapNotNull null
                    val message = doc.getString("message") ?: doc.getString("body") ?: ""
                    val type = doc.getString("type") ?: "Info"
                    val route = doc.getString("route")
                    val timestampMs = doc.getLong("timestampMs")
                        ?: doc.getTimestamp("createdAt")?.toDate()?.time
                        ?: System.currentTimeMillis()

                    NotificationEntity(
                        id = id,
                        title = title,
                        message = message,
                        timestampMs = timestampMs,
                        type = type,
                        isRead = false,
                        route = route
                    )
                }

                if (remoteEntities.isNotEmpty()) {
                    database.notificationDao().insertNotifications(remoteEntities)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun toggleFavorite(id: String) {
        repositoryScope.launch {
            val file = database.pdfDao().getFileById(id)
            file?.let {
                database.pdfDao().updateFile(it.copy(isFavorite = !it.isFavorite))
            }
        }
    }

    fun deleteFile(id: String) {
        repositoryScope.launch {
            database.pdfDao().deleteById(id)
        }
    }

    fun renameFile(id: String, newName: String) {
        repositoryScope.launch {
            val file = database.pdfDao().getFileById(id)
            file?.let {
                database.pdfDao().updateFile(it.copy(name = newName))
            }
        }
    }

    fun fileById(id: String): PdfFile? = files.find { it.id == id }

    fun clearCache() {
        cacheSizeMb.value = 0.0
    }

    fun continueReadingFile(): PdfFile? = files.find { it.progressPercent in 1..99 }

    fun favorites(): List<PdfFile> = files.filter { it.isFavorite }

    fun recents(): List<PdfFile> = files.take(10) // Simplified for now, the flow handles real recents

    fun addFile(file: PdfFile) {
        repositoryScope.launch {
            val roundedSize = Math.round(file.sizeMb * 10.0) / 10.0
            val existingByUri = file.uri?.let { database.pdfDao().getFileByUri(it) }
            val existingByNameSize = database.pdfDao().getFileByNameAndSize(file.name, roundedSize)
            val existing = existingByUri ?: existingByNameSize

            if (existing != null) {
                database.pdfDao().updateFile(existing.copy(
                    name = file.name,
                    sizeMb = roundedSize,
                    pageCount = if (file.pageCount > 1) file.pageCount else existing.pageCount,
                    lastAccessed = System.currentTimeMillis()
                ))
            } else {
                database.pdfDao().insertFile(file.copy(sizeMb = roundedSize).toEntity(lastAccessed = System.currentTimeMillis()))
            }
            database.pdfDao().removeDuplicates()
        }
    }

    fun updateProgress(id: String, progress: Int) {
        repositoryScope.launch {
            val file = database.pdfDao().getFileById(id)
            file?.let {
                database.pdfDao().updateFile(it.copy(
                    progressPercent = progress,
                    lastAccessed = System.currentTimeMillis()
                ))
            }
        }
    }

    private var contentObserver: ContentObserver? = null

    fun registerObserver(context: Context) {
        try {
            if (contentObserver != null) return
            
            contentObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean, uri: Uri?) {
                    super.onChange(selfChange, uri)
                    scanFiles(context)
                }
            }
            
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Files.getContentUri("external")
            }
            
            context.contentResolver.registerContentObserver(
                collection,
                true,
                contentObserver!!
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun scanFiles(context: Context) {
        repositoryScope.launch {
            val projection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                arrayOf(
                    MediaStore.Files.FileColumns._ID,
                    MediaStore.Files.FileColumns.DISPLAY_NAME,
                    MediaStore.Files.FileColumns.SIZE,
                    MediaStore.Files.FileColumns.DATE_MODIFIED,
                    MediaStore.Files.FileColumns.RELATIVE_PATH
                )
            } else {
                arrayOf(
                    MediaStore.Files.FileColumns._ID,
                    MediaStore.Files.FileColumns.DISPLAY_NAME,
                    MediaStore.Files.FileColumns.SIZE,
                    MediaStore.Files.FileColumns.DATE_MODIFIED,
                    MediaStore.Files.FileColumns.DATA
                )
            }
            
            val selection = "${MediaStore.Files.FileColumns.MIME_TYPE} = ?"
            val selectionArgs = arrayOf("application/pdf")
            
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Files.getContentUri("external")
            }

            val foundIds = mutableSetOf<String>()

            try {
                context.contentResolver.query(
                    collection,
                    projection,
                    selection,
                    selectionArgs,
                    "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
                )?.use { cursor ->
                    val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                    val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                    val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idColumn).toString()
                        foundIds.add(id)
                        
                        val name = cursor.getString(nameColumn) ?: "Unknown.pdf"
                        val size = cursor.getLong(sizeColumn) / (1024.0 * 1024.0)
                        val dateLong = cursor.getLong(dateColumn) * 1000
                        val date = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(dateLong))
                        
                        val contentUri = ContentUris.withAppendedId(collection, cursor.getLong(idColumn))
                        
                        val relativePath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            val relativePathColumn = cursor.getColumnIndex(MediaStore.Files.FileColumns.RELATIVE_PATH)
                            if (relativePathColumn != -1) cursor.getString(relativePathColumn) else null
                        } else {
                            val dataColumn = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                            if (dataColumn != -1) {
                                val dataPath = cursor.getString(dataColumn)
                                if (dataPath != null) {
                                    val f = File(dataPath)
                                    val parent = f.parentFile
                                    if (parent != null) {
                                        @Suppress("DEPRECATION")
                                        val extStorage = Environment.getExternalStorageDirectory().absolutePath
                                        if (parent.absolutePath.startsWith(extStorage)) {
                                            parent.absolutePath.substringAfter(extStorage).trim('/') + "/"
                                        } else {
                                            parent.name
                                        }
                                    } else null
                                } else null
                            } else null
                        }
                        
                        val folderName = if (!relativePath.isNullOrBlank()) {
                            relativePath.trim('/')
                        } else {
                            "All Files"
                        }
                        
                        val roundedSize = Math.round(size * 10.0) / 10.0
                        val existingById = database.pdfDao().getFileById(id)
                        val existingByUri = database.pdfDao().getFileByUri(contentUri.toString())
                        val existingByNameSize = database.pdfDao().getFileByNameAndSize(name, roundedSize)
                        val existing = existingById ?: existingByUri ?: existingByNameSize

                        if (existing == null) {
                            database.pdfDao().insertFile(PdfFile(
                                id = id,
                                name = name,
                                sizeMb = roundedSize,
                                dateLabel = date,
                                uri = contentUri.toString(),
                                folder = folderName
                            ).toEntity(lastAccessed = dateLong))
                        } else {
                            database.pdfDao().updateFile(existing.copy(
                                id = id,
                                name = name,
                                sizeMb = roundedSize,
                                dateLabel = date,
                                uri = contentUri.toString(),
                                folder = folderName
                            ))
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            try {
                cleanOrphanedFiles(context)
                val dbFiles = database.pdfDao().getAllFiles().first()
                dbFiles.forEach { dbFile ->
                    val isMediaStoreId = dbFile.id.all { it.isDigit() }
                    if (isMediaStoreId && dbFile.id !in foundIds) {
                        database.pdfDao().deleteById(dbFile.id)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun isUriAccessible(context: Context, uriStr: String?): Boolean {
        if (uriStr.isNullOrBlank()) return false
        return try {
            val uri = Uri.parse(uriStr)
            if (uri.scheme == "file") {
                val path = uri.path
                path != null && File(path).exists()
            } else {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    pfd.statSize > 0
                } ?: false
            }
        } catch (e: Exception) {
            false
        }
    }

    suspend fun cleanOrphanedFiles(context: Context) {
        try {
            database.pdfDao().deleteDummyFiles()
            val dbFiles = database.pdfDao().getAllFilesList()
            dbFiles.forEach { entity ->
                val accessible = isUriAccessible(context, entity.uri)
                if (!accessible || entity.sizeMb <= 0.0) {
                    database.pdfDao().deleteById(entity.id)
                }
            }
            database.pdfDao().removeDuplicates()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun getFilePathFromUri(context: Context, uri: Uri): String? {
        if (uri.scheme == "file") return uri.path
        if (uri.scheme == "content") {
            try {
                context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                        if (idx != -1) {
                            val path = cursor.getString(idx)
                            if (!path.isNullOrBlank()) return path
                        }
                    }
                }
            } catch (_: Exception) {}

            val pathStr = uri.toString()
            if (pathStr.contains("primary%3A") || pathStr.contains("primary:")) {
                val encodedPath = pathStr.substringAfter("primary%3A").substringAfter("primary:")
                val decodedPath = Uri.decode(encodedPath)
                val file = File(Environment.getExternalStorageDirectory(), decodedPath)
                if (file.exists()) return file.absolutePath
            } else if (pathStr.contains("raw%3A") || pathStr.contains("raw:")) {
                val rawPath = Uri.decode(pathStr.substringAfter("raw%3A").substringAfter("raw:"))
                val file = File(rawPath)
                if (file.exists()) return file.absolutePath
            }
        }
        return uri.path
    }

    suspend fun deleteFileFromStorage(context: Context, pdfFile: PdfFile): StorageOpResult {
        val uriStr = pdfFile.uri ?: return StorageOpResult.Error(Exception("No URI available for this file"))
        val uri = Uri.parse(uriStr)
        
        return try {
            // 1. Try direct ContentResolver delete first
            try {
                val deleted = context.contentResolver.delete(uri, null, null)
                if (deleted > 0) {
                    database.pdfDao().deleteById(pdfFile.id)
                    return StorageOpResult.Success
                }
            } catch (se: SecurityException) {
                if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
                    val rse = se as? RecoverableSecurityException
                    if (rse != null) {
                        return StorageOpResult.UserConsentRequired(rse.userAction.actionIntent.intentSender)
                    }
                }
            } catch (_: Exception) {}

            // 2. On Android 11+ (API 30+), try MediaStore.createDeleteRequest if it is a MediaStore URI
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val isMediaStoreUri = uri.authority == MediaStore.AUTHORITY || uri.toString().contains("media/external")
                if (isMediaStoreUri) {
                    try {
                        val pendingIntent = MediaStore.createDeleteRequest(context.contentResolver, listOf(uri))
                        return StorageOpResult.UserConsentRequired(pendingIntent.intentSender)
                    } catch (e: Exception) {
                        // MediaStore.createDeleteRequest threw IllegalArgumentException ("All requested items must be MediaStore items")
                        // Fall back to SAF/File/DB deletion below
                    }
                }
            }

            // 3. Fallback: SAF DocumentContract delete
            if (DocumentsContract.isDocumentUri(context, uri)) {
                try {
                    if (DocumentsContract.deleteDocument(context.contentResolver, uri)) {
                        database.pdfDao().deleteById(pdfFile.id)
                        return StorageOpResult.Success
                    }
                } catch (_: Exception) {}
            }

            // 4. Fallback: Direct java.io.File delete
            val filePath = getFilePathFromUri(context, uri)
            if (!filePath.isNullOrEmpty()) {
                try {
                    val fileOnDisk = File(filePath)
                    if (fileOnDisk.exists()) {
                        fileOnDisk.delete()
                    }
                } catch (_: Exception) {}
            }

            // 5. Always delete from app's local database so dead/stale files are removed
            database.pdfDao().deleteById(pdfFile.id)
            StorageOpResult.Success
        } catch (e: Exception) {
            e.printStackTrace()
            try {
                database.pdfDao().deleteById(pdfFile.id)
            } catch (_: Exception) {}
            StorageOpResult.Success
        }
    }

    suspend fun renameFileInStorage(context: Context, pdfFile: PdfFile, newName: String): StorageOpResult {
        val uriStr = pdfFile.uri ?: return StorageOpResult.Error(Exception("No URI available for this file"))
        val uri = Uri.parse(uriStr)
        val cleanName = if (newName.endsWith(".pdf", ignoreCase = true)) newName else "$newName.pdf"
        
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Files.FileColumns.DISPLAY_NAME, cleanName)
            }
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val isMediaStoreUri = uri.authority == MediaStore.AUTHORITY || uri.toString().contains("media/external")
                if (isMediaStoreUri) {
                    try {
                        context.contentResolver.update(uri, values, null, null)
                        val entity = database.pdfDao().getFileById(pdfFile.id)
                        if (entity != null) {
                            database.pdfDao().updateFile(entity.copy(name = cleanName))
                        }
                        StorageOpResult.Success
                    } catch (securityException: SecurityException) {
                        try {
                            val pendingIntent = MediaStore.createWriteRequest(context.contentResolver, listOf(uri))
                            StorageOpResult.UserConsentRequired(pendingIntent.intentSender)
                        } catch (e: Exception) {
                            val entity = database.pdfDao().getFileById(pdfFile.id)
                            if (entity != null) {
                                database.pdfDao().updateFile(entity.copy(name = cleanName))
                            }
                            StorageOpResult.Success
                        }
                    }
                } else {
                    try {
                        val newUri = DocumentsContract.renameDocument(context.contentResolver, uri, cleanName)
                        val entity = database.pdfDao().getFileById(pdfFile.id)
                        if (entity != null) {
                            database.pdfDao().updateFile(entity.copy(name = cleanName, uri = newUri?.toString() ?: entity.uri))
                        }
                        StorageOpResult.Success
                    } catch (e: Exception) {
                        StorageOpResult.Error(e)
                    }
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    context.contentResolver.update(uri, values, null, null)
                    val entity = database.pdfDao().getFileById(pdfFile.id)
                    if (entity != null) {
                        database.pdfDao().updateFile(entity.copy(name = cleanName))
                    }
                    StorageOpResult.Success
                } catch (securityException: SecurityException) {
                    val recoverableSecurityException = securityException as? RecoverableSecurityException
                        ?: throw securityException
                    StorageOpResult.UserConsentRequired(recoverableSecurityException.userAction.actionIntent.intentSender)
                }
            } else {
                val updated = context.contentResolver.update(uri, values, null, null)
                if (updated <= 0) {
                    val path = uri.path
                    if (path != null) {
                        val f = File(path)
                        if (f.exists()) {
                            val newFile = File(f.parent, cleanName)
                            f.renameTo(newFile)
                        }
                    }
                }
                val entity = database.pdfDao().getFileById(pdfFile.id)
                if (entity != null) {
                    database.pdfDao().updateFile(entity.copy(name = cleanName))
                }
                StorageOpResult.Success
            }
        } catch (e: Exception) {
            e.printStackTrace()
            StorageOpResult.Error(e)
        }
    }

    fun confirmDeletion(context: Context, fileId: String) {
        repositoryScope.launch {
            val file = database.pdfDao().getFileById(fileId)
            if (file != null && file.uri != null) {
                try {
                    context.contentResolver.delete(Uri.parse(file.uri), null, null)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            database.pdfDao().deleteById(fileId)
        }
    }

    fun confirmRename(context: Context, fileId: String, cleanName: String) {
        repositoryScope.launch {
            val file = database.pdfDao().getFileById(fileId)
            if (file != null && file.uri != null) {
                try {
                    val values = ContentValues().apply {
                        put(MediaStore.Files.FileColumns.DISPLAY_NAME, cleanName)
                    }
                    context.contentResolver.update(Uri.parse(file.uri), values, null, null)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                database.pdfDao().updateFile(file.copy(name = cleanName))
            }
        }
    }
}
