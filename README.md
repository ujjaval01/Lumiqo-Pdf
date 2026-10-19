# 🔒 Lumiqo — Modern Android PDF Reader & Utility Suite

> **CONFIDENTIAL & PRIVATE REPOSITORY**  
> This repository is private and intended solely for authorized contributors, co-owners, and team members. Unapproved sharing, distribution, or reproduction of this codebase or its underlying assets is strictly prohibited.

---

## 📱 About Lumiqo

**Lumiqo** is an all-in-one Android PDF manager, reader, and document manipulation suite built with Kotlin, Jetpack Compose, Material Design 3, Room, DataStore, PDFBox Android, Razorpay, and Firebase.

It features a dark-themed UI, intelligent local file scanning, real-time reactive state management, full offline capabilities, and a PDF editing toolkit.

---

## ✨ Key Features & Capabilities

### 📄 PDF Reader & Viewer
- **Native PDF Rendering**: Powered by Android's `PdfRenderer` with page thumbnails and continuous rendering.
- **Reading Progress & Memory**: Remembers last-read positions, page count, and bookmark locations per file.
- **Reading Themes**: Light, Dark, and Sepia modes for customizable reading comfort.

### 🛠️ PDF Manipulation Engine (`PdfService` & `PdfConverterEngine`)
- **Merge & Split**: Combine multiple PDFs or split a PDF into custom page ranges.
- **Compress PDF**: Quality-controlled image/content stream compression to reduce file sizes.
- **Page Operations**: Delete specific pages, extract page ranges, or reorder pages visually.
- **Security**: Password-protect (encrypt) and unlock (decrypt) PDF documents.
- **Watermarking**: Custom text watermarks with transparency and rotation support.
- **Format Converters**:
  - Image to PDF & PDF to High-Quality Images
  - Web to PDF (HTML/URL renderer)

### 📚 Document Management & Storage
- **Automatic Storage Scan**: Live `MediaStore` content observer scanning for external PDFs.
- **Storage Access Framework (SAF)**: Full integration for persistable URI permissions and document picker.
- **Reactive Database**: Room DB backing with live updates across Home, Library, Favorites, and Recents.
- **File Actions**: Search-as-you-type, sorting (Name, Date, Size), folder grouping, renaming, and safe deletion.

### 💳 Lumiqo Premium & Subscriptions
- **Razorpay SDK Integration**: Built-in payment gateway flow for upgrading to Lumiqo Premium.
- **In-App Benefits**: Unlocks unlimited tool operations, OCR capabilities, cloud sync, and ad-free experience.

### 🔔 Cloud Notifications
- **Firebase Cloud Messaging (FCM)**: Subscribed to app broadcast channels (`lumiqo_all`).
- **Firestore Notification Sync**: Real-time background synchronization for system announcements and updates.

---

## 🛠 Tech Stack & Architecture

| Layer / Concern | Tech / Library Used |
| :--- | :--- |
| **Language** | Kotlin 1.9+ / JVM 17 |
| **UI Framework** | Jetpack Compose + Material 3 |
| **Navigation** | Navigation Compose |
| **Architecture** | MVVM + Single Repository Pattern (`LumiqoRepository`) |
| **Asynchrony** | Kotlin Coroutines & `StateFlow` / `SharedFlow` |
| **Local Database** | Room DB (`2.6.1`) with KSP code generation |
| **Preferences** | Jetpack DataStore Preferences |
| **PDF Processing** | `com.tom-roush:pdfbox-android` + Android `PdfRenderer` |
| **Payments** | Razorpay Checkout Android SDK (`1.6.40`) |
| **Cloud & Messaging** | Firebase Cloud Messaging (FCM) + Cloud Firestore |

---

## 📂 Repository Structure

```
app/src/main/java/com/lumiqo/app/
├── MainActivity.kt                      # Main Activity, NavHost, Edge-to-Edge & Razorpay Callbacks
├── model/                               # Data Models
│   ├── PdfFile.kt
│   └── Notification.kt
├── data/                                # Data Layer & Local Persistence
│   ├── LumiqoRepository.kt              # Single Source of Truth for State & File Operations
│   └── local/
│       ├── LumiqoDatabase.kt            # Room Database
│       ├── PdfDao.kt                    # PDF Files DAO
│       ├── NotificationDao.kt           # Notifications DAO
│       └── Entities.kt                  # Room DB Entities & Mappers
├── service/                             # Background Services & Engines
│   ├── PdfService.kt                    # Asynchronous PDF Manipulation Workflows
│   ├── PdfConverterEngine.kt            # PDF Creation, Image Extraction & Converters
│   └── LumiqoMessagingService.kt        # FCM Push Notification Service
├── navigation/                          # Navigation Destinations & Routes
│   └── Dest.kt
├── ui/
│   ├── theme/                           # App Color Palette, Typography & Theme Manager
│   ├── components/                      # Reusable Cards, Bottom Bars, Headers & Dialogs
│   └── screens/                         # Composables for App Screens
│       ├── HomeScreen.kt                # Dashboard, Recents, Favorites & Quick Tools
│       ├── LibraryScreen.kt             # Searchable File Manager with Sheet Actions
│       ├── ReaderScreen.kt              # Native PDF Reader View
│       ├── ToolsScreen.kt               # PDF Tools Grid & Workflow Modals
│       ├── PricingScreen.kt             # Lumiqo Premium Subscription Screen
│       ├── SettingsScreen.kt            # App Preferences, Theme & Storage Settings
│       ├── NotificationScreen.kt        # App Notifications & Updates
│       ├── PermissionScreen.kt          # Storage Permission Onboarding
│       ├── SplashScreen.kt              # Animated App Launcher Splash
│       └── tools/                       # Interactive Tool Workflows (Merge, Split, etc.)
```

---

## 🚀 Contributor Onboarding & Setup

### 1. Prerequisites
- **Android Studio**: Koala (2024.1.1) or newer recommended.
- **JDK**: Java 17.
- **Android SDK**: `compileSdk = 35`, `minSdk = 24` (Android 7.0+).

### 2. Environment Configuration
1. Clone this private repository:
   ```bash
   git clone <private-repo-url>
   cd Lumiqo
   ```
2. Place `google-services.json` in the `app/` directory (request from repository owner for Firebase config).
3. Set your Razorpay Key ID in `gradle.properties`:
   ```properties
   RAZORPAY_KEY_ID="your_razorpay_key_id_here"
   ```

### 3. Building & Running
- Open the project in Android Studio.
- Sync Gradle dependencies (`app:assembleDebug`).
- Deploy to an Android device or emulator with API 24+.

---

## 🛡️ Contributor Workflow & Guidelines

1. **Branching Strategy**:
   - `main`: Production-ready code.
   - `feature/<feature-name>`: Feature development branches.
   - `fix/<bug-description>`: Bugfix branches.
2. **Pull Requests (PRs)**:
   - Ensure `./gradlew assembleDebug` compiles without errors before opening a PR.
   - Request review from core maintainers before merging to `main`.
3. **Security**:
   - **Do NOT commit credentials**, keystores, private API keys, or secret tokens into git.
