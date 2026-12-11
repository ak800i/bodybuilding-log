# kotlinx.serialization and Room ship their own consumer rules.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

# Core model and legacy importer are small; keep them intact so serialization and reflection-free mapping stay stable.
-keep class io.github.ak800i.bblog.core.** { *; }
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
