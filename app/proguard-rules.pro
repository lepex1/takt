-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keep,includedescriptorclasses class app.takt.**$$serializer { *; }
-keepclassmembers class app.takt.** {
    *** Companion;
}
-keepclasseswithmembers class app.takt.** {
    kotlinx.serialization.KSerializer serializer(...);
}
