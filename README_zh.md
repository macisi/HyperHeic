# 澎湃轻图 (HyperHeic)

<p align="left">
  <strong>简体中文</strong> · <a href="README.md">English</a>
</p>

[![CI](https://github.com/macisi/HyperHeic/actions/workflows/ci.yml/badge.svg)](https://github.com/macisi/HyperHeic/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/License-Apache--2.0-blue.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-13%2B%20(API%2033%2B)-0D84FF.svg)](https://developer.android.com)
[![HyperOS](https://img.shields.io/badge/设计语言-HyperOS%204%20(Miuix)-0D84FF.svg)](https://github.com/compose-miuix-ui/miuix)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF.svg)](https://kotlinlang.org)

<p align="center">
  <img src="docs/screenshots/hero-banner.png" alt="澎湃轻图 HyperHeic 主视觉" width="100%" />
</p>

专为 **小米澎湃 OS（HyperOS）** 用户打造的开源、**100% 本地离线**照片瘦身工具。一键将「传奇一瞬」等模式生成的超大 **8K JPEG** 批量转换为紧凑的 **HEIC**，完整保留 EXIF/徕卡参数、**Display P3 广色域**与 **Ultra HDR 增益图**，内置**动态照片自动保护**与后台实时进度通知，并严格遵循 **HyperOS 4** 设计语言。

---

## 实机预览（Xiaomi 18 Pro Max · HyperOS 4.0）

| 浅色主屏与悬浮栏 | OLED 深色与液态 Toast | 长按详情与 P3 检测 | 转换完成与 Ultra HDR ✓ |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/main-light.png" width="200" /> | <img src="docs/screenshots/main-dark.png" width="200" /> | <img src="docs/screenshots/photo-detail.png" width="200" /> | <img src="docs/screenshots/conversion-summary.png" width="200" /> |

<p align="center">
  <img src="docs/screenshots/settings-sheet.png" alt="HyperOS 4 转换设置页" width="260" />
</p>

---

## 为什么做澎湃轻图？

小米相机默认拍照使用 **4K HEIC**，体积小、画质高；但使用「传奇一瞬」等模式拍摄时会生成 **8K JPEG**，单张动辄 25–40 MB。**澎湃轻图** 实测可将 **`33.7 MB` 压缩至 `1.6 MB`（-95%）**，不破坏相册时间线、不丢 EXIF/广色域/HDR，轻松释放数十 GB 手机空间。

## 核心特性

- **自动扫描、排序与已转识别**：默认筛出 `DCIM/Camera` 大图（支持 `大于 4K / ≥ 5 MB / 全部 JPEG`、`仅相机`），支持**按时间 / 按体积**排序、自动标记已存在同名 `.heic`/`.avif` 的 `已转` 照片；支持免权限系统选图以及从**小米相册直接分享导入**（`ACTION_SEND` / `ACTION_SEND_MULTIPLE`）。
- **渐进式设置与三大快捷场景**：顶部提供一键场景卡（**均衡省空间** `4K · 90`、**原像素保真** `原图 · 92`、**极致瘦身** `4K · 82`），日常仅保留尺寸、带动态语义标签的画质滑块（`512–16384px` 偶数对齐、绝不放大原图）与原图处理；可折叠的「**专业与影像选项**」内提供硬件极速 / 软件高保真编码切换、实验性全范围 **AVIF** 输出及元数据精细开关（状态跨会话持久化）。
- **A/B 同步缩放画质对比 & 端侧 SSIM/PSNR**：在移入回收站前，点击完成列表中的任意照片即可展开 `1×–4×` 同步缩放、卷帘拖拽或按住对比原图与成品，并直接在端侧计算 BT.709 亮度 **SSIM** 与 **PSNR**，以「视觉近乎无损」等直白结论主次呈现。
- **Full-Range 全范围精准色彩还原**：基于流式 BT.601 Full-Range（`0–255`）YUV420 编码管线匹配小米相机原生 HEIC 规格，避免 Display P3→sRGB 二次色域挤压；并将 `essential=true` Display P3 `colr(prof)` 绑定到主图、全部 Tile 及 Ultra HDR `tmap`，徕卡鲜艳色温通透不发灰。
- **防体积倒挂安全阀**：写入相册前自动校验输出大小，若 `输出体积 ≥ 原图`，静默跳过并保留原图，绝不误入回收站队列。
- **动态照片（Live Photo）自动保护**：单次扫描识别 XMP `GCamera:MotionPhoto`、`MicroVideo`、`MiCamera:LivePhoto` 及 `MVIMG_`/`LIVE_` 前缀，打上 `动态` 徽标并默认保护跳过，避免转换后丢失动态视频。
- **无损 EXIF 与 Ultra HDR 增益图**：在原始 APP1 `Exif\0\0` 原地修正 `Orientation → 1` 与宽高（保留徕卡 MakerNote、GPS 与拍摄时间）；Android 14+ 自动封装 ISO/IEC 21496-1 `tmap` 增益图并降采样校验，不兼容时安全回退 SDR。
- **后台前台服务 + Live Updates / 超级岛**：大批量转换运行于 `dataSync` 前台服务，支持 Android 16/17 `Notification.ProgressStyle` 实时更新与紧凑 `miui.focus.param` 超级岛元数据，切后台/锁屏不中断。
- **零网络权限、纯 64 位与 16 KB 对齐**：Manifest 无 `INTERNET` 权限，纯 `arm64-v8a`、原生库 **16 KB 页对齐**、动态 LRU 缓存配合 `onTrimMemory` 主动回收，签名正式包仅 **`~4.0 MB`**。

## HyperOS 4 设计语言

完全基于开源组件库 [`compose-miuix-ui/miuix`](https://github.com/compose-miuix-ui/miuix)（`0.9.5-rc06`）构建，零 Material 3 混用：
- **液态柔光玻璃与系统模糊**：`GlassTopAppBar` 渐进模糊顶栏、`GlassSegmentedTabRow`、`GlassFloatingToolbar`、`HyperGlassToast` 顶部浮窗，配合 `WindowDialog` / `WindowBottomSheet` 的 SurfaceFlinger `FLAG_BLUR_BEHIND`。
- **纯净澎湃色板与深色冷启**：`#F7F7F7` 浅色与 `#000000` OLED 深色 + `#3482FF` 主题蓝，补齐 `values-night/themes.xml` 消除深色启动白闪。
- **G2 超椭圆、全套原生图标与叠光轻羽图标**：全局连续曲率圆角、设置/统计/详情/对比与操作栏全面接入原生 HyperOS 4 (`MiuixIcons.Symbol`) 图标体系、触感反馈分级、折叠屏/平板/自由窗口自适应布局，以及无工具感叠层液态玻璃图标（含单色主题版）。

## 本地构建与安装

```bash
# 运行单元测试、Lint 检查并编译 R8 签名 Release APK
./gradlew testDebugUnitTest lintDebug assembleRelease -PreleaseVersion=1.2.0 --no-daemon

# 安装到已连接的小米手机
adb install -r app/build/outputs/apk/release/app-release.apk
```

发版自动化流程见 [docs/RELEASING.md](docs/RELEASING.md)，版本更新记录见 [CHANGELOG.md](CHANGELOG.md)。

## 致谢

- [compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix) — 高还原度的 HyperOS Compose UI 组件库。
- [AndroidX HeifWriter](https://developer.android.com/jetpack/androidx/releases/heifwriter) — 硬件加速 HEIF/HEIC 编码支持。

## 免责声明

**澎湃轻图（HyperHeic）** 是独立的社区开源项目，与小米科技有限责任公司无任何隶属、授权或赞助关系。

## 开源协议

基于 [Apache License 2.0](LICENSE) 开源。
