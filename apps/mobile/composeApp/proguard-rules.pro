# Keep Kotlinx Serialization metadata
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

# Keep Decompose Config classes that use kotlinx-serialization
-keep class com.reechi.app.RootComponent$Config { *; }
-keep class com.reechi.feature.** { *; }

# Agora SDK
-keep class io.agora.** { *; }
-dontwarn io.agora.**

# Coroutines (DebugProbes)
-dontwarn kotlinx.coroutines.debug.**
