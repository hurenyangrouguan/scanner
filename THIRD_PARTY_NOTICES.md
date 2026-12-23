# 第三方组件与许可清单

Lumina Scan 应用代码以 **GPL-3.0** 发布（见根目录 `LICENSE`）。随应用分发的第三方组件、模型与字体保留其各自许可。

| 组件 | 版本 | 许可 | 用途 / 版权说明 |
| --- | --- | --- | --- |
| Jetpack Compose（UI / Foundation / Material3 / Material Icons Extended） | BOM 2024.12.01（UI 1.7.6） | Apache-2.0 | 界面与设计系统，© The Android Open Source Project |
| AndroidX Core KTX | 1.15.0 | Apache-2.0 | Android 基础扩展 |
| AndroidX Activity Compose | 1.9.3 | Apache-2.0 | 单 Activity 与权限请求 |
| AndroidX Lifecycle（Runtime / ViewModel / Compose） | 2.8.7 | Apache-2.0 | MVVM 状态管理 |
| AndroidX Navigation Compose | 2.8.5 | Apache-2.0 | 页面导航 |
| CameraX（Core / Camera2 / Lifecycle / View） | 1.4.1 | Apache-2.0 | 相机预览、拍照与分辨率选择 |
| AndroidX ExifInterface | 1.3.7 | Apache-2.0 | 读取照片方向 |
| Coil Compose | 2.7.0 | Apache-2.0 | 图片异步加载 |
| ONNX Runtime Android | 1.20.0 | MIT | 端侧模型推理，© Microsoft Corporation；许可全文见 `app/src/main/assets/licenses/ONNXRUNTIME_MIT.txt` |
| Kotlin / kotlinx.coroutines | 2.0.21 / 1.9.0 | Apache-2.0 | 语言与协程 |
| Manrope 字体 | Variable（OFL） | SIL OFL 1.1 | 品牌拉丁字体，© The Manrope Project Authors；许可全文见 `app/src/main/assets/licenses/MANROPE_OFL.txt` |
| DocAligner FastViT-SA24 模型（heatmap_reg，FP32） | 83,084,930 字节，SHA-256 `7f9f5a89…928695bc` | Apache-2.0 | 主文档角点检测模型，© DocsaidLab；许可见 `app/src/main/assets/licenses/APACHE-2.0.txt`，说明见 `DOCALIGNER_NOTICE.txt` |
| DocAligner LC100 模型（heatmap_reg，FP32） | 4,767,987 字节，SHA-256 `f4117b78…5e79594e` | Apache-2.0 | 辅助角点检测模型（困难光照/倾斜场景兜底），© DocsaidLab；同上 |
| DocAligner 后处理思路 | — | Apache-2.0 | 参考 DocAligner 官方 ONNX 示例的热图阈值 + 质心解码流程，以 Kotlin 重新实现（`DocAlignerPostprocessor.kt`、`AlignerPreprocess.kt`），修改 © 2026 Lumina Scan contributors |

> 构建工具（Gradle、Android Gradle Plugin、Kotlin Gradle Plugin）仅用于编译，不随 APK 分发。
> 应用不申请 `INTERNET` 权限，未集成广告、统计或云端 SDK。
