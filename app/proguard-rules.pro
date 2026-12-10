# ProGuard / R8 rules for HISBAN Lirboyo release builds

# Preserve Firebase Firestore models and @Keep annotated classes
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}
-keep class com.example.data.** { *; }

# Preserve Credential Manager & Google Identity Services
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Preserve ZXing barcode scanning & generation
-keep class com.google.zxing.** { *; }

# Keep helpful stack trace line numbers for crash diagnostics
-keepattributes SourceFile,LineNumberTable
