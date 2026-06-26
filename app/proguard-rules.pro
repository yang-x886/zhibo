# 抖音直播AI助手 ProGuard 规则

# 保留 Gson 序列化类
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.douyinhelper.model.** { *; }
-keep class com.douyinhelper.engine.AiClient$** { *; }
-keep class com.douyinhelper.engine.ScriptGenerator$** { *; }

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class okhttp3.** { *; }
-keep class okio.** { *; }

# Gson
-keep class com.google.gson.** { *; }
-keep class * extends com.google.gson.TypeAdapter
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer
