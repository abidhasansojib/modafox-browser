# Stack traces & runtime annotations (required for @JavascriptInterface reflection)
-keepattributes SourceFile,LineNumberTable,RuntimeVisibleAnnotations,Signature,InnerClasses,EnclosingMethod

# ModaFox @JavascriptInterface bridges (discovered reflectively by ModaFoxGecko)
-keepclasseswithmembers class org.modafox.browser.** {
    @android.webkit.JavascriptInterface <methods>;
}
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# WorkManager workers (instantiated reflectively by WorkManager)
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep enum constant names for prefs/JSON persistence (e.g. DownloadStatus.valueOf)
-keepclassmembers enum org.modafox.browser.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# GeckoView, Mozilla Application Services (UniFFI/JNA) & Android WebKit
-keep class android.webkit.** { *; }
-keep class org.mozilla.geckoview.** { *; }
-keep class org.mozilla.gecko.** { *; }
-keep class org.mozilla.thirdparty.** { *; }
-keep class mozilla.appservices.** { *; }
-keep class mozilla.components.concept.fetch.** { *; }
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keep class * extends com.sun.jna.Structure { *; }
-keep class * extends com.sun.jna.Union { *; }
-dontwarn org.mozilla.**
-dontwarn mozilla.appservices.**
-dontwarn com.sun.jna.**

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-keep class okhttp3.** { *; }
-keep class okio.** { *; }

# AndroidSVG & Markwon optional GIF dependency
-keep public class com.caverock.androidsvg.** { *; }
-dontwarn pl.droidsonroids.gif.**
