# R8 / ProGuard rules

# Keep line numbers for readable crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Firestore and Moshi (reflection adapter) deserialize app models via reflection.
# Keep all data classes and their members.
-keep class com.example.data.** { *; }
-keepclassmembers class com.example.data.** { *; }

# Kotlin reflection (used by Moshi's KotlinJsonAdapterFactory)
-keep class kotlin.reflect.** { *; }
-keep class kotlin.reflect.jvm.internal.** { *; }
-dontwarn kotlin.reflect.**

# Moshi
-keep class com.squareup.moshi.** { *; }
-keep class com.squareup.moshi.kotlin.reflect.** { *; }
-dontwarn com.squareup.moshi.**
