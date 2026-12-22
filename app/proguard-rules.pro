# ProGuard rules for PindaiKilat (lightweight release optimization)
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**
-keepclassmembers class * extends androidx.room.RoomDatabase { *; }
