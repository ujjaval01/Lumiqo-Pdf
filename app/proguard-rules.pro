# Razorpay
-keep class com.razorpay.** {*;}
-dontwarn com.razorpay.**
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes Exceptions

# PDFBox-Android
-keep class com.tom_roush.pdfbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**

# Room
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.**

# Compose
-keepclassmembers class androidx.compose.runtime.Recomposer {
    private <init>(...);
}
