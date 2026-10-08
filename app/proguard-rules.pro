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
