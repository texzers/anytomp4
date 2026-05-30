# AnyToMP4 ProGuard / R8 Rules

# FFmpeg Kit rules
-keep class com.arthenica.ffmpegkit.** { *; }
-keep interface com.arthenica.ffmpegkit.** { *; }
-dontwarn com.arthenica.ffmpegkit.**
-keepclassmembers class * {
    native <methods>;
}

# Hilt and Dagger rules
-keep class dagger.hilt.** { *; }
-keep class * implements dagger.hilt.internal.GeneratedComponent { *; }
-keep @dagger.hilt.EntryPoint class * { *; }
-keep @dagger.hilt.android.lifecycle.HiltViewModel class * { *; }

# Timber rules
-keep class timber.log.** { *; }

# Coil image loader rules
-keep class io.coilkt.** { *; }
-dontwarn io.coilkt.**

# Jetpack Compose and Kotlin rules
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**
