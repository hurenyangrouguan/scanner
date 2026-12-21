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
| DocQuadNet-256 模型（EntropIA v4 权重） | SHA-256 `700b533e…5ef9021` | Apache-2.0 | 文档四角检测模型，MakeACopy contributors / HLab；许可见 `app/src/main/assets/licenses/APACHE-2.0.txt`，说明见 `DOCQUADNET_NOTICE.txt` |
| DocQuadNet 后处理算法（Kotlin 改写） | — | Apache-2.0 | 由 MakeACopy 的 `DocQuadPostprocessor.java` 改写，原版权 © 2026 Christian Kierdorf，修改 © 2026 Lumina Scan contributors |

> 构建工具（Gradle、Android Gradle Plugin、Kotlin Gradle Plugin）仅用于编译，不随 APK 分发。
> 应用不申请 `INTERNET` 权限，未集成广告、统计或云端 SDK。
