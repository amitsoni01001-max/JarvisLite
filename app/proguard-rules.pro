# Keep model classes for predictable reflection/serialization behavior
-keep class com.jarvislite.app.model.** { *; }

# Keep AccessibilityService entry point declared in AndroidManifest.xml
-keep class com.jarvislite.app.accessibility.MyControlAccessibilityService { *; }

# OkHttp optional annotations
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
