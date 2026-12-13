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

# jump3r (pure-Java LAME MP3 encoder)
-keep class de.sciss.jump3r.** { *; }
-dontwarn de.sciss.jump3r.**
# The library ships an optional javax.sound wrapper Android does not have.
-dontwarn javax.sound.**
