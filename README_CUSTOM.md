# ConnectBot 定制版（双因子验证码自动填写）

本目录是 [ConnectBot](https://github.com/connectbot/connectbot)（Android 开源 SSH 客户端）
的本地定制版源码，基于上游 **v1.12.0**（commit `ea4ca76`）。

**只加了一个功能**：SSH 双因子（TOTP）验证码自动填写，包含用跳板机（ProxyJump）时的
跳板机 2FA。其余行为与上游完全一致——没有改保活、自动重连、唤醒锁、电池优化等逻辑。

## 功能

- 主机设置里粘贴一次 Base32 密钥（或整条 `otpauth://totp/...?secret=...` 链接），
  之后登录自动填 6 位验证码，不用每次手输；
- 密钥用 Android Keystore 加密，按主机隔离保存，不进 JSON 导出、不进数据库备份；
- 识别 `Verification code:` / `One-time password` / `OTP` / `passcode` / `your 2nd factor(...)`
  等提示（含自定义 PAM 文案）；被服务器拒绝时等下一个 30 秒窗口再发新码，避免复用；
- 跳板机（ProxyJump）认证时，跳板机自己的密码和 2FA 也会自动填写，
  例如 `手机 → lxplus（密码 + 2FA 自动填）→ sysu01`。

## 目录

```
connectbot-custom/                     # 本项目（ConnectBot 源码 + 本地修改）
├─ app/                                # Android 应用
├─ build-logic/                        # 构建插件；支持 gradle/mosh-cache 离线 mosh 二进制
├─ gradle/mosh-cache/                  # 预置的 mosh 二进制（本机访问 GitHub 不稳定）
├─ signing/connectbot-custom.keystore  # 自用签名证书（口令 connectbot123）
├─ dist/                               # 构建产出的 APK
├─ build.ps1                           # 一键构建 debug + release
├─ install.ps1                         # 通过 adb 安装到手机
└─ README_CUSTOM.md                    # 本文件
```

## 改动清单（相对上游 v1.12.0）

| 文件 | 改动 |
| --- | --- |
| `app/.../util/TotpGenerator.kt`（新增） | RFC 6238 TOTP 生成、Base32 解析、`otpauth://` 解析、验证码提示识别 |
| `app/.../util/TotpGeneratorTest.kt`（新增） | RFC 官方测试向量、Base32 容错、提示识别单测 |
| `app/.../util/SecurePasswordStorage.kt` | 增加按主机 ID 加密保存/读取/删除 TOTP 密钥 |
| `app/.../transport/SSH.kt` | keyboard-interactive 自动回答验证码（主连接与跳板机认证各一份，按主机缓存密钥）；认证重试时等下一个 30 秒窗口 |
| `app/.../ui/screens/hosteditor/*` | 主机编辑页「高级选项」新增「双因子认证（TOTP）」：密钥输入、当前验证码预览、删除密钥 |
| `app/src/main/res/values*/strings.xml` | 中英文案（其余语言回退英文） |
| `app/build.gradle.kts` | 版本号显示为 `1.12.0-custom.<提交数>`，便于区分官方版 |
| `build-logic/.../PrepareMoshArtifacts.kt` | 支持 `gradle/mosh-cache` 离线缓存，避免构建依赖 GitHub 直连 |

## 构建

本机工具链（已装好）：

- JDK 21：`C:\Android\jdk`（Gradle 启动用）
- JDK 17：`C:\Android\jdk17`（build-logic 要求，已在 `~/.gradle/gradle.properties` 注册）
- Android SDK：`C:\Android\sdk`（platform android-37.1、build-tools 37.0.0、NDK 28.2）

```powershell
cd C:\Users\zpw\Desktop\myApps\connectbot-custom
.\build.ps1          # 构建 debug + 签名 release，复制到 dist\
```

产物：

- `dist\ConnectBot-Custom-v1.12.0-oss-release.apk`（包名 `org.connectbot`，已签名）
- `dist\ConnectBot-Custom-v1.12.0-oss-debug.apk`（包名 `org.connectbot.debug`）

版本号显示为 `1.12.0-custom.<本地提交数>`。App 内查看：主机列表菜单 → 帮助（Help）→
页面底部 “Version …”。

## 安装

```powershell
.\install.ps1        # 需要手机开 USB 调试并已授权
```

或者把 `dist\*.apk` 传到手机点击安装。

> **注意**：release 包名与 Google Play 版相同但签名不同。安装前需要先卸载 Play 版
> （卸载会清空主机列表；建议先在旧版里导出主机）。debug 包名不同，可与 Play 版共存，
> 但两者数据互不相通。

## 使用

1. 打开 ConnectBot，新建/编辑主机，展开「高级选项」。
2. 填好用户名、主机名、端口；需要密码登录的，在「密码」里填一次（用于自动登录）。
3. 在「双因子认证（TOTP）」里粘贴服务器给的 **Base32 密钥**，或整条 `otpauth://` 链接。
   输入框下方会实时显示当前验证码，可和手机验证器（如 Aegis）核对。
4. 保存后连接：密码自动填，验证码自动填，登录全自动。
5. 用跳板机：在目标主机的「跳板机（ProxyJump）」里选 lxplus；lxplus 主机本身要配好
   密码 + 2FA 密钥。目标机需要手机自己的公钥（跳板只转发 TCP，认证仍是端到端的）。

## 语言开关

沿用 ConnectBot 自带机制：设置 → 语言（`AppCompatDelegate.setApplicationLocales`）。
新增文案在：

- 英文（默认）：`app/src/main/res/values/strings.xml`
- 简体中文：`app/src/main/res/values-b+zh+Hans/strings.xml`

新增一门语言 = 复制一份 `values-<语言>/strings.xml` 并翻译；业务代码不用改。

## 验证情况

- `TotpGeneratorTest`：RFC 6238 官方测试向量、Base32 容错、`otpauth://` 解析、
  中英文及自定义提示识别，全部通过。
- `:app:assembleOssDebug` 与 `:app:assembleOssRelease`（R8 + 签名）构建通过，
  `apksigner` 校验签名通过。
- 未做真机登录联调：本机没有可用的 Android 设备/模拟器。Robolectric 全量测试在本机受
  Android SQLite 原生库与缺少 `sh` 的限制，多数用例在初始化阶段失败（与本次改动无关）。

## 已知限制

- TOTP 按 6 位/30 秒/HMAC-SHA1 生成，覆盖绝大多数 SSH 双因子部署；若服务器要求 8 位或
  SHA-256，需要再扩展（`TotpGenerator` 已预留 digits/algorithm 参数）。
- 少数把「密码+验证码」塞进同一个输入框的服务器无法自动拆分，仍会弹窗手输。
- 未加入保活/自动重连，锁屏久了仍可能被 Android 省电机制断开——这是上游原有行为。
