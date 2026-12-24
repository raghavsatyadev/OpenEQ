# OpenEQ Android release rules (on top of proguard-android-optimize.txt and library consumer rules).

# Ktor client (CIO): optional JVM-only parts that never run on Android.
-dontwarn java.lang.management.**
-dontwarn org.slf4j.**
-dontwarn javax.naming.**
-dontwarn io.netty.**
-dontwarn reactor.blockhound.**

# usb-serial-for-android creates its drivers by reflection from the ProbeTable.
-keep class com.hoho.android.usbserial.driver.** { *; }

# ML Kit AICore (Gemini Nano) registrars and prompt API classes.
-keep class com.google.mlkit.**.*Registrar { <init>(); }
-keep class com.google.mlkit.genai.** { *; }
-dontwarn com.google.mlkit.genai.**

-renamesourcefileattribute SourceFile

-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
