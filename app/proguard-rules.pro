# Keep Kotlinx Serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.paincave.app.**$$serializer { *; }
-keepclassmembers class com.paincave.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.paincave.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
