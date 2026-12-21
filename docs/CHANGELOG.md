# 更新记录

## 1.0.0 — 2026-12-22

- 首个公开版本：CameraX 最大分辨率拍摄、端侧 DocQuadNet-256 自动裁切、透视校正与四档滤镜、液态玻璃界面、图库多选、PDF/JPG 导出到 `Download/scanner`。
- 修复：首页品牌图标错误地把自适应图标 XML 传给 `painterResource` 导致启动闪退，现已改为独立位图 `res/drawable-nodpi/ic_brand_mark.png`。
- 发布包启用 R8 混淆与资源收缩，保留 `ai.onnxruntime.**` JNI 入口；APK 支持 `arm64-v8a`、`armeabi-v7a`、`x86_64`。
