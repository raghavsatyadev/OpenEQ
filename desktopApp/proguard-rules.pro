# Desktop release: ProGuard shrinks only (no optimization or obfuscation, see build.gradle.kts), on
# top of Compose's default rules. Unlike R8 it does not read the libraries' own rules, so libraries
# that load classes by name, through ServiceLoader or from native code are kept whole.

# --- Our code: kotlinx.serialization and Nav3 saved state reach parts of it by name. ---
-keep class io.github.raghavsatyadev.openeq.** { *; }
# AppKit (diagnostics, settings, desktop window/tray): JNA Win32 structures and callbacks by reflection.
-keep class io.github.raghavsatyadev.appkit.** { *; }

# --- Native code calls back into these. JNA maps interfaces to DLL functions by reflection. ---
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keep class org.jetbrains.skiko.** { *; }
-keep class org.jetbrains.skia.** { *; }

# --- Shrinking drops interfaces that default methods call through (VerifyError in JobSupport). ---
-keep class kotlinx.coroutines.** { *; }
-keep class kotlinx.datetime.** { *; }
-keep class kotlinx.collections.immutable.** { *; }

# --- What finds ViewModels, navigation entries and settings by reflection. ---
-keep class androidx.lifecycle.** { *; }
-keep class androidx.navigation3.** { *; }
-keep class androidx.navigationevent.** { *; }
-keep class androidx.savedstate.** { *; }
-keep class com.russhwolf.settings.** { *; }

# --- kotlinx.serialization: serializers are found through the companion's serializer(). ---
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod, RuntimeVisibleAnnotations
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    static ** Companion;
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class **$$serializer { *; }
-keep class kotlinx.serialization.** { *; }

# --- ServiceLoader / reflection libraries (Ktor CIO). ---
-keep class io.ktor.** { *; }

# --- Device transports: hidapi through JNA, jSerialComm and Kable's native Bluetooth callbacks. ---
-keep class org.hid4java.** { *; }
-keep class com.fazecast.** { *; }
-keep class com.juul.kable.** { *; }
-keep class com.juul.btleplug.** { *; }

# --- Encrypted Room 3 database: generated constructor, Sealite SQLCipher JNI, and Linux D-Bus Secret Service. ---
-keep class androidx.room3.** { *; }
-keep class androidx.sqlite.** { *; }
-keep class * extends androidx.room3.RoomDatabase { *; }
-keep class io.github.pasichdev.sealite.** { *; }
-keep class org.freedesktop.dbus.** { *; }
-dontwarn org.freedesktop.dbus.**

-dontwarn com.fazecast.**
-dontwarn com.juul.**

# --- Optional parts of libraries the app never reaches. ---
-dontwarn org.slf4j.**
-dontwarn javax.annotation.**
-dontwarn org.graalvm.**
-dontwarn com.oracle.svm.**
-dontwarn com.sun.jna.**
-dontwarn java.lang.management.**
-dontwarn java.lang.invoke.**
-dontwarn org.bouncycastle.**
-dontwarn org.jetbrains.compose.devtools.**
-dontwarn org.jetbrains.compose.reload.**
-dontwarn androidx.compose.ui.**
-dontwarn io.ktor.**
