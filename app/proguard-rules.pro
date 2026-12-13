# Nava Player (نوا)
# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Kotlin metadata used by reflection in Compose runtime
-keepclassmembers class ** {
    @androidx.compose.runtime.Composable <methods>;
}

# Keep model classes used with JSON parsing
-keep class ir.nava.player.data.** { *; }

# Coroutines
-dontwarn kotlinx.coroutines.**
