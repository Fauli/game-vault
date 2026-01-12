# ProGuard rules for Board Game Vault
# These rules are required when isMinifyEnabled = true in build.gradle.kts

# ============================================================================
# KOTLINX SERIALIZATION
# ============================================================================
# Keep @Serializable classes and their generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

# Keep serializers for all @Serializable classes
-keep,includedescriptorclasses class ch.sbebe.boardgames.**$$serializer { *; }
-keepclassmembers class ch.sbebe.boardgames.** {
    *** Companion;
}
-keepclasseswithmembers class ch.sbebe.boardgames.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Kotlinx serialization core
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# ============================================================================
# KTOR CLIENT
# ============================================================================
# Keep Ktor classes used via reflection
-keep class io.ktor.** { *; }
-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.atomicfu.**
-dontwarn io.netty.**
-dontwarn com.typesafe.**
-dontwarn org.slf4j.**

# OkHttp (Ktor engine)
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-keep class okio.** { *; }

# ============================================================================
# ROOM DATABASE
# ============================================================================
# Keep Room entities and DAOs
-keep class ch.sbebe.boardgames.data.local.entity.** { *; }
-keep class ch.sbebe.boardgames.data.local.*Dao { *; }
-keep class ch.sbebe.boardgames.data.local.*Dao_Impl { *; }
-keep class ch.sbebe.boardgames.data.local.AppDatabase { *; }
-keep class ch.sbebe.boardgames.data.local.Converters { *; }

# Room migrations
-keep class ch.sbebe.boardgames.data.local.MigrationsKt { *; }

# ============================================================================
# HILT / DAGGER
# ============================================================================
# Keep Hilt-generated components
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keep class * extends dagger.hilt.android.internal.managers.ComponentSupplier { *; }
-keep class * extends dagger.hilt.android.internal.managers.ViewComponentManager$FragmentContextWrapper { *; }

# Keep @Inject annotated constructors
-keepclasseswithmembernames class * {
    @javax.inject.Inject <init>(...);
}

# Keep @HiltViewModel annotated classes
-keep @dagger.hilt.android.lifecycle.HiltViewModel class * { *; }

# ============================================================================
# COIL (IMAGE LOADING)
# ============================================================================
-keep class coil.** { *; }
-dontwarn coil.**

# ============================================================================
# GLANCE (WIDGETS)
# ============================================================================
-keep class androidx.glance.** { *; }
-keep class ch.sbebe.boardgames.widget.** { *; }

# ============================================================================
# WORKMANAGER
# ============================================================================
-keep class * extends androidx.work.Worker { *; }
-keep class * extends androidx.work.ListenableWorker { *; }
-keep class ch.sbebe.boardgames.worker.** { *; }

# ============================================================================
# ANDROID & COMPOSE
# ============================================================================
# Keep Compose @Composable functions metadata
-keep class androidx.compose.** { *; }

# Keep view models
-keep class * extends androidx.lifecycle.ViewModel { *; }

# Keep Parcelable implementations
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# ============================================================================
# DOMAIN MODELS
# ============================================================================
# Keep all domain models (used in serialization and reflection)
-keep class ch.sbebe.boardgames.domain.model.** { *; }
-keep class ch.sbebe.boardgames.data.backup.** { *; }
-keep class ch.sbebe.boardgames.data.report.** { *; }
-keep class ch.sbebe.boardgames.ai.** { *; }
-keep class ch.sbebe.boardgames.bgg.** { *; }

# ============================================================================
# GENERAL
# ============================================================================
# Keep line numbers for better crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Remove logging in release builds (optional - uncomment to enable)
# -assumenosideeffects class android.util.Log {
#     public static int v(...);
#     public static int d(...);
#     public static int i(...);
# }

# Don't warn about missing classes from optional dependencies
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
