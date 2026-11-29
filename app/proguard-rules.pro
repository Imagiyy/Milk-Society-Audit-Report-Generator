# Keep kotlinx.serialization & Room / Hilt metadata
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <init>(...);
}

