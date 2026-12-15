# 明察 MingCha

[English](README.en.md) | 中文

[![Build APK](https://github.com/finebear-lang/mingcha/actions/workflows/build.yml/badge.svg)](https://github.com/finebear-lang/mingcha/actions/workflows/build.yml)
[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

一个观察应用行为、清理已知遥测组件的 Android 工具。观察部分只读，不用 Root；清理遥测需要 Shizuku（Android 11 及以上可用无线调试启动），每次卸载都要你确认。它把系统里本来就有、但没人替你翻译的事实摊开：每个应用要走了哪些权限、挂着哪些"特殊能力"、今天被用了多久、耗了多少流量。

> **设计前提：不申请 `INTERNET` 权限。** 数据出不去，不是靠自觉，是靠系统不给这个能力。

**下载**：[最新版本](https://github.com/finebear-lang/mingcha/releases/latest) · 需要 Android 8.0 及以上

## 功能

| 页面 | 内容 |
|---|---|
| 首页 | 隐私体检分（可展开看总分口径）、安装应用数、高风险数、今日全机前台时长与流量、**近 7 天趋势**、风险最高的 5 个应用、被要得最多的权限 |
| 应用 | 搜索 + 按风险 / 今日使用 / 名称排序；每个应用显示风险等级与权限概要 |
| 应用详情 | 风险评分条 + **可展开的分数拆解（每一项得多少分、为什么）**、今日前台时长、今日流量、**近 14 天趋势（时长 / 流量可切）**、APK 体积、特殊能力（无障碍 / 通知使用权 / 设备管理员 / 悬浮窗 / 使用情况访问 / 电池白名单）、权限清单、安装来源与时间、**上报组件事实卡（包名命中或 APK 内含已知地址时显示采集字段与出处）**、跳转系统应用信息页 |
| 权限 | 按权限维度聚合：同一条权限被多少应用要走了，点开看名单 |
| 上报 | 内置名单里的运营商 / 系统上报组件在本机是否命中；分别列出包名命中和 APK 内容命中（含命中的应用）；给出卸载 / 停用命令（需电脑 ADB）、屏蔽地址和注意事项 |
| 清理 | 按 TelemetryCleaner 的 14 个包清单显示当前用户状态；没装 Shizuku 时可引导安装内置的 v13.6.0；通过 Shizuku 卸载 / 停用 / 恢复，显示命令、退出码和输出；每次卸载都要确认，未授权的按钮置灰 |
| 关于 | 三条硬规矩、状态（含 APK 内容扫描进度）、**外观（跟随系统 / 深色 / 浅色）**、导出 JSON（走系统分享，由用户决定发给谁） |

## 风险模型

权限先按类别归并，再算分——目的是让"权限多"本身不再等于"分高"：

- 同一类别里取最重的一条，其余按 30% 计入（类别：位置 / 相机麦克风 / 通讯录 / 短信通话 / 文件媒体 / 系统设置与悬浮窗 / 传感器 / 网络）
- 特殊能力（无障碍 25、设备管理员 25、通知使用权 15、悬浮窗 12、使用情况访问 10、电池白名单 6）单独计入
- 已知上报组件：包名命中加 25；只在 APK 里扫到已知地址加 8
- 系统应用整体 ×0.85
- 原始分经饱和曲线压到 **0–97**：`100 × (1 − e^(−原始分 / 80))`

所以 29 项权限的重度应用大约落在 88–95，而不是统统顶到 100——轻重之间还看得出区别。分级：≥60 高、30–59 中、<30 低。

隐私体检分 = `100 - 平均风险 × 1.1`，钳制在 15–97。

**分不是黑箱**：应用详情页点「这笔分怎么算的」，会按类目列出得分、特殊能力逐项列出、原始分、系统折扣与饱和曲线，数字和上面的模型共用同一份实现（`RiskModel`）；首页也能展开看总分口径。

## 上报组件

1.5.0 起内置一份上报组件事实表（`app/src/main/assets/carrier-telemetry.json`，4 条事实、14 个可清理包名）。只收包名、域名、IP、采集字段、触发条件和出处，说明文字自己写，不转载原文；运营商组件包名清单移植自 [TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner)（MIT）。数据范围与维护方式见 [docs/carrier-telemetry.md](docs/carrier-telemetry.md)。

1.6.0 起底部新增「上报」专栏：按组件汇总本机情况，命中的卡片里直接给出卸载 / 停用命令和恢复命令（ADB）、要屏蔽的域名 / IP，以及副作用提示。命令只供复制；系统设置里的卸载 / 停用入口仍由用户自己点。

1.7.0 起新增底部「清理」页：用 [Shizuku](https://github.com/RikkaApps/Shizuku) 以 shell 身份（UID 2000；Shizuku 以 Root 启动时为 UID 0）调用包管理服务，执行 `uninstall` / `disable-user` / `install-existing` / `enable`。卸载失败会自动回退到停用。只处理当前用户（用户 0），系统分区里的包还在，可恢复；每次卸载都在弹窗里确认。页面会记住自己卸载过的包，方便恢复。受 ROM 保护的组件（如 vivo 的 `com.vivo.devicereg`）在纯 shell 身份下会被拦截，页面会标出，需要 Root 或 Dhizuku。

没装 Shizuku 时，清理页会显示「安装内置 Shizuku」：明查的资产里带了一份原样未改的 Shizuku 管理器 v13.6.0 APK（2,571,773 字节，SHA256 `6e273ab0…b790f`），点按钮后走系统 PackageInstaller，系统仍会弹安装确认；装好后仍需打开 Shizuku，在无线调试里启动服务。Android 仍不允许明查替用户启动特权服务。

识别分两层：

- **包名命中**：已安装应用包名对上已知组件（三家的 14 个已知包名）。
- **APK 静态扫描**：只读打开安装包，在 `classes*.dex`、`resources.arsc`、文本资源里找已知域名、IP、代码包字符串；结果缓存在本机，按应用更新时间失效。后台分批进行，不阻塞应用清单。

详情页展示命中依据、上报地址、采集内容、条件、频率、传输、备注和出处；「上报」专栏按组件汇总，未命中也会标出。**未命中不能证明不存在**（`.so`、加密或混淆后的字符串扫不到）；命中也不表示已经上传。这套识别同样不联网。Shizuku 只提供 shell 身份，不会给明察增加网络能力。

## 截图

真实 Compose 渲染（Paparazzi + layoutlib，非手绘稿），示例数据为演示用：

| | |
|---|---|
| ![首页](dist/screenshots/01-首页.png) | ![应用清单](dist/screenshots/02-应用清单.png) |
| ![应用详情](dist/screenshots/03-应用详情.png) | ![权限总览](dist/screenshots/04-权限总览.png) |
| ![浅色主题](dist/screenshots/06-浅色首页.png) | ![分数拆解](dist/screenshots/07-算分过程.png) |
| ![上报组件](dist/screenshots/08-上报组件.png) | ![上报专栏](dist/screenshots/09-上报专栏.png) |
| ![清理页](dist/screenshots/10-清理页.png) | ![安装内置 Shizuku](dist/screenshots/11-安装Shizuku.png) |

真机验证截图：[1.5.0 事实卡](dist/screenshots/device-1.5.0-regservice.png) · [1.5.0 算分拆解](dist/screenshots/device-1.5.0-breakdown.png) · [1.6.0 上报专栏](dist/screenshots/device-1.6.0-reporting.png) · [1.6.0 处置说明](dist/screenshots/device-1.6.0-reporting-guide.png)

## 权限

业务权限三条：

- `QUERY_ALL_PACKAGES`：Android 11+ 列出全部已安装应用所必需
- `PACKAGE_USAGE_STATS`：特殊权限，需用户在系统设置里手动开启；开之前应用照常可用，只是"今日使用 / 流量"显示未授权
- `REQUEST_INSTALL_PACKAGES`：只用于安装内置的 Shizuku 管理器 v13.6.0；Android 会要求你允许明查安装应用，并再确认一次安装

另有 Shizuku SDK 带入的 `moe.shizuku.manager.permission.API_V23`，用来请求 Shizuku 授权；没有安装 Shizuku 时它不起作用。AndroidX 还会自动生成一条仅本应用使用的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`。

**没有** `INTERNET`，也没有存储、通讯录、定位等任何运行时权限。

## 隐私与安全

| 项目 | 做法 | 为什么 |
|---|---|---|
| 网络 | 清单里不申请 `INTERNET` | 不是"承诺不上传"，是系统层面没有这个能力，想传也传不出去 |
| 数据 | 本地 SQLite，按天存聚合值，保留 90 天，可一键清除 | 只记「某天某应用用了多久、收发多少字节」，不记事件、页面或内容；库在应用私有目录，不上传 |
| 导出 | 走系统分享（`ACTION_SEND`） | 发不发、发给谁，由用户点那一下决定 |
| 组件暴露 | 启动页 `exported="true"`；Shizuku provider 需要按 Shizuku 官方要求暴露，但受 `INTERACT_ACROSS_USERS_FULL` 保护 | 外部应用无法直接拉起详情页或权限页 |
| 清理 | 只执行清单内包名的固定操作，每次卸载弹窗确认；记录存本机 SharedPreferences | 命令参数只由内置清单生成，不接受外部包名；日志只显示在界面，不落盘 |
| 内置安装包 | 资产里只有一份原样 Shizuku v13.6.0 APK，单测锁体积和 SHA256；只用 PackageInstaller 安装它，不安装其他包 | 安装要用户允许并再确认；明查自身不能联网，不能替用户启动 Shizuku 服务 |
| 权限 | 三条业务权限 + Shizuku API 权限，都不是运行时敏感权限 | 不碰相机、麦克风、通讯录、位置 |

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
- release 启用 R8 混淆 + 资源压缩，单模块、无广告、无统计；第三方只有 Shizuku（API + 内置管理器 APK v13.6.0）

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
├── Carrier.kt        上报组件事实表、解析与匹配
├── CarrierScanner.kt APK 静态字符串扫描与本机缓存
├── CarrierScreen.kt  上报组件专栏与处置说明
├── Cleanup.kt        清理操作、固定命令与内置包常量
├── CleanupRepo.kt    包状态读取、卸载 / 恢复
├── CleanupRoute.kt   Shizuku 监听与清理页状态
├── CleanupScreen.kt  清理页（确认弹窗、日志、说明）
├── Privilege.kt      Shizuku 状态与包管理服务调用
├── ShizukuInstaller.kt 用 PackageInstaller 安装内置 Shizuku
├── ShizukuInstallReceiver.kt 接收系统安装状态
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

## 设计参考

界面按 Apple HIG 的八条原则（目的 / 自主 / 责任 / 熟悉 / 灵活 / 简洁 / 工艺 / 愉悦）做过一轮评审，
结论与检查清单见 [docs/design.md](docs/design.md)。这一轮据此改了两处：术语统一、触控目标补到 48dp。

## 技术栈

- Kotlin 2.0.21 / Jetpack Compose（Material 3）
- AGP 8.7.3 / Gradle 8.9 / JDK 17
- R8（release 混淆 + 资源压缩）
- SQLiteOpenHelper（历史存储，无第三方数据库/图表库）
- Shizuku API 13.1.5 + 内置管理器 APK 13.6.0（Apache-2.0，仅清理页使用）
- minSdk 26（Android 8.0）/ targetSdk 35
- 单模块，无网络库、无广告 SDK

## 许可证

[Apache License 2.0](LICENSE)，可商用、可修改、可再分发，需保留版权与许可声明。

第三方组件（AndroidX / Jetpack Compose / Kotlin / Shizuku 等）来源与版权见 [NOTICE](NOTICE)；TelemetryCleaner 的包名清单与包管理服务调用参考其 MIT 许可。

## 边界（说清楚，免得误会）

- 观察只读：不会替你撤销权限、不会强杀后台、不会伪造系统状态。清理是另一件事：只在「清理」页、经你确认、通过 Shizuku 执行卸载 / 停用 / 恢复。
- 流量数据来自 `NetworkStatsManager`，部分机型对无卡查询移动流量有限制，会静默跳过。
- 风险分是启发式排序，不是判决书：它只回答"先看谁"。
- 历史是系统统计的日聚合：换机、清除数据或重装都会丢失，不做云同步；个别 ROM 的日统计可能缺天，界面不会假装完整。
- 清理依赖 Shizuku：每次重启手机后要重新启动 Shizuku；Android 11 以下需要电脑用 ADB 启动。未装 Shizuku 时可以点清理页的按钮安装内置 v13.6.0，但仍要你允许安装、确认安装并手动启动服务；未启动时清理按钮置灰。是否能停用 / 卸载由机型和 ROM 决定；受保护组件纯 shell 身份会被拦截，需要 Root 或 Dhizuku。
- 「上报」页的命令仍需要电脑 ADB；「清理」页走 Shizuku，不需要电脑（Android 11+）。
- `QUERY_ALL_PACKAGES` 是 Google Play 的敏感权限，这个包适合侧载 / 自用，不适合直接上架；由于内置了 Shizuku APK，F-Droid 收录前还需要额外确认其分发政策。

## 已验证 / 未验证

**已验证（真机）**：Xiaomi M332BF / Android 17（API 37）上实际安装运行，走完首页、应用、详情、权限四个页面；验证了授权与撤销授权两种状态、14 天回填、切换时长/流量、历史重建，数字与系统 usage 事件对得上。1.5.0 在同机上验证了 RegService 包名命中、事实卡和风险拆分里的「上报组件 25」，454 个应用的 APK 内容扫描完成（约 5 分钟）；1.6.0 验证了底部「上报」专栏：本机 4 个组件命中（2 个包名命中、2 个只在 APK 内找到相关地址），卸载 / 停用命令、屏蔽地址和通用说明正常显示。

**已验证（构建）**：Gradle 构建、R8、APK 签名、清单只含三条业务权限（外加 Shizuku SDK 带入的 `API_V23`）且无 `INTERNET`、内置 Shizuku 包的体积 / SHA256 单测、截图测试、CI。1.7.0 的 Shizuku 清理页与内置安装引导构建、单测、截图回归已通过，真机卸载尚未验证（截至 2026-12-15，等 Shizuku 授权测试）。

**未验证**：其他厂商 ROM 的用量统计口径（华为 / OPPO / 三星的日桶行为可能不同）、Android 8–10 老设备、90 天长期滚动后的性能、其他机型上全量 APK 扫描的耗时与发热。

## 更新日志

| 时间 | 版本 | 变更 |
|---|---|---|
| 2026-12-15 | **1.7.0** | 新增底部「清理」页：用 Shizuku 免 Root 卸载 / 停用 / 恢复当前用户下的遥测组件（14 个包，清单来自 TelemetryCleaner）；内置 Shizuku 管理器 v13.6.0 安装包并引导用系统安装器安装；卸载失败回退停用；每次操作确认并显示命令、退出码和输出；新增 `REQUEST_INSTALL_PACKAGES` 与 `moe.shizuku.manager.permission.API_V23`（后者 SDK 带入） |
| 2026-12-14 | **1.6.0** | 新增底部「上报」专栏：按组件列出包名命中 / APK 内容命中和未命中；给出卸载 / 停用 / 恢复命令、屏蔽域名与 IP、注意事项；明察只读，不代执行 |
| 2026-12-14 | **1.5.0** | 新增上报组件识别：内置 4 条已公开出处的运营商 / 系统上报组件事实；包名命中与 APK 内域名 / IP / 代码包静态扫描；详情页展示采集字段与出处；风险分新增「上报组件 / 上报地址痕迹」一项 |
| 2026-12-11 | **1.4.0** | 浅色主题（跟随系统 / 深色 / 浅色可切）；详情页与首页可展开看风险分口径，算分收进唯一的 `RiskModel` |
| 2026-12-11 | **1.3.0** | 设计评审：统一「屏幕时间」术语；交互元素触控目标补到 48dp（视觉不变）；新增 [设计参考](docs/design.md) |
| 2026-12-10 | **1.2.0** | 风险评分重做：权限按类别归并再经饱和曲线压缩，重权限应用不再全部顶到 100；今日用量改为实时事件流计算；历史口径升级会自动清空重算 |
| 2026-12-10 | **1.1.3** | 修正历史统计口径：时长不再重复累加（此前一周会显示成 160 小时）；流量按天回填不再堆到第一天；升级时清空旧口径数据并自动重算 |
| 2026-12-10 | **1.1.2** | 关于页版本号改为从系统读取，不再写死（1.0.0–1.1.1 一直误显示 1.0.0） |
| 2026-12-10 | **1.1.1** | 未授权时的显示修正：需要「使用情况访问」的指标统一显示「需要授权」并给出开启入口，不再显示 0；应用数、风险评分等不受影响 |
| 2026-12-10 | **1.1.0** | 新增历史：本地 SQLite 按天记录每个应用的前台时长与流量，保留 90 天；首页近 7 天趋势、详情页近 14 天趋势；首次打开从系统回填 14 天；关于页可一键清除；统计不含明察自身 |
| 2026-12-10 | **1.0.1** | 更换发布签名证书（1.0.0 为临时密钥）；签名配置改为从 `~/.gradle/gradle.properties` 读取，代码中不再有默认口令；CI 会标注 debug 签名产物 |
| 2026-12-10 | **1.0.0** | 首个版本：应用清单、权限 / 特殊能力透视、隐私体检分、今日使用与流量、权限聚合视图、JSON 导出 |

---

同作者的其他项目：[发财猫视频 · Android IPTV 播放器](https://github.com/finebear-lang/iptv-player-android)
