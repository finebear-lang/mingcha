# 上报组件数据说明

明察从 1.5.0 起内置一份上报组件事实表：`app/src/main/assets/carrier-telemetry.json`。
它只回答「这台手机上有没有已知的运营商 / 系统上报组件，以及公开资料记录了什么」，
不替用户判断该不该卸载，也不发布任何额外数据。

## 收录范围

目前 4 条：

| 组件 | 厂商 | 包名 | 主要上报地址 | 出处 |
|---|---|---|---|---|
| RegService（终端管理） | 中国移动 | `com.miui.dmregservice`、`com.coloros.regservice` | `fxltsbl.com`（含子域）、`117.134.71.39` 等 | 不翻车，2026-11-19 / 2026-11-16 |
| CTAutoRegist（电信自注册） | 中国电信 | `com.oppo.ctautoregist` | `zzhc.vnet.cn`、`typdm.tydevice.com` | 不翻车，2026-11-16 / 2026-11-19 |
| SystemHelper（联通设备管理） | 中国联通 | `com.mobiletools.systemhelper` | `dm.wo.com.cn:18080`（明文 HTTP） | 不翻车，2026-11-19 / 2026-11-16 |
| 系统安全组件（反诈） | 小米 | 公开资料未给出包名 | `fraud-detection.engine.miui.com`、`flash.sec.miui.com` | 不翻车，2026-11-19 |

每条包含：包名、代码包、域名、IP、采集字段、触发条件、频率、传输方式、远程控制、
备注和出处。**只收事实性字段**（包名、域名、IP、字段名等）；说明文字由明察自行撰写，
不转载来源文章。

原文地址：

- https://bufanche.com/guides/cmcc-regservice/
- https://bufanche.com/guides/oppo-coloros16-system/
- https://bufanche.com/guides/unicom-systemhelper/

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

## 固定前提没变

- 仍然没有 `INTERNET` 权限，扫描结果、缓存、导出的 JSON 都只在本机。
- 不自动打开浏览器、不访问出处链接；出处只作为文本展示。
- 不提供一键停用 / 卸载，要操作按系统应用信息页的入口自己决定。

## 维护

```bash
# 改完数据文件后
cd /var/lib/dsh/001/mingcha
./gradlew testDebugUnitTest       # CarrierDataTest 会校验格式、出处和关键事实
./gradlew recordPaparazziDebug    # 截图回归
```

1. 增删条目后把顶层 `version` 加一，让本机扫描缓存失效。
2. 更新顶层 `updated`（北京时间日期）。
3. IP 会变：可重新解析后更新 `ips`，并在对应条目 `notes` 里写清解析日期。
4. 新条目必须有公开出处；拿不到出处的传闻不进数据文件。
5. 加新条目时只写事实，不写「这是间谍软件」这类结论。
6. 需要新 UI 文案或新字段时同步更新 `Carrier.kt` 的解析和本说明。
