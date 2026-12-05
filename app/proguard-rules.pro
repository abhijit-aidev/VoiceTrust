# VoiceTrust AI Release ProGuard / R8 Configuration
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep domain models and Room persistence classes
-keep class com.voicetrust.ai.domain.model.** { *; }
-keep class com.voicetrust.ai.data.local.db.** { *; }
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Keep ONNX Runtime Mobile Java-to-JNI bindings intact under R8 minification
-keep class ai.onnxruntime.** { *; }
-keepclassmembers class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**

# Keep Android service and WorkManager worker entry points instantiated via reflection
-keep class com.voicetrust.ai.services.VoiceTrustQuickTileService { *; }
-keep class com.voicetrust.ai.services.VoiceTrustMaintenanceWorker { *; }
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Strip verbose and debug Android logging in release builds to protect privacy
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
