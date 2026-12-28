# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,allowobfuscation @kotlinx.serialization.Serializable class com.zhuliuyi.bililivego.data.model.**
-keep,includedescriptorclasses class com.zhuliuyi.bililivego.data.model.**$$serializer { *; }
-keepclassmembers class com.zhuliuyi.bililivego.data.model.** { *** Companion; }
-keepclasseswithmembers class com.zhuliuyi.bililivego.data.model.** { kotlinx.serialization.KSerializer serializer(...); }

# Retrofit & OkHttp
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
