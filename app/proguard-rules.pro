# Localify — R8 / ProGuard rules for release builds.
#
# Keep this file minimal and intentional. AGP already keeps manifest-declared
# components; the rules below cover the reflective/entry-point surface that
# R8 cannot see on its own.

# --- Media3 playback service -------------------------------------------------
# Media3 instantiates the session service and its callbacks; keep the service
# and its MediaSession.Callback signatures intact.
-keep class com.amiya.localify.player.LocalifyPlaybackService { *; }
-keepclassmembers class * extends androidx.media3.session.MediaSessionService { *; }
-keepclassmembers class * implements androidx.media3.session.MediaSession$Callback { *; }
-dontwarn androidx.media3.**

# --- Room --------------------------------------------------------------------
# Room references generated implementations by name.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-dontwarn androidx.room.paging.**

# --- Kotlin / coroutines -----------------------------------------------------
-dontwarn kotlinx.coroutines.**

# --- Diagnostics -------------------------------------------------------------
# Keep line numbers so obfuscated stack traces can be de-obfuscated with the
# generated mapping.txt; hide the original source file name.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
