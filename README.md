# 明察 MingCha

[English](README.en.md) | 中文

[![Build APK](https://github.com/finebear-lang/mingcha/actions/workflows/build.yml/badge.svg)](https://github.com/finebear-lang/mingcha/actions/workflows/build.yml)
[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

一个**只读**的 Android 应用行为观察工具。不用 Root、不用电脑、不用 ADB，把系统里本来就有、但没人替你翻译的事实摊开：每个应用要走了哪些权限、挂着哪些"特殊能力"、今天被用了多久、耗了多少流量。

> **设计前提：不申请 `INTERNET` 权限。** 数据出不去，不是靠自觉，是靠系统不给这个能力。

**下载**：[最新版本](https://github.com/finebear-lang/mingcha/releases/latest) · 需要 Android 8.0 及以上

## 功能

| 页面 | 内容 |
|---|---|
| 首页 | 隐私体检分、安装应用数、高风险数、今日全机前台时长与流量、**近 7 天趋势**、风险最高的 5 个应用、被要得最多的权限 |
| 应用 | 搜索 + 按风险 / 今日使用 / 名称排序；每个应用显示风险等级与权限概要 |
| 应用详情 | 风险评分条、今日前台时长、今日流量、**近 14 天趋势（时长 / 流量可切）**、APK 体积、特殊能力（无障碍 / 通知使用权 / 设备管理员 / 悬浮窗 / 使用情况访问 / 电池白名单）、权限清单、安装来源与时间、跳转系统应用信息页 |
| 权限 | 按权限维度聚合：同一条权限被多少应用要走了，点开看名单 |
| 关于 | 三条硬规矩、状态、导出 JSON（走系统分享，由用户决定发给谁） |

## 风险模型

每个应用的风险分 = Σ 已申请敏感权限权重 + Σ 特殊能力权重（系统应用 ×0.85），封顶 100。

- 权限权重示例：后台位置 26、读取短信 18、读通话记录 14、麦克风 12、精确位置 12、相机 10、读取通讯录 10、悬浮窗 12……
- 特殊能力：无障碍 25、设备管理员 25、通知使用权 15、悬浮窗 12、使用情况访问 10、电池白名单 6
- 分级：≥60 高、30–59 中、<30 低

隐私体检分 = `100 - 平均风险 × 1.1`，钳制在 15–97。

## 截图

真实 Compose 渲染（Paparazzi + layoutlib，非手绘稿），示例数据为演示用：

| | |
|---|---|
| ![首页](dist/screenshots/01-首页.png) | ![应用清单](dist/screenshots/02-应用清单.png) |
| ![应用详情](dist/screenshots/03-应用详情.png) | ![权限总览](dist/screenshots/04-权限总览.png) |

## 权限

只申请两个：

- `QUERY_ALL_PACKAGES`：Android 11+ 列出全部已安装应用所必需
- `PACKAGE_USAGE_STATS`：特殊权限，需用户在系统设置里手动开启；开之前应用照常可用，只是"今日使用 / 流量"显示未授权

**没有** `INTERNET`，也没有存储、通讯录、定位等任何运行时权限。

## 隐私与安全

| 项目 | 做法 | 为什么 |
|---|---|---|
| 网络 | 清单里不申请 `INTERNET` | 不是"承诺不上传"，是系统层面没有这个能力，想传也传不出去 |
| 数据 | 本地 SQLite，按天存聚合值，保留 90 天，可一键清除 | 只记「某天某应用用了多久、收发多少字节」，不记事件、页面或内容；库在应用私有目录，不上传 |
| 导出 | 走系统分享（`ACTION_SEND`） | 发不发、发给谁，由用户点那一下决定 |
| 组件暴露 | 只有启动页 `exported="true"` | 外部应用无法直接拉起详情页或权限页 |
| 权限 | 只有两条，且都不是运行时敏感权限 | 不碰相机、麦克风、通讯录、位置 |

## 构建

需要 JDK 17 和 Android SDK（compileSdk 35 / build-tools 35.0.0），然后在仓库根目录：

```bash
# 1. 指向你的 SDK（或直接用 Android Studio 打开，会自动生成 local.properties）
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

# 2. 编译
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

- Kotlin 2.0.21 / AGP 8.7.3 / Gradle 8.9（wrapper 已带）/ JDK 17
- minSdk 26（Android 8.0），targetSdk 35
- release 启用 R8 混淆 + 资源压缩，单模块，无第三方 SDK、无广告、无统计

构建产物在 `app/build/outputs/apk/release/`。已经签好名的安装包放在 [Releases](https://github.com/finebear-lang/mingcha/releases/latest)，仓库里只保留 Paparazzi 渲染的截图（`dist/screenshots/`）。

### 签名

仓库**不包含**签名文件，代码里也没有默认口令。构建时从本机 `~/.gradle/gradle.properties` 读取：

```properties
MINGCHA_STORE_FILE=/绝对路径/mingcha-release.jks
MINGCHA_STORE_PASSWORD=你的口令
MINGCHA_KEY_ALIAS=mingcha
MINGCHA_KEY_PASSWORD=你的口令
```

```bash
./gradlew assembleRelease   # 产物直接用该证书签名
```

本机没有配置密钥时，release 退回 debug 签名，保证 CI 和临时构建仍能出包；CI 会把这种产物改名成 `*-DEBUG-SIGNED.apk`，不会被误当正式包。

> **1.0.1 更换了发布证书。** 1.0.0 用的是临时密钥，两者不兼容：装过 1.0.0 的需要先卸载，从 1.0.1 起才能正常覆盖升级。

### 截图回归

页面截图由 Paparazzi 用 layoutlib 真实渲染，不是手绘稿：

```bash
./gradlew recordPaparazziDebug      # 重新生成 app/src/test/snapshots/images/
./gradlew verifyPaparazziDebug      # 与基准图比对，UI 改动会被卡住
```

### CI

`.github/workflows/build.yml` 在每次 push / PR 时构建 release APK，并做一件守门的事：
**只要 APK 的清单里出现 `INTERNET`，直接让构建失败**。README 里的承诺由 CI 兜底，而不是靠自觉。

## 使用

```bash
# 自己构建的包
adb install app/build/outputs/apk/release/app-release.apk
```

也可以从 [Releases](https://github.com/finebear-lang/mingcha/releases/latest) 直接下载已签名的安装包（文件名形如 `MingCha-<版本>.apk`），再拷到手机上用文件管理器打开。

首次进入后点首页那条黄色提示，去系统设置里打开「使用情况访问」——今天的时长、流量和趋势才会出现。应用清单和风险评分不需要这个授权。

## 项目结构

```
app/src/main/java/com/mingcha/app/
├── MainActivity.kt   应用骨架与导航
├── Repo.kt           只读数据层：权限、特殊能力、用量、流量
├── Models.kt         AppEntry / Snapshot 等数据模型
├── HomeScreen.kt     首页
├── AppsScreen.kt     应用清单
├── DetailScreen.kt   应用详情
├── PermsScreen.kt    权限总览
├── AboutScreen.kt    关于
├── Components.kt     评分环、风险标签、图标加载
├── Theme.kt          配色与字体
└── Util.kt           格式化
```

## 技术栈

- Kotlin 2.0.21 / Jetpack Compose（Material 3）
- AGP 8.7.3 / Gradle 8.9 / JDK 17
- R8（release 混淆 + 资源压缩）
- SQLiteOpenHelper（历史存储，无第三方数据库/图表库）
- minSdk 26（Android 8.0）/ targetSdk 35
- 单模块，无网络库、无广告 SDK

## 许可证

[Apache License 2.0](LICENSE)，可商用、可修改、可再分发，需保留版权与许可声明。

第三方组件（AndroidX / Jetpack Compose / Kotlin 等）同为 Apache-2.0，来源与版权见 [NOTICE](NOTICE)。

## 边界（说清楚，免得误会）

- 只读：不会替你撤销权限、不会强杀后台、不会伪造系统状态。要动手，详情页会把你送到系统设置。
- 流量数据来自 `NetworkStatsManager`，部分机型对无卡查询移动流量有限制，会静默跳过。
- 风险分是启发式排序，不是判决书：它只回答"先看谁"。
- 历史是系统统计的日聚合：换机、清除数据或重装都会丢失，不做云同步；个别 ROM 的日统计可能缺天，界面不会假装完整。
- `QUERY_ALL_PACKAGES` 是 Google Play 的敏感权限，这个包适合侧载 / 自用 / 上 F-Droid，不适合直接上架。

## 已验证 / 未验证

**已验证**：Gradle 构建通过（debug + release）、R8 混淆通过、APK 签名有效、清单里只有两条权限且没有 `INTERNET`、启动图标资源可解析、五个页面能由真实 Compose 代码渲染出图、CI 绿。

**未验证**：没有真机或模拟器（构建环境无 KVM），所以**没有实机安装运行过**。首次装到手机上如果有问题，最可能出在个别 ROM 对 `PACKAGE_USAGE_STATS` / `NetworkStatsManager` 的返回差异上。

## 更新日志

| 时间 | 版本 | 变更 |
|---|---|---|
| 2026-12-10 | **1.1.3** | 修正历史统计口径：时长不再重复累加（此前一周会显示成 160 小时）；流量按天回填不再堆到第一天；升级时清空旧口径数据并自动重算 |
| 2026-12-10 | **1.1.2** | 关于页版本号改为从系统读取，不再写死（1.0.0–1.1.1 一直误显示 1.0.0） |
| 2026-12-10 | **1.1.1** | 未授权时的显示修正：需要「使用情况访问」的指标统一显示「需要授权」并给出开启入口，不再显示 0；应用数、风险评分等不受影响 |
| 2026-12-10 | **1.1.0** | 新增历史：本地 SQLite 按天记录每个应用的前台时长与流量，保留 90 天；首页近 7 天趋势、详情页近 14 天趋势；首次打开从系统回填 14 天；关于页可一键清除；统计不含明察自身 |
| 2026-12-10 | **1.0.1** | 更换发布签名证书（1.0.0 为临时密钥）；签名配置改为从 `~/.gradle/gradle.properties` 读取，代码中不再有默认口令；CI 会标注 debug 签名产物 |
| 2026-12-10 | **1.0.0** | 首个版本：应用清单、权限 / 特殊能力透视、隐私体检分、今日使用与流量、权限聚合视图、JSON 导出 |

---

同作者的其他项目：[发财猫视频 · Android IPTV 播放器](https://github.com/finebear-lang/iptv-player-android)
