# EcoTread AI Release R8 / ProGuard Rules

# Preserve Firestore POJOs & @Keep annotated telemetry records
-keep @androidx.annotation.Keep class * { *; }
-keep class com.example.data.model.** { *; }

# Preserve osmdroid OpenStreetMap tile overlays & XML reflection helpers
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**

# Preserve Android AppWidget receiver
-keep public class com.example.widget.EcoTreadWidgetProvider { *; }
