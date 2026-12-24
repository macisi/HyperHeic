# 澎湃轻图 (HyperHeic)

<p align="left">
  <strong>简体中文</strong> · <a href="README.md">English</a>
</p>

[![CI](https://github.com/macisi/HyperHeic/actions/workflows/ci.yml/badge.svg)](https://github.com/macisi/HyperHeic/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/License-Apache--2.0-blue.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-13%2B%20(API%2033%2B)-0D84FF.svg)](https://developer.android.com)
[![HyperOS](https://img.shields.io/badge/设计语言-HyperOS%204%20(Miuix)-0D84FF.svg)](https://github.com/compose-miuix-ui/miuix)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF.svg)](https://kotlinlang.org)

专为 **小米澎湃 OS（HyperOS）** 用户打造的开源、**100% 本地离线**照片瘦身工具。一键将「传奇一瞬」等模式生成的超大 **8K JPEG** 批量转换为紧凑的 **HEIC**，同时支持灵活分辨率缩放、无损 EXIF/徕卡参数保留、实验性 **Ultra HDR 增益图**封装，并完全遵循 **HyperOS 4** 设计规范。

---

## 为什么做澎湃轻图？

小米相机默认拍照使用 **4K HEIC**，体积小、画质高；但使用「传奇一瞬」等模式拍摄时会生成 **8K JPEG**，单张动辄十几 MB 甚至几十 MB。**澎湃轻图** 帮你在不破坏相册时间线、不丢失 EXIF 元数据的前提下，轻松释放数十 GB 手机空间。

## 核心特性

- **自动扫描 + 手动选图**：默认筛出 `DCIM/Camera` 中大于 4K 的 JPEG，支持切换「大于 4K / ≥ 5 MB / 全部 JPEG」及「仅相机」；也可不授完整权限直接从系统相册挑图。
- **分辨率预设与画质调节**：内置 `4K (4096px)`、`50% 缩放`、`原分辨率`、`自定义长边（512–16384px）`，自动对齐偶数宽高、不放大原图；HEIC 质量支持 `60–98`（推荐 `88–92`）。
- **无损原地 EXIF 与时间线保留**：在原始 JPEG 的 APP1 `Exif\0\0` 字节块上原地修正 `Orientation → 1` 与宽高标签，完整保留机型、徕卡/相机 MakerNote、GPS 和拍摄时间，相册排序不乱。
- **实验性 Ultra HDR 增益图（Android 14+）**：自动尝试封装 ISO/IEC 21496-1 `tmap` 派生项并重新解码校验；设备或解码器不兼容时自动安全回退到 SDR HEIC。
- **安全的原图处理开关**：支持「转换后移入回收站」或「保留原图」；仅在新 HEIC 校验成功后触发系统确认框（小米相册回收站可随时恢复）。
- **空间节省统计**：实时汇总累计释放空间、转换张数、平均压缩率，以及单张 EXIF / Ultra HDR 状态。
- **零网络权限、纯本地运行**：Manifest 不包含 `INTERNET` 权限，所有处理均在手机端离线完成。

## HyperOS 4 设计规范

完全基于开源组件库 [`compose-miuix-ui/miuix`](https://github.com/compose-miuix-ui/miuix)（`0.9.5-rc06`）构建，零 Material 3 混用：
- **液态柔光玻璃（Liquid Glass）**：`GlassTopAppBar` 渐进模糊顶栏、`GlassIconButton`、`GlassSegmentedTabRow`、`GlassFloatingToolbar`、`GlassBottomSheet`、`GlassDialog`、`GlassDropdownPreference`。
- **G2 连续曲率圆角（Squircle）**：卡片、相册网格、徽章与浮层统一连续曲率。
- **Monet 动态取色**：`ColorSchemeMode.MonetSystem` 自动适配壁纸色调与深浅色模式。
- **大标题折叠与物理按压反馈**：`MiuixScrollBehavior` 与 `PressFeedbackType.Sink` 微交互。

## 本地构建与安装

```bash
# 运行单元测试、Lint 检查并编译 Debug + R8 Release APK
./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease --no-daemon

# 安装到已连接的小米手机
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## 发版流程

[release.yml](.github/workflows/release.yml) 支持 **GitHub 页面手动触发（`workflow_dispatch`）** 与 **推送 `v*` Tag** 自动发版，内置单测、Lint、`apksigner` 签名校验、自动提取 [CHANGELOG.md](CHANGELOG.md) 更新日志，并自动上传签名 APK、`SHA256SUMS.txt` 与混淆映射文件 `mapping.txt`。详细说明见 [docs/RELEASING.md](docs/RELEASING.md)。

## 致谢

- [compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix) — 高还原度的 HyperOS Compose UI 组件库。
- [AndroidX HeifWriter](https://developer.android.com/jetpack/androidx/releases/heifwriter) — 硬件加速 HEIF/HEIC 编码支持。

## 免责声明

**澎湃轻图（HyperHeic）** 是独立的社区开源项目，与小米科技有限责任公司无任何隶属、授权或赞助关系。

## 开源协议

基于 [Apache License 2.0](LICENSE) 开源。
