# Retrofit + Gson: keep API models and annotations so JSON parsing works after R8
-keep class com.astra.ai.model.** { *; }
-keep interface com.astra.ai.network.AstraApiService { *; }
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
