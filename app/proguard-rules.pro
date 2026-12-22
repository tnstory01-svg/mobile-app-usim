# Keep ML Kit Barcode Scanning classes
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# Strip verbose debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
