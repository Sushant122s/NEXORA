# NEXORA ProGuard / R8 Hardening Rules (v9.0.0)
-keep class com.acf.standalone.** { *; }
-keep class com.chaquo.python.** { *; }
-dontwarn com.chaquo.python.**
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclasseswithmembernames class * {
    native <methods>;
}
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
