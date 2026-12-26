# Room & OkHttp rules for release builds
-keep class com.turbodm.app.data.db.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-keepattributes Signature,InnerClasses,EnclosingMethod
