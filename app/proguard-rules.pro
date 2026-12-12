# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# R8 / ProGuard rules

# Keep line numbers for readable crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Firestore deserializes app models via reflection: keep all data classes.
-keep class com.lunaru.controlfinanciero.data.** { *; }
-keepclassmembers class com.lunaru.controlfinanciero.data.** { *; }

# WorkManager puede tener trabajos pendientes de versiones anteriores y los
# instancia por nombre de clase al ejecutarlos.
-keep class com.lunaru.controlfinanciero.notification.AppointmentNotificationWorker { *; }

# Glance resuelve los callbacks y las clases del widget por nombre desde el
# launcher. Si R8 las renombra, los toques del widget fallan en silencio.
-keep class com.lunaru.controlfinanciero.widget.** { *; }
-keep class * implements androidx.glance.appwidget.action.ActionCallback { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
