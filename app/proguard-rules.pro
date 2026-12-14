-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.modelcheck.app.**$$serializer { *; }
-keepclassmembers class com.modelcheck.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.modelcheck.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
