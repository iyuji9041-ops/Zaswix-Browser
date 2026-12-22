# Zaswix Browser ProGuard / R8 Rules

# Keep Mozilla Gecko & GeckoView JNI classes, delegates, and native callbacks
-keep class org.mozilla.gecko.** { *; }
-keep interface org.mozilla.gecko.** { *; }
-keep class org.mozilla.geckoview.** { *; }
-keep interface org.mozilla.geckoview.** { *; }

-dontwarn org.mozilla.gecko.**
-dontwarn org.mozilla.geckoview.**
-dontwarn mozilla.telemetry.**
-dontwarn org.mozilla.experiments.**

# Keep Mozilla Components classes used via reflection/serialization/callbacks
-keep class mozilla.components.** { *; }
-keep interface mozilla.components.** { *; }
-dontwarn mozilla.components.**

# Keep youtubedl-android & FFmpeg wrapper classes and Jackson-mapped models
-keep class com.yausername.** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class com.fasterxml.jackson.** { *; }
-dontwarn com.yausername.**
-dontwarn com.fasterxml.jackson.**
-dontwarn org.apache.commons.**
-dontwarn java.awt.**
-dontwarn javax.naming.**
-dontwarn org.slf4j.**

# Preserve native methods invoked across JNI boundaries
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# Preserve GeckoView and Android Parcelable CREATOR fields
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# Preserve Kotlin Coroutines and Jetpack DataStore classes
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# Preserve source line numbers for crash diagnostics
-keepattributes SourceFile,LineNumberTable
