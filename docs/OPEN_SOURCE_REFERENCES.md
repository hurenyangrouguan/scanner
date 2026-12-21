# 开源项目参考与借鉴说明

开发前调研了 GitHub 上的开源文档扫描项目与液态玻璃 Compose 实现。以下说明各自被借鉴的内容；除明确标注的模型与后处理算法外，**没有复制这些项目的源代码或美术资源**。

## 文档扫描与 AI 裁切

| 项目 | 许可 | 借鉴内容 | 与本项目的关系 |
| --- | --- | --- | --- |
| [MakeACopy](https://github.com/egdels/makeacopy) | Apache-2.0 | **DocQuadNet-256** 文档角点模型、256×256 黑色 letterbox 预处理、角点热图 5×5 二次峰细化、页面掩码 PCA 四边形、`choosePath` 双分支择优与几何惩罚。 | 直接采用其集成的 EntropIA v4 ONNX 模型（未修改），并将 `DocQuadPostprocessor.java` 的关键逻辑改写为 Kotlin（`DocQuadPostprocessor.kt`），已保留 Apache-2.0 归属声明。 |
| [DocScanner](https://github.com/Mahbodbe/doc-scanner) | 开源（以仓库为准） | 拍摄 → 滤镜 → 多页导出 PDF/图片的流程；滤镜胶囊；导出到 `Download/<应用名>` 的目录约定。 | 仅借鉴交互与产品流程。 |
| [scanimage](https://github.com/arizu-id/scanimage) | 开源（以仓库为准） | 四角可拖动裁切、透视拉直、自动增强/黑白纸张效果；使用 MediaStore 兼容分区存储。 | 仅借鉴交互与滤镜方向，裁切蒙层与滤镜为自研实现。 |
| [ClearScan](https://github.com/SuiYueMengHen/ClearScan) | 开源（以仓库为准） | 本地优先（离线）扫描工作流；实时取景框引导；低置信度回退以避免错误裁切。 | 仅借鉴流程与回退策略。 |
| [Smart Scan](https://github.com/ste030/smart-scan) | MIT | 圆角角点手柄、批量选择与 PDF/JPEG 导出、应用专属原图留存。 | 仅借鉴交互思路。 |

> 说明：`DocQuadNet-256` 由 MakeACopy 社区训练/集成，EntropIA v4 权重由 HLab 微调，模型主页为 <https://huggingface.co/agusnieto77/docquadnet-256-entropia>，许可 Apache-2.0。

## 液态玻璃 UI

| 项目 | 借鉴内容 | 与本项目的关系 |
| --- | --- | --- |
| [Liquid Glass Compose（Mortd3kay）](https://github.com/Mortd3kay/liquid-glass-android) | 思路：Android 13+ 可用 AGSL 着色器实现真实模糊/折射，旧系统回退为渐变模拟。 | 考虑到 minSdk 26 与构建稳定性，本项目没有引入该实验性库，而是在 `ui/components/Glass.kt` 自研“渐变玻璃 + 高光 + 细边 + 柔和投影”的统一玻璃容器，并由 `AuroraBackground` 的流动极光提供折射底色。 |
| [AndroidLiquidGlass（Kyant0）](https://github.com/Kyant0/AndroidLiquidGlass) | 思路：高光内折射、镜面高光、玻璃底部的色彩透出。 | 在玻璃填充中实现左上高光径向渐变、右下蓝色透出与顶部镜面细线。 |
| [liquid-glass-compose（rookasrudzianskas）](https://github.com/rookasrudzianskas/liquid-glass-mac-windows-ios-android) | 思路：统一的 GlassSurface / GlassButton 设计令牌。 | 形成 `GlassSurface`、`GlassCard`、`GlassPillButton`、`GradientButton`、`SegmentedGlass`、`FilterGlassChip` 组件族。 |

## 许可兼容性

- GPL-3.0 应用可以包含 Apache-2.0 代码与模型、MIT 组件与 OFL 字体；分发时保留原始版权与许可文本（见 `THIRD_PARTY_NOTICES.md` 与 `app/src/main/assets/licenses/`）。
- 任何再分发请保留 `LICENSE`、`THIRD_PARTY_NOTICES.md` 与 `assets/licenses/` 下的许可文件。
