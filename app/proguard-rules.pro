# Keep Room entities & Gson models
-keepclassmembers class * extends androidx.room.RoomDatabase {
    void <init>();
}
-keepattributes Signature, *Annotation*
-keep class com.mymoney.app.core.backup.** { *; }
-keep class com.mymoney.app.domain.model.** { *; }
-keep class com.mymoney.app.data.local.entity.** { *; }
-dontwarn com.google.gson.**
