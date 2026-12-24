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

# ONNX Runtime Mobile (keep all classes/methods/fields — JNI looks up TensorInfo,
# OnnxJavaType, NodeInfo, SequenceInfo, MapInfo, ValueInfo, etc. by exact name)
-keep class ai.onnxruntime.** { *; }
-keep enum ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**
