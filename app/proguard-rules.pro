# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.zhuliuyi.bililivego.data.model.**$$serializer { *; }
-keepclassmembers class com.zhuliuyi.bililivego.data.model.** { *** Companion; }
-keepclasseswithmembers class com.zhuliuyi.bililivego.data.model.** { kotlinx.serialization.KSerializer serializer(...); }
