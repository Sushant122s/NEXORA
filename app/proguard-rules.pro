# NEXORA ProGuard / R8 Hardening Rules (v11.0.0)
-keep class com.acf.standalone.** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclasseswithmembernames class * {
    native <methods>;
}
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}

# ML Kit Selfie Segmentation (v10.0.29 offline Remove BG)
-keep class com.google.mlkit.vision.segmentation.selfie.** { *; }
-keep class com.google.mlkit.vision.face.** { *; }
-keep class com.google.mlkit.vision.segmentation.** { *; }
-keep class com.google.mlkit.vision.common.** { *; }
-keep class com.google.mlkit.common.** { *; }
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-keepclassmembers class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator CREATOR;
}
