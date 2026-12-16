# Proguard rules for NEXUS CODE AI
# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see:
#   https://developer.android.com/studio/build/shrink-code

-keep class androidx.appcompat.app.AppCompatActivity { *; }
-keep class com.google.android.material.** { *; }

-keep public class * extends android.app.Activity
-keep public class * extends android.app.Application
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider
-keep public class * extends android.preference.Preference
-keep public class * extends android.view.View {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
    public <init>(android.content.Context, android.util.AttributeSet, int, int);
}

-keepclassmembers class * {
    public <init>(android.content.Context, android.util.AttributeSet);
}

-keep class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}

# Preserve R class references
-keep class com.nexuscode.ai.R { *; }
-keep class com.nexuscode.ai.R$* { *; }

# Keep native method names
-keepclasseswithmembernames class * {
    native <methods>;
}

# Preserve WebView interfaces (if used)
-keepclassmembers class * extends android.webkit.WebViewClient {
    public void *(android.webkit.WebView, java.lang.String, android.graphics.Bitmap);
}

# Suppress notes
-dontnote com.nexuscode.ai.**
