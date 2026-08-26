# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# ── Stack traces déobfuscables ───────────────────────────────
# Sans ces attributs, le mapping ne permet pas de retrouver fichier + ligne
# dans Crashlytics / Play Console.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ── MapLibre (cartes) ────────────────────────────────────────
-keep class org.maplibre.** { *; }
-dontwarn org.maplibre.**

# ── Firebase ─────────────────────────────────────────────────
# R8 full mode (AGP 8+/9) supprime les ComponentRegistrar instanciés
# par réflexion -> "FirebaseCrashlytics component is not present" au lancement.
# On garde tous les registrars Firebase + Crashlytics.
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
-keep class com.google.firebase.components.ComponentRegistrar
-keep class com.google.firebase.crashlytics.** { *; }
-dontwarn com.google.firebase.**

# ── kotlinx.serialization ────────────────────────────────────
# OrderItem est @Serializable et (dé)sérialisé via Json dans Room (OrderEntity).
# On garde les serializers générés pour éviter un crash de désérialisation en release.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.example.velox_livreur.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.velox_livreur.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.example.velox_livreur.data.model.**$$serializer { *; }