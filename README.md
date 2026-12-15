# 明察 MingCha

[English](README.en.md) | 中文

[![Build APK](https://github.com/finebear-lang/mingcha/actions/workflows/build.yml/badge.svg)](https://github.com/finebear-lang/mingcha/actions/workflows/build.yml)
[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

明察是一个 Android 工具：看清每个应用要了哪些权限、有哪些特殊能力、今天用了多久、走了多少流量；对运营商和系统里已知的遥测组件，按需清理。

- **观察是只读的**：不撤销权限、不杀后台、不伪造系统状态。
- **清理要你确认**：只在「清理」页，通过 Shizuku 以 shell 身份执行，不用 Root；每次卸载都要在弹窗里确认。
- **没有 `INTERNET` 权限**：数据出不去，不是靠自觉。

**下载**：[最新版本](https://github.com/finebear-lang/mingcha/releases/latest) · 需要 Android 8.0 及以上

## 开始用

1. 安装 APK。
2. 想用时长和流量统计：按首页提示到系统设置打开「使用情况访问」。应用清单、权限和上报识别不需要它。
3. 要清理遥测：打开「清理」→ 没有 Shizuku 就点「安装内置 Shizuku」（系统还会确认一次安装）→ 打开 Shizuku，在开发者选项的「无线调试」里启动 → 回到明察请求授权。
4. 在「清理」里选组件点卸载。失败会自动再试停用；页面显示命令、退出码和结果，之后可以恢复。

Shizuku 服务每次重启手机后要重新启动。Android 11 及以上可以在手机上直接启动；Android 8–10 需要用电脑 ADB 启动。

## 功能

| 页面 | 内容 |
|---|---|
| 首页 | 隐私体检分（可展开看口径）、已安装应用数、高风险数、今日全机前台时长与流量、近 7 天趋势、风险最高的 5 个应用、被要得最多的权限 |
| 应用 | 搜索，按风险 / 今日使用 / 名称排序；每行显示风险等级和权限概要 |
| 应用详情 | 风险分及可展开的算分过程、今日前台时长与流量、近 14 天趋势（时长 / 流量可切）、APK 体积、特殊能力、权限清单、安装来源与时间、上报组件事实卡、跳转系统应用信息 |
| 权限 | 按权限汇总：多少应用拿走了它，点开看名单 |
| 上报 | 内置的运营商 / 系统上报组件在本机是否命中，区分包名命中和 APK 内地址命中；给出 ADB 命令、要屏蔽的地址和注意事项 |
| 清理 | TelemetryCleaner 的 14 个包在当前用户下的状态；安装或打开 Shizuku；卸载 / 停用 / 恢复；确认弹窗、命令、退出码和结果 |
| 关于 | 三条硬规矩、当前状态（含 APK 内容扫描进度）、外观（跟随系统 / 深色 / 浅色）、导出 JSON |

## 风险分

- 权限先按类别归并：同一类里取最重的一条，其余按 30% 计入。
- 特殊能力单独计入：无障碍 25、设备管理员 25、通知使用权 15、悬浮窗 12、使用情况访问 10、电池白名单 6。
- 已知上报组件：包名命中加 25；只在 APK 里扫到已知地址加 8。
- 系统应用整体 × 0.85。
- 原始分经饱和曲线压到 0–97：`100 × (1 − e^(−原始分 / 80))`。分级：≥60 高、30–59 中、<30 低。
- 隐私体检分 = `100 - 平均风险 × 1.1`，钳制在 15–97。

应用详情页可以展开看每一项得分；页面和算分共用 `RiskModel`，没有两套算法。

## 遥测识别与清理

内置一份上报组件事实表（`app/src/main/assets/carrier-telemetry.json`，4 条事实），以及 14 个可清理包名。只收包名、域名、IP、采集字段、触发条件和出处；说明文字自己写，不转载原文。运营商组件包名和验证状态移植自 [TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner)（MIT）。维护方式见 [docs/carrier-telemetry.md](docs/carrier-telemetry.md)。

识别分两层：

- **包名命中**：已安装应用包名对上已知组件（三家的 14 个已知包名）。
- **APK 静态扫描**：只读打开安装包，在 `classes*.dex`、`resources.arsc`、文本资源里找已知域名、IP、代码包字符串；结果缓存在本机，按应用更新时间失效，后台分批进行，不阻塞应用清单。

未命中不能证明不存在（`.so`、加密或混淆后的字符串扫不到）；命中也只说明本机存在这个组件或安装包里出现相关字符串，不代表已经上传。

「清理」页对这 14 个包执行固定操作：

- 主操作是 `uninstall --user 0 <包名>`；失败自动再试 `disable-user --user 0 <包名>`。
- 恢复用 `install-existing`（已按用户卸载）或 `enable`（已停用）。
- 只影响当前用户（用户 0），系统分区里的包还在；卸载会清掉当前用户里的组件数据。每次卸载先确认；Shizuku 未授权时按钮置灰，操作后显示命令、退出码和输出。
- 包名只能来自内置清单，不接受外部传入。页面会记住自己卸载过的包，避免个别 ROM 不返回包信息时丢掉恢复入口。
- 清单里受 ROM 保护的组件（vivo 的 `com.vivo.devicereg`）在纯 shell（UID 2000）下预计会被拦截，页面会标出；需要 Root（Shizuku 以 Root 启动）或 Dhizuku，Dhizuku 尚未接入。

### 为什么仍然要装 / 启动 Shizuku

明察已经内置 Shizuku 的客户端库，也内置了管理器 v13.6.0 安装包；但 Shizuku 的服务端必须以 shell 身份运行，Android 不允许普通 App 自己提权。所以第一次仍要你把 Shizuku 服务启动起来：Android 11 及以上用开发者选项的无线调试，Android 8–10 用电脑 ADB；有 Root 也可以让 Shizuku 以 Root 启动。安装内置 Shizuku 仍需你允许安装未知应用并在系统弹窗确认。启动后，明察通过 Shizuku 请求授权，再用包管理服务执行清单内的命令。

## 权限与隐私

业务权限三条：

- `QUERY_ALL_PACKAGES`：Android 11+ 列出全部已安装应用。
- `PACKAGE_USAGE_STATS`：使用情况访问，在系统设置里手动开启；没开也能用，只是今日时长和流量显示未授权。
- `REQUEST_INSTALL_PACKAGES`：只用于安装内置的 Shizuku 管理器 v13.6.0；系统会要求你允许明查安装应用并再确认一次。

Shizuku SDK 还带入 `moe.shizuku.manager.permission.API_V23`，用来请求 Shizuku 授权；没装 Shizuku 时不起作用。AndroidX 会自动生成一条仅本应用使用的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`。

**没有 `INTERNET`**，没有存储、通讯录、定位等运行时权限，也不请求 Root。

| 项目 | 做法 | 为什么 |
|---|---|---|
| 网络 | 清单里不申请 `INTERNET` | 系统层面就没有这个能力，想传也传不出去 |
| 数据 | 本地 SQLite 按天保存聚合值，保留 90 天，可一键清除 | 只记「某天某应用用了多久、收发多少字节」，不记事件、页面或内容 |
| 导出 | 走系统分享（`ACTION_SEND`） | 发不发、发给谁，由用户点那一下决定 |
| 清理 | 只执行清单内包名的固定操作，每次卸载确认；操作日志只显示在界面 | 命令参数只由内置清单生成，不接受外部包名 |
| 记住的包 | 自己卸载过的包名存在本机 SharedPreferences | 用来在个别 ROM 不返回包信息时仍能恢复 |
| 内置安装包 | 资产里只有一份原样 Shizuku v13.6.0 APK，单测锁体积和 SHA256；只用 PackageInstaller 安装它 | 安装要用户允许并再确认；明查不能替用户启动 Shizuku 服务 |
| 组件暴露 | 启动页 `exported="true"`；Shizuku provider 按官方要求暴露，受 `INTERACT_ACROSS_USERS_FULL` 保护 | 外部应用无法直接拉起详情页或权限页 |

## 截图

真实 Compose 渲染（Paparazzi + layoutlib，示例数据为演示用）：

| | |
|---|---|
| ![首页](dist/screenshots/01-home.png) | ![应用详情](dist/screenshots/03-detail.png) |
| ![上报专栏](dist/screenshots/09-reporting-tab.png) | ![清理页](dist/screenshots/10-cleanup.png) |
| ![安装内置 Shizuku](dist/screenshots/11-install-shizuku.png) | ![浅色首页](dist/screenshots/06-light-home.png) |

真机截图：[1.5.0 事实卡](dist/screenshots/device-1.5.0-regservice.png) · [1.5.0 算分拆解](dist/screenshots/device-1.5.0-breakdown.png) · [1.6.0 上报专栏](dist/screenshots/device-1.6.0-reporting.png) · [1.6.0 处置说明](dist/screenshots/device-1.6.0-reporting-guide.png)

## 构建

需要 JDK 17 和 Android SDK（compileSdk 35 / build-tools 35.0.0）：

```bash
# 1. 指向 Android SDK（或直接用 Android Studio 打开）
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

# 2. 构建
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk

# 3. 测试
./gradlew testDebugUnitTest
./gradlew verifyPaparazziDebug
```

签名密钥不入库：本地 `~/.gradle/gradle.properties` 配 `MINGCHA_STORE_FILE`、`MINGCHA_STORE_PASSWORD`、`MINGCHA_KEY_ALIAS`、`MINGCHA_KEY_PASSWORD`；没配时 release 退回 debug 签名，CI 会把这种产物改名成 `*-DEBUG-SIGNED.apk`。

- Kotlin 2.0.21 / AGP 8.7.3 / Gradle 8.9 / JDK 17
- minSdk 26（Android 8.0），targetSdk 35
- R8 混淆 + 资源压缩；单模块，无网络库、无广告、无统计
- 第三方只有 Shizuku（客户端库 13.1.5 + 内置管理器 APK 13.6.0，Apache-2.0）
- 测试用 Paparazzi（不进入 APK）

`recordPaparazziDebug` 会重录 `app/src/test/snapshots/images/`；`verifyPaparazziDebug` 与基准图比对。CI 每次 push / PR 构建 release APK，只要清单里出现 `INTERNET` 就失败。

## 项目结构

```
app/src/main/java/com/mingcha/app/
├── MainActivity.kt   应用骨架与导航
├── Repo.kt           数据层：权限、特殊能力、用量、流量
├── Models.kt         AppEntry / Snapshot 等数据模型
├── HomeScreen.kt     首页
├── AppsScreen.kt     应用清单
├── DetailScreen.kt   应用详情
├── PermsScreen.kt    权限总览
├── Carrier.kt        上报组件事实表、解析与匹配
├── CarrierScanner.kt APK 静态字符串扫描与本机缓存
├── CarrierScreen.kt  上报专栏与处置说明
├── Cleanup.kt        清理操作、固定命令与内置包常量
├── CleanupRepo.kt    包状态读取、卸载 / 恢复
├── CleanupRoute.kt   Shizuku 监听与清理页状态
├── CleanupScreen.kt  清理页（确认、日志、说明）
├── Privilege.kt      Shizuku 状态与包管理服务调用
├── ShizukuInstaller.kt 用 PackageInstaller 安装内置 Shizuku
├── ShizukuInstallReceiver.kt 接收系统安装状态
├── AboutScreen.kt    关于
├── Components.kt     评分环、风险标签、图标加载
├── Theme.kt          配色与字体
└── Util.kt           格式化
```

界面设计与检查清单见 [docs/design.md](docs/design.md)。

## 验证状态

**已在真机验证**：Xiaomi M332BF / Android 17（API 37）上实际运行首页、应用、详情、权限、上报；验证了使用情况授权的开启 / 撤销、14 天回填、时长 / 流量切换、历史重建，数字与系统 usage 事件对得上。1.5.0 验证了 RegService 包名命中、事实卡和算分里的「上报组件 25」；APK 内容扫描完成 454 个应用（约 5 分钟）。1.6.0 验证了上报专栏：4 个组件命中（2 个包名命中、2 个只在 APK 内容命中），命令、屏蔽地址和通用说明正常显示。

**已在构建验证**：Gradle 构建、R8、APK 签名、截图回归、单测；APK 权限为三条业务权限加 Shizuku API 权限，没有 `INTERNET`；内置 Shizuku 包的体积和 SHA256 有单测锁住。

**尚未验证**：1.7.0 的真机路径——内置 Shizuku 的安装，以及清理页在 Shizuku 授权后实际卸载 / 停用 / 恢复。当前通过的是构建、单测和截图回归。其他厂商 ROM 的用量统计口径、Android 8–10 设备、90 天滚动性能、其他机型上全量 APK 扫描的耗时也还没验证。

## 已知限制

- 风险分是启发式排序，不是判决书；它只回答「先看谁」。
- 流量来自 `NetworkStatsManager`；部分机型对无卡查询移动流量有限制，会静默跳过。
- 历史来自系统的日聚合；换机、清除数据或重装都会丢失，不做云同步；个别 ROM 会缺天，界面不会假装完整。
- 清理依赖 Shizuku：服务每次重启手机后要重新启动；Android 8–10 启动服务需要电脑 ADB。受 ROM 保护的组件需要 Root 或 Dhizuku，Dhizuku 暂未接入。卸载 / 停用是否成功由机型和 ROM 决定。
- 「上报」页的 ADB 命令需要电脑；「清理」页走 Shizuku，Android 11+ 不需要电脑。
- `QUERY_ALL_PACKAGES` 和 `REQUEST_INSTALL_PACKAGES` 都是 Google Play 的敏感权限。这个包适合侧载 / 自用，不适合直接上架；内置 Shizuku APK 也让 F-Droid 收录需要额外确认分发政策。

## 更新日志

| 时间 | 版本 | 变更 |
|---|---|---|
| 2026-12-15 | **1.7.0** | 新增「清理」页：用 Shizuku 免 Root 卸载 / 停用 / 恢复当前用户下的遥测组件（14 个包，清单来自 TelemetryCleaner）；内置 Shizuku 管理器 v13.6.0，可引导系统安装；卸载失败回退停用；每次操作确认并显示命令、退出码和输出；新增 `REQUEST_INSTALL_PACKAGES` 权限 |
| 2026-12-14 | **1.6.0** | 新增「上报」专栏：按组件汇总包名命中 / APK 内容命中和未命中；给出卸载 / 停用 / 恢复命令、屏蔽地址和注意事项 |
| 2026-12-14 | **1.5.0** | 新增上报组件识别：4 条公开出处的运营商 / 系统上报组件；包名匹配与 APK 内域名 / IP / 代码包静态扫描；详情事实卡；风险分新增上报组件一项 |
| 2026-12-11 | **1.4.0** | 浅色主题；首页和详情可展开看风险分口径；算分统一到 `RiskModel` |
| 2026-12-11 | **1.3.0** | 设计评审：统一术语；交互元素触控目标补到 48dp |
| 2026-12-10 | **1.2.0** | 风险评分重做：权限按类别归并再压缩；今日用量改为实时事件流；历史口径升级会清空重算 |
| 2026-12-10 | **1.1.3** | 修正历史统计：时长不再重复累加，流量按天回填不再堆到第一天 |
| 2026-12-10 | **1.1.2** | 关于页版本号改为从系统读取 |
| 2026-12-10 | **1.1.1** | 未授权时统一显示「需要授权」并给开启入口，不再显示 0 |
| 2026-12-10 | **1.1.0** | 新增历史：本地 SQLite 按天记录每个应用的前台时长与流量，保留 90 天；首页 7 天、详情 14 天趋势；首次打开回填 14 天 |
| 2026-12-10 | **1.0.1** | 更换发布签名证书；签名配置改为从 `~/.gradle/gradle.properties` 读取；CI 标注 debug 签名产物 |
| 2026-12-10 | **1.0.0** | 首个版本：应用清单、权限与特殊能力、隐私体检分、今日使用与流量、权限汇总、JSON 导出 |

## 许可证

[Apache License 2.0](LICENSE)，可商用、可修改、可再分发，需保留版权与许可声明。

第三方组件（AndroidX / Jetpack Compose / Kotlin / Shizuku 等）见 [NOTICE](NOTICE)；TelemetryCleaner 的包名清单和包管理服务调用参考使用其 MIT 许可。

---

同作者的其他项目：[发财猫视频 · Android IPTV 播放器](https://github.com/finebear-lang/iptv-player-android)
