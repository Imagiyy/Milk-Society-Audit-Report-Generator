# Keep kotlinx.serialization & Room / Hilt / Parcelable metadata for R8 release minification
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, SourceFile, LineNumberTable
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <init>(...);
}
-keepclassmembers class *$$serializer { *; }
-keepclasseswithmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}

# Room database & DAOs
-keep class * extends androidx.room.RoomDatabase { *; }
-dontwarn androidx.room.paging.**

# Core accounting & export models (serialized into .msar archives and DB JSON columns)
-keep class com.mpcs.audit.core.model.** { *; }
-keep class com.mpcs.audit.core.data.backup.MsarManifest { *; }
-keep class com.mpcs.audit.core.data.backup.MsarManifest$$serializer { *; }

# Keep Android BiometricPrompt callbacks on API 28+
-dontwarn android.hardware.biometrics.**

# Strip verbose debug logs in R8 release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
