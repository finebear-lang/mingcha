# 上报组件数据说明

明察从 1.5.0 起内置一份上报组件事实表：`app/src/main/assets/carrier-telemetry.json`。
1.6.0 起底部「上报」专栏按组件汇总本机命中情况，并把公开资料里的处置办法放在同一页。
1.7.0 起底部「清理」页按同一份文件里的 14 个包名清单，经用户确认后用 Shizuku 执行卸载 / 停用 / 恢复。
它回答「这台手机有没有已知的运营商 / 系统上报组件，公开资料记录了什么、通常怎么处理」，
并让用户自己决定是否在当前用户下清理；明察不发布任何额外数据。

## 收录范围

目前 4 条：

| 组件 | 厂商 | 包名 | 主要上报地址 | 出处 |
|---|---|---|---|---|
| RegService（终端管理） | 中国移动 | `com.miui.dmregservice`、`com.coloros.regservice`、`com.vivo.devicereg`、`com.huawei.regservice`、`com.hihonor.regservice`、`com.meizu.regservice` | `fxltsbl.com`（含子域）、`117.134.71.39` 等 | 不翻车，2026-11-19 / 2026-11-16；包名另见 TelemetryCleaner |
| CTAutoRegist（电信自注册） | 中国电信 | `com.oppo.ctautoregist`、`com.xiaomi.registration`、`com.huawei.android.UEInfoCheck`、`com.huawei.android.AutoRegSms`、`com.hihonor.android.UEInfoCheck`、`com.hihonor.android.AutoRegSms`、`cn.nubia.register` | `zzhc.vnet.cn`、`typdm.tydevice.com` | 不翻车，2026-11-16 / 2026-11-19；包名另见 TelemetryCleaner |
| SystemHelper（联通设备管理） | 中国联通 | `com.mobiletools.systemhelper` | `dm.wo.com.cn:18080`（明文 HTTP） | 不翻车，2026-11-19 / 2026-11-16 |
| 系统安全组件（反诈） | 小米 | 公开资料未给出包名 | `fraud-detection.engine.miui.com`、`flash.sec.miui.com` | 不翻车，2026-11-19 |

每条包含：包名、代码包、域名、IP、采集字段、触发条件、频率、传输方式、远程控制、
备注、出处，以及可选的卸载 / 停用条目（`removals`）和注意事项（`removalNotes`）。
**只收事实性字段**（包名、域名、IP、字段名等）；说明文字由明察自行撰写，不转载来源文章。

## 清理清单（1.7.0）

顶层 `cleanup` 数组列出 14 个可在当前用户下清理的包，每条包含 `package`、`vendor`、`carrier`、`name`、
`verified`、`elevated`、`note`。清单移植自 TelemetryCleaner README 的内置组件清单（MIT），只取包名和它标注的
验证状态；`elevated` 标出纯 shell（UID 2000）会被拦截的组件（目前是 vivo 的 `com.vivo.devicereg`）。
数据测试会检查：14 个包不重复，且正好等于 `entries[*].packages` 的并集，避免「上报」与「清理」两套名单漂移。

每条事实的 `sources` 里也补了 TelemetryCleaner 的出处；`licenseNote` 写明移植来源。

原文地址：

- https://bufanche.com/guides/cmcc-regservice/
- https://bufanche.com/guides/oppo-coloros16-system/
- https://bufanche.com/guides/unicom-systemhelper/
- https://github.com/Eynnzerr/TelemetryCleaner （MIT，包名清单与验证状态）

## 两种识别方式

1. **包名命中**：直接对比已安装应用包名和 `packages`。确定、便宜。
2. **APK 静态扫描**：打开安装包（只读，不执行），在 `classes*.dex`、`resources.arsc`、
   `.xml` / `.json` / `.js` / `.txt` 里找已知域名、IP、代码包字符串。
   大小写不敏感，支持 UTF-8 / UTF-16LE；结果缓存到应用私有目录，按应用的
   `lastUpdateTime` 失效，卸载或升级后自动重扫。

扫描是后台分批进行的（每批 16 个应用），不会阻塞应用清单和风险评分的首次显示。
`About` 页显示「APK 内容扫描：待扫描 N / 已完成」。

**扫不到的情况**：`.so` 原生库、被加密 / 混淆拆分的字符串、网络下载后拼接的地址。
所以「没有命中」不能证明组件不存在；命中也只说明字符串存在，不代表已经上传。

## 风险分

`RiskModel` 里新增一项，和权限、特殊能力一样进入拆解和饱和曲线：

| 情形 | 分数 |
|---|---|
| 包名命中已知组件 | 25 |
| 只在 APK 里扫到已知地址 | 8 |

系统应用仍按 ×0.85 计算。详情页「这笔分怎么算的」会显示「上报组件」或「上报地址痕迹」这一项。
标记只是给「先看谁」加一个维度，不是判决书。

## 处置办法：上报展示，清理页执行

「上报」专栏仍把公开资料里的处理方式放在组件卡片里：

- `removals` 每条包含 `label`（适用机型）、`command`（要执行的 ADB 命令）、`restore`（恢复命令）。
- `removalNotes` 写副作用和限制（APN / VoLTE、双卡、恢复出厂后会回来等）。
- 只在 APK 内扫到地址、没有命中包名时，不显示命令，只提示先看应用详情；字符串命中不能直接断定是哪个组件。
- 系统设置里的卸载 / 停用入口仍由用户自己点；「上报」页的命令只供复制。

资料里明确记录过的做法（小米按当前用户卸载、OPPO / 一加停用、联通按当前用户卸载）直接采用；
没有实测的做法（电信 CTAutoRegist）标成「可试」，不包装成保证。屏蔽地址直接用该组件的
`domains` / `ips`，由用户在路由器或 DNS 上配置。

「清理」页（1.7.0）对 `cleanup` 清单里的 14 个包执行固定操作，权限来自 Shizuku：

- `uninstall --user 0 <包名>` 是主操作；失败时自动再试 `disable-user --user 0 <包名>`。
- 恢复按状态选择 `install-existing --user 0 --wait <包名>`（已按用户卸载）或 `enable --user 0 <包名>`（已停用）。
- 只影响当前用户（用户 0），系统分区里的包还在；卸载会清掉当前用户里的组件数据。
- 每个卸载先在弹窗里确认；Shizuku 未连接或未授权时按钮置灰。操作后显示命令、退出码、输出和当前状态。
- 没装 Shizuku 时，页面会提供「安装内置 Shizuku」按钮：资产里带的是原样 v13.6.0 APK（体积和 SHA256 由单测锁定），安装走系统 PackageInstaller，仍要用户允许并确认；启动服务那一步仍要用户自己打开 Shizuku 完成。
- 包名只能来自内置清单，命令由 `Cleanup.command` 统一生成，不接受外部传入的包名。
- 页面记录自己成功卸载过的包，避免个别 ROM 在按用户卸载后不再返回包信息时丢失「恢复」入口。

## 固定前提

- 仍然没有 `INTERNET` 权限，扫描结果、缓存、导出的 JSON 都只在本机；Shizuku 只提供 shell 身份。
- 不自动打开浏览器、不访问出处链接；只有用户点「安装 / 打开 Shizuku」时才会跳到已安装的 Shizuku 或下载页。
- 不在后台偷偷卸载：所有卸载 / 停用都需要用户确认，页面和日志显示实际命令与结果。
- 观察部分只读，不撤销权限、不杀后台、不改 DNS；清理只处理内置清单里的组件。

## 维护

```bash
# 改完数据文件后
cd /var/lib/dsh/001/mingcha
./gradlew testDebugUnitTest       # CarrierDataTest 会校验格式、出处和关键事实
./gradlew recordPaparazziDebug    # 截图回归
```

1. 增删条目，或改动 `packages` / `codePackages` / `domains` / `ips` 这些扫描字段后，把顶层 `version` 加一，让本机扫描缓存失效；同步改 `cleanup`（测试要求两边包名并集一致）；只改处置命令或说明文字不必让所有应用重扫。
2. 更新顶层 `updated`（北京时间日期）。
3. IP 会变：可重新解析后更新 `ips`，并在对应条目 `notes` 里写清解析日期。
4. 新条目必须有公开出处；拿不到出处的传闻不进数据文件。
5. 加新条目时只写事实，不写「这是间谍软件」这类结论。
6. 新增 `removals` 时命令必须包含数据里的包名，并且给出 `restore`；没有命令的组件用 `removalNotes` 说明原因。测试会检查这些字段。
7. 需要新 UI 文案或新字段时同步更新 `Carrier.kt` 的解析和本说明。
