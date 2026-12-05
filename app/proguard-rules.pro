# Retrofit + kotlinx.serialization use generated serializers. Keep application models
# referenced through their generated serializers if release shrinking is enabled.
-keepattributes *Annotation*, InnerClasses, EnclosingMethod
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class **$$serializer { *; }
