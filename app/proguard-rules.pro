# 保留 ONNX Runtime 的 JNI 入口类与方法名
-keep class ai.onnxruntime.** { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
-dontwarn ai.onnxruntime.**
