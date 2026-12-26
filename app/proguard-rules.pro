# ProGuard / R8 keep rules for Hazari Pro release builds (AAB / Play Store)

# Keep Firestore serialization data models
-keep class com.example.data.** { *; }
-keepclassmembers class com.example.data.** {
    public <init>();
    public *;
}

# Keep game logic models
-keep class com.example.game.** { *; }

# Keep Kotlin reflection metadata used by Firebase/Firestore
-keepattributes Signature,InnerClasses,EnclosingMethod,AnnotationDefault
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# Keep Google Credentials / Identity services
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
