# Keep Android WebView bridge intact
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
