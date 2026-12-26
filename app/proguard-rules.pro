# UPAHAR ProGuard / R8 keep rules for release builds.

# Preserve stack trace line numbers (Play Console deobfuscation mapping upload).
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod

# Preserve classes and members annotated with @androidx.annotation.Keep.
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Preserve Firestore DTOs used with DocumentSnapshot.toObject() and set().
-keep class com.example.data.dto.** { *; }
-keepclassmembers class com.example.data.dto.** { *; }

# Preserve Firebase Firestore annotations and reflective accessors.
-keepattributes Signature
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName *;
    @com.google.firebase.firestore.DocumentId *;
    @com.google.firebase.firestore.ServerTimestamp *;
    @com.google.firebase.firestore.Exclude *;
}

# Preserve Navigation Compose type-safe @Serializable routes and enums.
-keep class com.example.navigation.** { *; }
-keepclassmembers class com.example.navigation.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    *** serializer(...);
}

# Preserve kotlinx.serialization generated serializers and Companion factories.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.**$$serializer { *; }
-keepclassmembers class com.example.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.** {
    kotlinx.serialization.KSerializer serializer(...);
}
