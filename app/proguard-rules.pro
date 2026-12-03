# Retrofit, OkHttp, kotlinx.serialization, Room, Hilt, WorkManager and Glance ship their own
# consumer R8 rules. The rules below are belt-and-braces for our own serializable models.

-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-keepclassmembers @kotlinx.serialization.Serializable class com.realtimeweather.app.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.realtimeweather.app.**$$serializer { *; }

# Retrofit service interfaces (suspend functions keep their generic signatures).
-keep,allowobfuscation interface com.realtimeweather.app.data.remote.**Api
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
