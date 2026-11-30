# kotlinx.serialization: keep generated serializers reachable.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.rdxlabs.stonks.** {
    *** Companion;
}
-keepclasseswithmembers class com.rdxlabs.stonks.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.rdxlabs.stonks.**$$serializer {
    *;
}

# Kotlin metadata is needed by kotlinx.serialization and reflective enum lookups.
-keep class kotlin.Metadata { *; }
