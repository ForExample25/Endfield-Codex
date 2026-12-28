# ============================================================================
# Endfield Codex — R8 / ProGuard rules (Beta 0.1.0)
#
# Applied to RELEASE builds only (see app/build.gradle.kts: debug keeps
# isMinifyEnabled = false / isShrinkResources = false). The previous blanket
# "-keep class com.fem.endfield_codex.** { *; }" rule was removed so R8 can
# shrink, optimize and obfuscate the app package.
#
# Libraries (Compose, Media3, Room, WorkManager, DataStore, Coil, Activity,
# core-splashscreen) ship their own consumer rules; this file protects the
# app's own reflective entry points and keeps metadata useful for crashes.
# ============================================================================

# --- Runtime metadata (annotations, generics) + usable stack traces ---------
-keepattributes JavascriptInterface
-keepattributes Exceptions,LineNumberTable,SourceFile

# --- Room -------------------------------------------------------------------
# Room instantiates the generated database implementation reflectively via
# Class.forName("...Db_Impl").getDeclaredConstructor().newInstance() and
# WorkManager does the same for its own Room database. Keep the generated
# RoomDatabase subclass names and their no-arg constructors. Entities, DAOs
# and SQL are referenced statically by the generated *_Impl classes.
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# --- WorkManager ------------------------------------------------------------
# WorkManager resolves workers by class name and instantiates them through the
# (Context, WorkerParameters) constructor. work-runtime ships keepnames rules;
# keep our concrete worker explicit so it always survives R8 full mode.
-keep class com.fem.endfield_codex.ContentSyncWorker {
    <init>(android.content.Context, androidx.work.WorkerParameters);
}

# --- WebView JavaScript bridge ----------------------------------------------
# PlayerBridge is registered with WebView.addJavascriptInterface(..., "AndroidPlayer")
# and its @JavascriptInterface methods are called by name from the embedded
# YouTube IFrame JavaScript. Keep the class/constructor and annotated methods.
# (proguard-android-optimize.txt also keeps @JavascriptInterface methods.)
-keep class com.fem.endfield_codex.PlayerBridge { <init>(...); }
-keepclassmembers class com.fem.endfield_codex.PlayerBridge {
    @android.webkit.JavascriptInterface <methods>;
}

# --- Media3 / ExoPlayer, Compose, Coil --------------------------------------
# These libraries ship their own consumer rules. The app's custom Media3
# GlEffect (EntranceRoomEffect) is passed directly in code, videos/players are
# statically referenced, and Coil models are static, so no extra keep is needed.

# --- Crash reporting --------------------------------------------------------
# Obfuscate original source file names; deobfuscate with build/outputs/mapping.
-renamesourcefileattribute SourceFile
