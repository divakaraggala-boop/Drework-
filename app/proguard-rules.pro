# Add project specific ProGuard rules here.
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes InnerClasses

# Keep Firebase & Firestore models
-keepclassmembers class com.drestone.drework.data.** { *; }
-keep @androidx.annotation.Keep class * { *; }

# Keep kotlinx serialization and coroutines metadata
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-dontwarn kotlinx.coroutines.**
-dontwarn com.google.firebase.**
-dontwarn androidx.credentials.**
-dontwarn androidx.camera.**
