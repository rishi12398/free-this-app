# kotlinx.serialization: keep generated serializers for the sync protocol and stored JSON.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.freethisapp.** {
    *** Companion;
}
-keepclasseswithmembers class com.freethisapp.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.freethisapp.**$$serializer { *; }
