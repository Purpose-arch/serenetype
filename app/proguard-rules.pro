-keep class com.serenetype.keyboard.ime.SereneInputMethodService { *; }
-keep class com.serenetype.keyboard.ui.MainActivity { *; }
-dontwarn org.json.**

# Release DEX size & runtime optimizations (R8)
-repackageclasses 'o'
-allowaccessmodification

-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}

-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    public static void checkNotNullParameter(...);
    public static void checkParameterIsNotNull(...);
    public static void checkExpressionValueIsNotNull(...);
    public static void checkReturnedValueIsNotNull(...);
}

-assumenosideeffects class kotlinx.coroutines.internal.DebugProbesKt { *; }

# ONNX Runtime Mobile (keep JNI-facing classes used by OrtEnvironment/OrtSession)
-keep class ai.onnxruntime.OrtEnvironment { *; }
-keep class ai.onnxruntime.OrtSession { *; }
-keep class ai.onnxruntime.OrtSession$* { *; }
-keep class ai.onnxruntime.OnnxTensor { *; }
-keep class ai.onnxruntime.OnnxValue { *; }
-keep class ai.onnxruntime.OrtException { *; }
-dontwarn ai.onnxruntime.**
