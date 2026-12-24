# Libraries ship their own consumer rules; keep this file small on purpose.
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# OkHttp / Okio optional platform classes that are never present on Android.
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Jsoup optional dependencies.
-dontwarn com.google.re2j.**
-dontwarn org.jspecify.annotations.**
-dontwarn javax.annotation.**

# Glance creates widget actions by class name. Its own rule keeps the class but, in R8 full mode, not the
# constructor, so the widget's refresh button did nothing in release builds.
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}

# Parser tests use kxml2 on the JVM; the app itself uses the platform XmlPullParser.
-dontwarn org.kxml2.**
