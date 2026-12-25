# Lumina Scan · 液态玻璃 AI 文档扫描器

Lumina Scan 是一款完全离线、开源的 Android 文档扫描应用：用摄像头最大分辨率拍摄纸质文档，由端侧 AI 模型 DocAligner（FastViT-SA24 主模型 + LC100 辅助模型）自动识别纸张四边，完成透视裁切与画质增强，并结合加速计与陀螺仪校正拍摄倾角造成的透视比例与方向偏差，以 A4 PDF 或逐页 JPG 导出到 `Download/scanner`。界面采用自研的液态玻璃设计语言：流动极光背景、半透明玻璃卡片、镜面高光、细描边与柔和投影。

- 包名：`com.luminascan.app`
- 版本：`1.3.3`（versionCode 7）
- 系统要求：Android 8.0+（minSdk 26），targetSdk / compileSdk 35
- 应用代码许可：GPL-3.0，见 [LICENSE](LICENSE)
- 第三方组件与模型：见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)
- 开源项目借鉴说明：见 [docs/OPEN_SOURCE_REFERENCES.md](docs/OPEN_SOURCE_REFERENCES.md)

> 隐私：应用不申请 `INTERNET` 权限，没有广告、统计或云端 SDK。照片、AI 推理与导出全部在本机完成。

## 功能

| 需求 | 实现 |
| --- | --- |
| 最大分辨率拍摄 | 通过 Camera2 读取传感器支持的最大 JPEG 尺寸，作为 CameraX `ImageCapture` 目标分辨率；`CAPTURE_MODE_MAXIMIZE_QUALITY` + JPEG 质量 100；顶部实时显示实际选中的分辨率。 |
| AI 自动矩形裁切 | 端侧 ONNX Runtime 运行 DocAligner FastViT-SA24（主模型，83 MB）+ LC100（辅助，4.8 MB），随 APK 打包；四角热图 + 阈值连通域质心 + 几何校验；低光/逆光/阴影场景自动切换亮度均衡与局部光照归一化变体；检出后沿每条边双向搜索纸边并裁到纸边内侧，既补救偏内框也清除带入的周边背景；全部未命中时回退整幅画面。 |
| 液态玻璃 UI | 自研极光背景、玻璃卡片、玻璃胶囊按钮、玻璃分段器、玻璃滤镜卡、底部弹层与弹窗；主视觉为 Canvas 绘制的叠页与流动扫描光束。 |
| 导出 PDF / 图片 | 单页或图库多选批量导出；PDF 为多页 A4 版式，图片为逐页 JPG；统一写入 `Download/scanner`，目录不存在时自动创建。 |
| 原图留存 | 相机拍摄的原始 JPEG 直接保存到应用专属目录，保持全分辨率，不因裁切或滤镜而改写。 |
| 图库与多选 | 最近扫描网格、长按/选择进入多选、全选、批量导出与批量删除（同步清理原图与成片）。 |
| 连拍多页 | 相机切换“连拍”后连续拍摄多页；点“完成 · N 页”进入多页处理页，AI 逐页自动裁切并可逐页微调，最后一次性导出多页 PDF 或逐页 JPG。 |
| 实时文稿光圈 | 拍摄时以约 320 ms 间隔分析预览帧，自适应轮询 LC100 / SA24 的多种光照增强变体；检测到文稿后用平滑跟踪的发光闭合光圈包住纸张四边，未锁定时保留静态取景框与扫描光束。 |
| 姿态感知与自动矫正 | 加速计 + 陀螺仪互补滤波以约 50 Hz 输出相对重力方向的倾角、横滚与重力投影方向；拍摄时随页面记录姿态与焦距，成片时用重力平面法线与单应矩阵分解恢复真实长宽比，并按重力方向自动旋转 90°/180° 摆正，文字与图片一并校正。 |
| 隐私与离线 | 无网络权限；模型与字体随 APK 打包，首次使用无需下载。 |

## 使用流程

1. **首页**：品牌区、主视觉玻璃卡片与“开始扫描”按钮，下方是扫描图库。点击“选择”或长按扫描卡片进入多选模式，可全选、批量导出与删除。
2. **拍摄页**：全屏 CameraX 预览、文档取景框（四角发光括号、流动扫描光束、可开关的 3×3 参考网格）、实际分辨率标签、AI 裁切状态、“单张 / 连拍”切换、姿态提示胶囊、闪光灯、参考网格开关、最近扫描缩略图与快门。识别到文稿时，取景框切换为贴合纸张四边的呼吸光圈，AI 状态点变绿；姿态胶囊实时显示“姿态 12° · 与文稿较平行”或“建议放平手机”。单张模式拍完即进入编辑；连拍模式可连续拍摄多页，缩略图角标显示本批已拍页数，点击“完成 · N 页”进入多页处理页。首次进入会请求相机权限，拒绝后可重新授权或前往系统设置。
3. **多页处理页**：连拍完成后按顺序对每页运行 AI 自动裁切与增强，显示进度“第 x / N 页”；完成后以双列玻璃卡片展示各页成片，点击任一页可进入编辑页逐页微调；底部可“返回首页”或“导出 N 页”，一次导出多页 A4 PDF 或逐页 JPG。
4. **编辑页**：
   - 顶部：返回、AI 置信度/手动副标题、“重新识别”。
   - 分段切换：“成片预览”与“调整边框”。调整边框中可拖动四个玻璃角点贴合纸张边缘，松手约半秒后自动重建成片。
   - 滤镜：原图、增强、黑白、灰度；切换后从原始大图重新渲染，处理中显示加载指示。
   - 姿态标记：若本页应用了姿态校正，预览区左上角显示“姿态校正 · 倾斜 xx°”胶囊。
   - 底部：“保存并返回”与“导出”。改动会自动保存，返回时会等待最新一次渲染完成。
5. **导出弹层**：选择 PDF 或图片格式，确认后写入 `Download/scanner`，成功页列出实际文件路径。
6. **设置与关于**：显示原图目录、成片目录、导出目录；可关闭“拍摄后自动 AI 裁切”；展示陀螺仪 + 加速计姿态校正说明、模型信息和完整第三方许可列表。

## 关键技术实现

### 1. 最大分辨率拍摄

相关代码：`CameraBinder.kt`。

1. 通过 `ProcessCameraProvider.getCameraInfo(selector)` 取得相机信息，读取 `CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP.getOutputSizes(ImageFormat.JPEG)`，取面积最大者。
2. 将其作为 `ResolutionStrategy(candidate, FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)` 绑定到 `ImageCapture`；该组合绑定失败时自动回退到 `16384×16384` 上界。
3. 预览固定约 `1280×960` 保持取景流畅，拍照使用最高质量模式与 100% JPEG 质量；同时尝试绑定 `640×480` 的 `ImageAnalysis` 做实时文稿检测，若三用例组合不受支持则自动回退为双用例（仅保留静态取景框）。
4. 绑定后读取 `ImageCapture.resolutionInfo` 实际像素；仅当实际像素等于传感器最大 JPEG 时标注“最高分辨率”，否则如实显示实际像素。
5. 读取 `LENS_INFO_AVAILABLE_FOCAL_LENGTHS` 与 `SENSOR_INFO_PHYSICAL_SIZE`，按实际拍照长边换算焦距像素值，随页面记录供姿态校正使用。
6. 竖屏锁定；原图文件不做重新编码，解码阶段通过 `ExifInterface` 按 EXIF 方向校正。

### 2. 端侧 AI 与后处理

- 主模型：DocAligner **FastViT-SA24** heatmap_reg（Apache-2.0，83,084,930 字节，SHA-256 `7f9f5a89…28695bc`，SmartDoc 2015 JI 0.9937）。
- 辅助模型：DocAligner **LC100** heatmap_reg（Apache-2.0，4,767,987 字节，SHA-256 `f4117b78…79594e`，JI 0.9892），在主模型不确定时兜底。
- 输入：原图直接双线性缩放到 256×256，BGR 通道顺序、归一化到 `[0,1]`、NCHW。
- 输出：`heatmap [1,4,128,128]`，四个角点通道的 sigmoid 概率图。
- 解码（`DocAlignerPostprocessor.kt`）：
  1. 每个通道取峰值，四通道峰值的最小值作为置信度；任一通道峰值低于 0.30 则本次推理无效；
  2. 以峰值所在格子为种子，在 128×128 网格上做 8 邻域连通域搜索；
  3. 对连通域内概率平方加权质心（亚像素），映射到 `[0,1]` 并规范化为左上、右上、右下、左下；
  4. 凸性、面积（2%–99.5%）、边长与越界校验，失败则视为未检出。
- 多增强级联（`DocumentDetector.kt` + `AlignerPreprocess.kt`）：
  1. SA24 先跑原图；置信度 ≥ 0.72 直接采用；
  2. 否则依次计算亮度直方图均衡（`lumaEqualize`）与局部光照归一化（25×25 均值除法 + 自动对比度，`localNormalize`），取 SA24 置信度最高者；
  3. SA24 均不可用时，LC100 在均衡、原图、局部归一化、自动对比度四个变体上各跑一次，取置信度最高且 ≥ 0.45 的结果；
  4. 全部失败则回退整幅画面，绝不输出低置信度乱裁。
- 纸边吸附与周边背景清理（`EdgeSnapRefiner.kt`）：
  1. AI 检出后把成图缩到长边不超过 1024 px 的灰度图，沿每条 AI 边**双向**搜索：向内最多 4%、向外最多 3.5% 边长（约 40 个采样步长）；每个步长在 15 个沿边位置比较纸边内外 ±δ 的亮度跃变并取中位数，抑制局部文字、污渍与杂物干扰；
  2. 对跃变曲线做 3 点平滑，按“相对峰值强度 − 0.30×|偏移|/最大偏移”选峰，越靠近原 AI 边代价越小，因此 AI 框已贴边时不会被远处桌面、手指或其他纸张的强边缘拉走；
  3. 定位到纸边后统一再向纸内收 0.25% 边长作为去背景安全边；跃变不足时只做 0.25% 向内收边，**不再无条件向外扩**；
  4. 四边平移后求相邻直线交点得到新四角，校验凸性、单位范围与面积比（0.85–1.25）；失败时退化为 0.25% 向心收边，再失败则保留原框；
  5. 仅在 AI 检测阶段执行，结果随页面角点持久化；手动拖动角点后不会再被自动吸附或收边；
  6. 页面渲染版本升到 4：旧页面在打开、批处理或导出时自动重新识别并应用双向纸边吸附；导出旧成片会重新跑一次端侧检测后再渲染，不会沿用旧版向外扩过的边框。
- 离线基准（与 Android 实现同算法的 Python 复刻，测试样张不随 APK 分发）：
  - 16 张多背景合成挑战集（木纹/格纹/布料/蓝夹、回执与报告、阴影/偏色/干扰物）：0 失败，边界吸附前平均角点误差 3.4 px、平均 IoU 0.9893；双向吸附（含 0.25% 内收）后框面积约为纸面真值的 0.983，四角落在纸边附近（−2.3～+4.8 px），不会把桌布背景带入成片；
  - 39 张真实困难样张（低光、逆光、杂乱、倾斜）：有效检出 34/39；边界吸附原型在 1024 px 灰度尺度与全分辨率结果的角点平均差 0.6 px，对偏内框外移、对含背景的松框内收，单边修正均限制在 −4%～+3.5% 边长以内。

### 3. 透视校正、姿态矫正与滤镜

- 原图永不改写；成片采用内存感知的高清管线（`ImageProcessor.maxProcessDim()` + `ImageStore.decodeOriented`）：
  - 以 `Runtime.maxMemory()` 的 60% 作为“源位图 + 成片位图”峰值预算，动态得到 2560–8192 px 的长边上限（512 MB 堆约 7155 px，768 MB 及以上 8192 px）；
  - 解码采样同时受目标长边、EXIF 方向旋转所需临时副本与堆预算约束，只选择满足条件的最小 2 的幂采样倍率，不再把 4000 px 原图固定压成 2000 px；
  - 12 MP（4000×3000）在常见设备上保持全分辨率；48 MP（8000×6000）在 512 MB 堆设备上解码到 4000×3000，在 768 MB 堆设备上可保留 8000×6000；108 MP 输出约 6000×4500；
  - 滤镜改为 64 行分条读写，取消整图 `IntArray` 副本；裁切后立即回收源位图；透视输出内存不足时把目标长边按 2/3 递减并重新执行同一次透视裁切，不再错误回退为整图缩放。
  - 成片缓存 JPEG 质量由 92 提升到 98；页面索引新增 `renderVersion`，旧版低分辨率成片在打开、导出或批处理时自动按新高清管线重渲染。
- 基础透视：`Matrix.setPolyToPoly` 四点映射源四边形到矩形，抗锯齿 + 双线性过滤，目标尺寸受上述动态长边上限约束。
- 姿态融合（`PoseFusion.kt` + `PoseSensorTracker.kt`）：
  - 加速计提供重力方向，用于初始化四元数并在每次采样时把预测重力方向拉向实测方向（比例增益 0.08）；
  - 陀螺仪以 50 Hz 左右积分角速度更新四元数，单帧间隔超过 0.1 s 时忽略以防跳变；
  - 输出 `tiltDeg`（屏幕法线与竖直方向夹角）、`rollDeg`（图像平面内顺时针横滚角）以及图像坐标系中的重力反方向单位向量 `(upX, upY)`，通过 `StateFlow` 以 60 ms 间隔发布；无陀螺仪时仅靠加速计仍可工作，无加速计时提示“姿态传感器不可用”。
- 拍摄时取 `currentPose()` 与焦距像素写入 `ScanPage`；`LibraryStore` 以向后兼容字段持久化。
- 成片姿态矫正（`SensorRectifier.kt` + `ImageProcessor.cropPerspectiveWithPose`）：
  1. 由 `(upX, upY, tilt)` 还原重力反方向在针孔相机坐标系中的向量 `n = (upX·sinθ, upY·sinθ, -cosθ)`，即水平文稿平面的法线；
  2. 用四角到单位正方形的单应矩阵 `H`，分别对两列 `h1/h2` 满足平面法线约束 `nᵀK⁻¹hᵢ = 0` 求解焦距，并与相机元数据焦距在 ±30% 内加权融合；
  3. 用 `‖K⁻¹h1‖ / ‖K⁻¹h2‖` 得到物理长宽比，相比“取对边较长者”的朴素裁切可补偿俯拍倾角造成的纵向或横向透视压缩，并限制在朴素比例的 ±60% 内以防异常；
  4. 比较重力方向与裁切结果的上/右方向，在倾角 ≥ 8° 且对齐度 ≥ 0.80 时自动旋转 0°/90°/180°/270°，修正横拍、倒拍或纸张侧放；
  5. 把长宽比与旋转合并进目标尺寸和目标角点顺序，仍只做一次透视插值；全部未触发时保持原行为。
- 滤镜：
  - 增强：每通道 1.5%–98.5% 分位拉伸并裁切到 0..255；通道跨度不足 40 时跳过以防噪点；
  - 黑白：亮度分位拉伸后取 Otsu 全局阈值二值化；
  - 灰度：亮度拉伸后转灰度；
  - 原图：仅做透视校正，不额外增强。
- 成片以 JPEG 质量 98 写入应用缓存目录；每页将角点（8 个归一化浮点）、滤镜、原图名、成片名、尺寸、时间与置信度写入 JSON 索引。

### 4. 实时文稿光圈

- 相关代码：`PreviewDocumentAnalyzer.kt`、`PreviewDocumentScanner.kt`、`CameraScreen.kt`。
- `ImageAnalysis` 使用 `STRATEGY_KEEP_ONLY_LATEST`，分析线程每帧先按 `rotationDegrees` 将 `ImageProxy.toBitmap()` 结果旋正，再缩放到 256×256 交给 `PreviewDocumentScanner`；检测节流约 320 ms，丢帧不影响相机预览与拍照。
- `PreviewDocumentScanner` 维护 7 个分支：LC100 原图 / 亮度均衡 / 自动对比度 / 局部归一化，SA24 原图 / 亮度均衡 / 局部归一化。命中后锁定该分支（连续两帧未命中才继续轮询），并把最近一次有效结果保留 1.5 s；轻量分支先试，主模型只在需要时加载。
- `LiveQuadSmoother` 对四角做指数平滑（α = 0.48），单角位移超过 0.24 时直接跳转；短时未检出保留 1.1 s 并渐隐，前 650 ms 视为“新鲜”。
- `LiveDocumentRingOverlay` 将正向归一化四角按 `FILL_CENTER` 中心裁剪映射到预览视图，用 4 层描边叠加出柔光闭合光圈、内侧淡填充与四角光点，并带 1.4 s 呼吸动画；光圈置顶后静态取景框只保留淡虚线、参考网格与低透明度提示，AI 状态点同时变为薄荷绿。

### 5. 液态玻璃 UI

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
│       │   │   ├── docaligner_sa24.onnx  # DocAligner FastViT-SA24 主模型（Apache-2.0，83 MB）
│       │   │   ├── docaligner_lc100.onnx # DocAligner LC100 辅助模型（Apache-2.0，4.8 MB）
│       │   │   └── licenses/            # 模型、依赖与字体许可
│       │   ├── java/com/luminascan/app/
│       │   │   ├── LuminaApp.kt / MainActivity.kt
│       │   │   ├── base/LogUtil.kt
│       │   │   ├── common/              # AppPrefs、QuadGeometry、EdgeSnapRefiner、PoseFusion、SensorRectifier、ImageStore、ImageProcessor、PageRenderer
│       │   │   ├── database/            # ScanPage、LibraryStore、ScanRepository
│       │   │   ├── ml/                  # DocAlignerModel、DocAlignerPostprocessor、AlignerPreprocess、DocumentDetector、PreviewDocumentScanner
│       │   │   ├── feature/
│       │   │   │   ├── home/            # HomeScreen、HomeViewModel
│       │   │   │   ├── camera/          # CameraScreen、CameraViewModel、CameraBinder、PoseSensorTracker、PreviewDocumentAnalyzer
│       │   │   │   ├── editor/          # EditorScreen、EditorViewModel、CropOverlay
│       │   │   │   ├── batch/           # BatchScreen、BatchViewModel、BatchTopBar 等多页组件
│       │   │   │   ├── export/          # ExportManager、ExportSheet
│       │   │   │   └── settings/        # SettingsDialog
│       │   │   └── ui/
│       │   │       ├── theme/           # 颜色、字体、间距、Material 主题
│       │   │       └── components/      # AuroraBackground、Glass、Illustrations
│       │   └── res/                     # 字符串、颜色、主题、字体、图标
│       └── test/                        # JVM 单元测试（含真实模型输出黄金样例、姿态融合与校正几何测试）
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

# 单元测试（47 个用例）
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

- JVM 单元测试 `53/53` 通过：
  - `QuadGeometryTest`（11 项）：角点规范化与凸性、面积、边长、归一化合理性、裁切目标尺寸；
  - `DocAlignerPostprocessorTest`（7 项）：真实模型输出黄金热图（四角误差 < 0.008 归一化单位）、高斯峰解码、峰值连通域选择、弱峰/空白回退、置信度取最小值、退化四边形拒绝、通道乱序规范化；
  - `AlignerPreprocessTest`（7 项）：自动对比度、亮度直方图均衡、局部光照归一化、边界反射、BGR 平面写入、非法尺寸拒绝，以及与 Python 参考实现逐像素比对的预处理黄金向量（最大偏差 ≤ 1 灰阶）；
  - `PoseFusionTest`（8 项）：初始空状态、平放/竖立/前倾/横滚的倾角与重力方向、陀螺仪积分、加速计拉回漂移、异常时间间隔忽略；
  - `SensorRectifierTest`（9 项）：正面拍摄不触发、15°/25°/30°/40° 倾角下由姿态法线 + 单应矩阵恢复 A4 真实长宽比、目标尺寸与最大边限制、焦距提示回退、四个重力方向的 0°/90°/180°/270° 自动摆正、接近平放不旋转、旋转后宽高交换、整幅画面/空姿态安全跳过；
  - `LiveQuadSmootherTest`（5 项）：首次命中、指数平滑、大跳变吸附、短时保持与渐隐过期、重置；
  - `EdgeSnapRefinerTest`（6 项）：偏内 AI 框吸附回纸边并向内收边、松框把带入的背景收回到纸边内侧、低对比背景下只做小幅向内去背景、过大偏移不跳向远处背景、整幅画面拒绝吸附、结果保持凸性与单位范围。
- 发布包：`LuminaScan-1.3.3-release.apk`，约 111 MB，SHA-256 `17357447865937df7d32df9aa7da09184b73949b4b66cabf52aec13fa21b3583`。
- 发布包校验：
  - `apksigner verify`：v2 签名有效，证书 `CN=Lumina Scan`；
  - `aapt2 dump badging`：`com.luminascan.app`、`versionName 1.3.3`、`versionCode 7`、`targetSdk 35`、`minSdk 26`、`native-code: arm64-v8a, armeabi-v7a`；
  - `zipalign -c -P 16 4`：通过（支持 16 KB 页大小）；
  - 权限仅有 `CAMERA`、旧系统 `WRITE_EXTERNAL_STORAGE` 与 `READ_EXTERNAL_STORAGE`（均为 maxSdkVersion=28，后者由 CameraX 合并）与 AndroidX 内部动态接收器权限，无 `INTERNET`。
- 修复了 1.0.0 首次构建的启动闪退：首页曾将自适应图标 XML（`R.mipmap.ic_launcher`）传给 `painterResource`，现改为独立位图 `R.drawable.ic_brand_mark`。
- 1.3.0 新增实时文稿光圈与姿态校正；1.3.1 修复解码采样导致的分辨率腰斩与成片压缩偏糊问题；1.3.2 加入边界吸附；1.3.3 改为双向纸边吸附与向内去背景，修正外扩带入周边杂物的问题。
- 沙箱无 KVM，运行时验证受限；未进行真机相机实拍验证，建议在真机安装后实测拍摄、AI 裁切与导出。

> 真实相机最大分辨率取决于设备厂商的 Camera2 实现；模拟器使用虚拟摄像头，适合验证界面、AI 推理、保存与导出路径，不能代表真机传感器分辨率。

## 已知限制

- 仅支持单页四边形文档；未实现书页曲面展平、OCR、文字识别或更多拍摄控制。
- 固定竖屏，未单独适配横屏/平板。
- 姿态校正基于“文稿位于水平面”的假设，并依赖相机焦距元数据或单张图像解算的焦距；对明显卷曲、折痕或严重非平面纸张无法还原，极端倾角（超过约 60°）下长宽比估计会变不可靠并被限制在安全范围内。设备缺少陀螺仪仍可用加速计估计倾角与方向，但动态响应变慢；缺少加速计时自动跳过姿态校正。
- 实时光圈依赖预览帧分析，首次打开相机时主模型加载与预览推理会让光圈晚 1–2 秒出现；设备若不支持三用例并发，或预览帧中未检出清晰四边，则保留静态取景框。
- 角点可自由拖动；若拖成严重凹形或自交，后处理会按质心角度重新排序，成片可能不符合预期，可用“重新识别”恢复。
- 原图位于 `Android/data/...` 应用专属目录，部分文件管理器访问受限，卸载应用会被删除；长期归档请使用导出。
- 成片分辨率为内存感知的动态上限：常见 12 MP 原图保留 4000 px 长边；48 MP 原图在 512 MB 堆设备上约 4000 px、在 768 MB 堆设备上可保留约 8000 px；源图或输出内存不足时会自动降低采样/目标尺寸并重试同一次裁切。
- 首次使用 AI 裁切时会把 83 MB 的 SA24 模型从 assets 复制到应用私有目录并加载，低端机首次识别可能多等待 1–3 秒；后续调用复用已加载会话。
- 模型体积较大（主模型 83 MB），APK 约 111 MB；仅打包 `arm64-v8a` 与 `armeabi-v7a`，未包含 x86_64。
- 无摄像头设备会提示“未找到可用摄像头/无法绑定”，不影响其它页面。

## 致谢与许可

- 感谢 DocsaidLab 开源 DocAligner 模型与推理示例（Apache-2.0）；感谢 ONNX Runtime、Jetpack Compose、CameraX、Coil、Manrope 等开源项目。

应用代码：GPL-3.0，© 2026 Lumina Scan contributors。模型与第三方组件保留各自许可，详见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
