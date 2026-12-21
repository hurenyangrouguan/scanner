# Lumina Scan · 液态玻璃 AI 文档扫描器

Lumina Scan 是一款完全离线、开源的 Android 文档扫描应用：用摄像头最大分辨率拍摄纸质文档，由端侧 AI 模型 DocQuadNet-256 自动识别纸张四边，完成透视裁切与画质增强，并以 A4 PDF 或逐页 JPG 导出到 `Download/scanner`。界面采用自研的液态玻璃设计语言：流动极光背景、半透明玻璃卡片、镜面高光、细描边与柔和投影。

- 包名：`com.luminascan.app`
- 版本：`1.1.0`（versionCode 2）
- 系统要求：Android 8.0+（minSdk 26），targetSdk / compileSdk 35
- 应用代码许可：GPL-3.0，见 [LICENSE](LICENSE)
- 第三方组件与模型：见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)
- 开源项目借鉴说明：见 [docs/OPEN_SOURCE_REFERENCES.md](docs/OPEN_SOURCE_REFERENCES.md)

> 隐私：应用不申请 `INTERNET` 权限，没有广告、统计或云端 SDK。照片、AI 推理与导出全部在本机完成。

## 功能

| 需求 | 实现 |
| --- | --- |
| 最大分辨率拍摄 | 通过 Camera2 读取传感器支持的最大 JPEG 尺寸，作为 CameraX `ImageCapture` 目标分辨率；`CAPTURE_MODE_MAXIMIZE_QUALITY` + JPEG 质量 100；顶部实时显示实际选中的分辨率。 |
| AI 自动矩形裁切 | 端侧 ONNX Runtime 运行 DocQuadNet-256（13.3 MB，随 APK 打包）；预测四角与页面掩码，透视校正为平整成片；低置信度时安全回退为整幅画面。 |
| 液态玻璃 UI | 自研极光背景、玻璃卡片、玻璃胶囊按钮、玻璃分段器、玻璃滤镜卡、底部弹层与弹窗；主视觉为 Canvas 绘制的叠页与流动扫描光束。 |
| 导出 PDF / 图片 | 单页或图库多选批量导出；PDF 为多页 A4 版式，图片为逐页 JPG；统一写入 `Download/scanner`，目录不存在时自动创建。 |
| 原图留存 | 相机拍摄的原始 JPEG 直接保存到应用专属目录，保持全分辨率，不因裁切或滤镜而改写。 |
| 图库与多选 | 最近扫描网格、长按/选择进入多选、全选、批量导出与批量删除（同步清理原图与成片）。 |
| 连拍多页 | 相机切换“连拍”后连续拍摄多页；点“完成 · N 页”进入多页处理页，AI 逐页自动裁切并可逐页微调，最后一次性导出多页 PDF 或逐页 JPG。 |
| 隐私与离线 | 无网络权限；模型与字体随 APK 打包，首次使用无需下载。 |

## 使用流程

1. **首页**：品牌区、主视觉玻璃卡片与“开始扫描”按钮，下方是扫描图库。点击“选择”或长按扫描卡片进入多选模式，可全选、批量导出与删除。
2. **拍摄页**：全屏 CameraX 预览、文档取景框（四角发光括号、流动扫描光束、可开关的 3×3 参考网格）、实际分辨率标签、AI 裁切状态、“单张 / 连拍”切换、闪光灯、参考网格开关、最近扫描缩略图与快门。单张模式拍完即进入编辑；连拍模式可连续拍摄多页，缩略图角标显示本批已拍页数，点击“完成 · N 页”进入多页处理页。首次进入会请求相机权限，拒绝后可重新授权或前往系统设置。
3. **多页处理页**：连拍完成后按顺序对每页运行 AI 自动裁切与增强，显示进度“第 x / N 页”；完成后以双列玻璃卡片展示各页成片，点击任一页可进入编辑页逐页微调；底部可“返回首页”或“导出 N 页”，一次导出多页 A4 PDF 或逐页 JPG。
4. **编辑页**：
   - 顶部：返回、AI 置信度/手动副标题、“重新识别”。
   - 分段切换：“成片预览”与“调整边框”。调整边框中可拖动四个玻璃角点贴合纸张边缘，松手约半秒后自动重建成片。
   - 滤镜：原图、增强、黑白、灰度；切换后从原始大图重新渲染，处理中显示加载指示。
   - 底部：“保存并返回”与“导出”。改动会自动保存，返回时会等待最新一次渲染完成。
5. **导出弹层**：选择 PDF 或图片格式，确认后写入 `Download/scanner`，成功页列出实际文件路径。
6. **设置与关于**：显示原图目录、成片目录、导出目录；可关闭“拍摄后自动 AI 裁切”；展示模型信息和完整第三方许可列表。

## 关键技术实现

### 1. 最大分辨率拍摄

相关代码：`CameraBinder.kt`。

1. 通过 `ProcessCameraProvider.getCameraInfo(selector)` 取得相机信息，读取 `CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP.getOutputSizes(ImageFormat.JPEG)`，取面积最大者。
2. 将其作为 `ResolutionStrategy(candidate, FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)` 绑定到 `ImageCapture`；该组合绑定失败时自动回退到 `16384×16384` 上界。
3. 预览固定约 `1280×960` 保持取景流畅，拍照使用最高质量模式与 100% JPEG 质量。
4. 绑定后读取 `ImageCapture.resolutionInfo` 实际像素；仅当实际像素等于传感器最大 JPEG 时标注“最高分辨率”，否则如实显示实际像素。
5. 竖屏锁定；原图文件不做重新编码，解码阶段通过 `ExifInterface` 按 EXIF 方向校正。

### 2. 端侧 AI 与后处理

- 模型：MakeACopy 集成的 DocQuadNet-256 · EntropIA v4（Apache-2.0，13,317,188 字节，SHA-256 `700b533e…5ef9021`）。
- 输入：按宽高比缩放并居中粘贴到 256×256 黑色画布（letterbox），RGB 归一化到 `[0,1]`，布局 NCHW。
- 输出：`corner_heatmaps [1,4,64,64]` 与 `mask_logits [1,1,64,64]`。
- 后处理（`DocQuadPostprocessor.kt`，改写自 MakeACopy）：
  1. 对每个角点热图取 argmax，再用 5×5 二次抛物面拟合得到亚像素峰值；
  2. 对页面掩码（`sigmoid(logit) > 0.5`）做 PCA，沿主轴投影极值得到备选四边形；
  3. 使用越界、自交、凸性、最小边长、边长比等几何惩罚，以及角点与掩码一致性检查，在角点分支与掩码分支之间择优；
  4. 置信度门槛：`mask` 分支不低于 0.24，`corners` 分支不低于 0.42；几何不合理或置信度不足时回退整幅画面；
  5. 通过 letterbox 的缩放与偏移把 256 空间坐标映射回原图并归一化，顺序为左上、右上、右下、左下。

### 3. 透视校正与滤镜

- 原图永不改写；检测与成片处理的位图长边上限为 3200 px，以控制内存峰值。
- 透视：`Matrix.setPolyToPoly` 四点映射源四边形到矩形，目标宽高取对边较长者，长边不超过 3200 px，抗锯齿 + 双线性过滤。
- 滤镜：
  - 增强：每通道 1.5%–98.5% 分位拉伸并裁切到 0..255；通道跨度不足 40 时跳过以防噪点；
  - 黑白：亮度分位拉伸后取 Otsu 全局阈值二值化；
  - 灰度：亮度拉伸后转灰度；
  - 原图：仅做透视校正，不额外增强。
- 成片以 JPEG 质量 92 写入应用缓存目录；每页将角点（8 个归一化浮点）、滤镜、原图名、成片名、尺寸、时间与置信度写入 JSON 索引。

### 4. 液态玻璃 UI

- `AuroraBackground`：16 秒往返动画，在 Canvas 上绘制蓝、紫、青、桃色径向光球与斜向高光，`drawBehind` 只重绘不重组。
- `GlassSurface` / `GlassCard`：彩色环境光阴影 → 形状裁剪 → 玻璃填充（白到冰蓝渐变、左上径向高光、右下蓝色透出、顶部镜面细线）→ 渐变描边。
- `HeroDocumentIllustration`：Canvas 绘制三张倾斜叠页、正文占位线、图片块、玻璃气泡、星芒与上下流动的扫描光束。
- `DocumentGuideOverlay`：虚线取景框、四角 L 形发光括号、可选参考网格、上下扫描光束与光晕。
- `CropOverlay`：EvenOdd 暗化蒙层、渐变发光边框与可拖动玻璃角点手柄。
- 颜色、字体、间距与圆角集中在 `ui/theme/`；Latin 使用 Manrope 可变字体，中文由系统字体回退。

## 存储位置

| 内容 | 位置（Android 10+） | 说明 |
| --- | --- | --- |
| 拍摄原图 | `/storage/emulated/0/Android/data/com.luminascan.app/files/Pictures/LuminaScan/originals/<uuid>.jpg` | 应用专属目录，保留相机输出的最高分辨率 JPEG；无需存储权限；卸载应用时一并删除。 |
| 成片 | `.../files/Pictures/LuminaScan/scans/<uuid>.jpg` | 裁切与滤镜后的成片缓存；删除记录时同步清理。 |
| 图库索引 | `/data/data/com.luminascan.app/files/library/index.json` | 页面元数据；先写临时文件再原子替换。 |
| 导出文件 | `/storage/emulated/0/Download/scanner/LuminaScan_<yyyyMMdd_HHmmss>.pdf` 或 `..._01.jpg` | 公共下载目录，自动创建 `scanner` 子目录。 |

- Android 10（API 29）+：通过 `MediaStore.Downloads` 与 `RELATIVE_PATH=Download/scanner` 写入，无需存储权限。
- Android 8.0–9（API 26–28）：导出前申请 `WRITE_EXTERNAL_STORAGE`，写入 `Environment.getExternalStoragePublicDirectory(DIRECTORY_DOWNLOADS)/scanner`。
- 设置页直接显示当前设备上的原图目录与成片目录，并可在“扫描偏好”关闭自动 AI 裁切。

## 工程结构

```text
LuminaScan/
├── app/
│   ├── build.gradle.kts                 # Compose + CameraX + ONNX Runtime + Coil；Release 开启 R8
│   ├── proguard-rules.pro               # 保留 ONNX Runtime JNI 入口
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml      # CAMERA + 旧系统写存储权限；无 INTERNET
│       │   ├── assets/
│       │   │   ├── docquadnet256.onnx   # DocQuadNet-256 EntropIA v4（Apache-2.0）
│       │   │   └── licenses/            # 模型、依赖与字体许可
│       │   ├── java/com/luminascan/app/
│       │   │   ├── LuminaApp.kt / MainActivity.kt
│       │   │   ├── base/LogUtil.kt
│       │   │   ├── common/              # AppPrefs、QuadGeometry、ImageStore、ImageProcessor、PageRenderer
│       │   │   ├── database/            # ScanPage、LibraryStore、ScanRepository
│       │   │   ├── ml/                  # DocQuadModel、DocQuadPostprocessor、DocumentDetector
│       │   │   ├── feature/
│       │   │   │   ├── home/            # HomeScreen、HomeViewModel
│       │   │   │   ├── camera/          # CameraScreen、CameraViewModel、CameraBinder
│       │   │   │   ├── editor/          # EditorScreen、EditorViewModel、CropOverlay
│       │   │   │   ├── batch/           # BatchScreen、BatchViewModel、BatchTopBar 等多页组件
│       │   │   │   ├── export/          # ExportManager、ExportSheet
│       │   │   │   └── settings/        # SettingsDialog
│       │   │   └── ui/
│       │   │       ├── theme/           # 颜色、字体、间距、Material 主题
│       │   │       └── components/      # AuroraBackground、Glass、Illustrations
│       │   └── res/                     # 字符串、颜色、主题、字体、图标
│       └── test/                        # JVM 单元测试（含真实模型输出黄金样例）
├── docs/OPEN_SOURCE_REFERENCES.md
├── signing/README.md                    # 签名说明（密钥不入库）
├── THIRD_PARTY_NOTICES.md
├── LICENSE
└── .github/workflows/android.yml        # CI：单测 + 构建 Debug APK
```

架构为单 Activity + Jetpack Compose + MVVM：`ScanRepository` 单例维护 `StateFlow<List<ScanPage>>` 与 JSON 索引；三个页面分别由 `HomeViewModel`、`CameraViewModel`、`EditorViewModel` 管理状态；AI 推理、编解码、滤镜与 IO 均在 `Dispatchers.IO` / `Dispatchers.Default` 执行。

## 构建

环境要求：JDK 17、Android SDK Platform 35、Build-Tools 35.0.0。

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk

# 单元测试（19 个用例）
./gradlew :app:testDebugUnitTest

# Debug APK
./gradlew :app:assembleDebug

# Release APK（R8 压缩 + 资源收缩）
./gradlew :app:assembleRelease
```

发布签名：Gradle 读取 `signing/keystore.properties`。

```properties
storeFile=signing/your-release.jks
storePassword=你的密钥库口令
keyAlias=你的别名
keyPassword=你的密钥口令
```

- 存在该文件时，Release 使用其中指定的密钥（APK Signature Scheme v2）。
- 缺少该文件时，Release 回退为 debug 签名，仅用于本地验证，请勿用于分发。
- 仓库不提交密钥；`signing/` 下只保留说明文档。

APK 输出：`app/build/outputs/apk/release/app-release.apk`。

## 测试与验证

- JVM 单元测试 `19/19` 通过：
  - `QuadGeometryTest`（10 项）：角点规范化与凸性、面积、边长、归一化合理性、裁切目标尺寸；
  - `DocQuadPostprocessorTest`（9 项）：真实模型输出黄金样例（合成文档照片，四角偏差 < 3.5% 画面）、空白图回退、仅掩码矩形重建、5×5 二次峰拟合、置信度、几何惩罚、letterbox 映射。
- 发布包校验：
  - `apksigner verify`：v2 签名有效；
  - `aapt2 dump badging`：`com.luminascan.app`、`versionName 1.1.0`、`versionCode 2`、`targetSdk 35`、`minSdk 26`、`native-code: arm64-v8a, armeabi-v7a, x86_64`；
  - `zipalign -c -P 16 4`：通过（支持 16 KB 页大小）；
  - 权限仅有 `CAMERA`、旧系统 `WRITE_EXTERNAL_STORAGE (maxSdkVersion=28)` 与 AndroidX 内部动态接收器权限，无 `INTERNET`。
- 修复了 1.0.0 首次构建的启动闪退：首页曾将自适应图标 XML（`R.mipmap.ic_launcher`）传给 `painterResource`，现改为独立位图 `R.drawable.ic_brand_mark`。
- 沙箱无 KVM，运行时验证受限；未进行真机相机实拍验证，建议在真机安装后实测拍摄、AI 裁切与导出。

> 真实相机最大分辨率取决于设备厂商的 Camera2 实现；模拟器使用虚拟摄像头，适合验证界面、AI 推理、保存与导出路径，不能代表真机传感器分辨率。

## 已知限制

- 仅支持单页四边形文档；未实现书页展平、OCR、文字识别或更多拍摄控制。
- 固定竖屏，未单独适配横屏/平板。
- 角点可自由拖动；若拖成严重凹形或自交，后处理会按质心角度重新排序，成片可能不符合预期，可用“重新识别”恢复。
- 原图位于 `Android/data/...` 应用专属目录，部分文件管理器访问受限，卸载应用会被删除；长期归档请使用导出。
- 成片处理长边上限 3200 px（约 270–300 DPI A4），原图仍保留最大分辨率。
- 无摄像头设备会提示“未找到可用摄像头/无法绑定”，不影响其它页面。

## 致谢与许可

- 感谢 MakeACopy、HLab 与 DocQuadNet-256 作者公开模型与后处理代码（Apache-2.0）。
- 感谢 ONNX Runtime、Jetpack Compose、CameraX、Coil、Manrope 等开源项目。

应用代码：GPL-3.0，© 2026 Lumina Scan contributors。模型与第三方组件保留各自许可，详见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
