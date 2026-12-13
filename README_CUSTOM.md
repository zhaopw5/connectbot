# ConnectBot 定制版（防掉线 + 双因子密钥自动填写）

本目录是 [ConnectBot](https://github.com/connectbot/connectbot)（Android 开源 SSH 客户端）
的本地定制版源码，基于上游 `main` 分支 **v1.12.0**（commit `ea4ca76`）修改。

两个新增功能：

1. **防掉线**：SSH 层每 15 秒发送保活心跳；断线后自动重连，并且重连间隔按 2s → 4s → 8s …
   递增（上限 30 秒）。参考了本机 `Android APP SSHproxy`（SSH-D Proxy）的做法：
   JSch `setServerAliveInterval(15000)` + `setServerAliveCountMax(3)` + 智能重连。
   另外会话期间持有 `PARTIAL_WAKE_LOCK`，锁屏后 CPU 不会休眠、心跳照常发送；设置页提供
   「允许后台运行」入口，可把 ConnectBot 加入 Android 电池优化白名单。
2. **双因子（TOTP）密钥只输一次**：在主机设置里粘贴一次 Base32 密钥（或 `otpauth://` 链接），
   之后登录遇到 `Verification code:` / `OTP` / `Passcode` / `your 2nd factor(...)` 等提示时
   自动填写 6 位验证码，不需要每次手输。密钥用 Android Keystore 加密保存，与保存的密码同一套
   机制，不会进入 JSON 导出/数据库备份。
   用跳板机（ProxyJump）时，跳板机自己的密码和验证码也会自动填写，例如
   `手机 → lxplus（密码+2FA 自动填）→ sysu01`。

## 目录

```
connectbot-custom/                         # 本项目（ConnectBot 源码 + 本地修改）
├─ app/                          # Android 应用
├─ build-logic/                  # 构建插件；已改为可离线使用 gradle/mosh-cache
├─ gradle/mosh-cache/            # 预置的 mosh 二进制（本机网络访问 GitHub 不稳定）
├─ signing/connectbot-custom.keystore   # 自用签名证书（口令 connectbot123）
├─ dist/                         # 构建产出的 APK
├─ build.ps1                     # 一键构建 debug + release
├─ install.ps1                   # 通过 adb 安装到手机
└─ README_CUSTOM.md              # 本文件
```

## 改动清单（相对上游）

| 文件 | 改动 |
| --- | --- |
| `app/.../util/TotpGenerator.kt`（新增） | RFC 6238 TOTP 生成、Base32 解析、`otpauth://` 解析、验证码提示识别 |
| `app/.../util/SecurePasswordStorage.kt` | 增加按主机 ID 加密保存/读取/删除 TOTP 密钥 |
| `app/.../transport/SSH.kt` | 连接配置加入 `keepAliveIntervalMs = 15s`；keyboard-interactive 自动回答验证码（跳板机认证同样生效，按主机分别缓存密钥）；认证重试时等下一个 30 秒窗口，避免复用被拒的验证码 |
| `app/.../service/DisconnectPolicy.kt` | IO 错误/网络丢失时按设置自动重连（不再只依赖主机级「保持连接」） |
| `app/.../service/TerminalManager.kt` | 重连指数退避、连接成功后重置计数 |
| `app/.../service/TerminalBridge.kt` | 接入自动重连设置、连接成功回调重置退避 |
| `app/.../ui/screens/hosteditor/*` | 主机编辑页新增「双因子认证（TOTP）」区：密钥输入、当前验证码预览、删除密钥 |
| `app/.../ui/screens/settings/*` | 设置页新增「SSH 保活心跳」「断线自动重连」开关 |
| `app/src/main/res/values*/strings.xml` | 中英文案 |
| `build-logic/.../PrepareMoshArtifacts.kt` | 支持 `gradle/mosh-cache` 离线缓存，避免构建依赖 GitHub 直连 |

## 构建

本机工具链（已装好）：- JDK 21：`C:\Android\jdk`（Gradle 启动用）
- JDK 17：`C:\Android\jdk17`（build-logic 要求，已在 `~/.gradle/gradle.properties` 注册）
- Android SDK：`C:\Android\sdk`（platform android-37.1、build-tools 37.0.0、NDK 28.2）

```powershell
cd C:\Users\zpw\Desktop\myApps\connectbot-custom
.\build.ps1          # 构建 debug + 签名 release，复制到 dist\
```

只构建 debug：

```powershell
$env:JAVA_HOME="C:\Android\jdk"; $env:ANDROID_HOME="C:\Android\sdk"
.\gradlew.bat :app:assembleOssDebug
```

产物：

- `dist\ConnectBot-Custom-v1.12.0-oss-release.apk`（包名 `org.connectbot`，已签名）
- `dist\ConnectBot-Custom-v1.12.0-oss-debug.apk`（包名 `org.connectbot.debug`）

版本号显示为 `1.12.0-custom.<本地提交数>`（例如 `1.12.0-custom.4`），和官方版一眼能区分。
App 内查看：主机列表菜单 → 帮助（Help）→ 页面底部 “Version …”。

## 安装

```powershell
.\install.ps1        # 需要手机开 USB 调试并已授权
```

或者把 `dist\*.apk` 传到手机点击安装。

> **注意**：release APK 的包名与 Google Play 版相同，但签名不同。安装前需要先卸载
> Play 版（卸载会清空 ConnectBot 里的主机列表；建议先在旧版里「导出主机」）。
> debug APK 包名不同，可与 Play 版共存，但两者数据互不相通。

## 使用

1. 打开 ConnectBot，新建/编辑主机，展开「高级选项」。
2. 填好用户名、主机名、端口；需要密码登录的，在「密码」里填一次（用于自动登录）。
3. 在「双因子认证（TOTP）」里粘贴服务器给的 **Base32 密钥**。
   这个密钥通常来自服务器 2FA 绑定页面/二维码；如果你手上有 `otpauth://totp/...?secret=...`
   链接，直接整条粘贴即可。输入框下方会实时显示当前验证码，可和手机验证器核对。
4. 保存后连接：密码自动填，验证码自动填，登录全自动。
5. 设置页（齿轮 → 连接相关）可开关：
   - **SSH 保活心跳**（默认开，15 秒一次）
   - **断线自动重连**（默认开，2/4/8…30 秒退避）
   - **锁屏时保持连接**（默认开，会话期间持有 CPU 唤醒锁，更耗电但锁屏不掉线）
   - **允许后台运行**：点一下把 ConnectBot 加进系统电池优化白名单（Android 的 Doze 会在
     长时间锁屏后暂停后台网络，白名单是唯一彻底绕开它的办法）

## 语言开关

沿用 ConnectBot 自带的多语言机制（设置 → 语言，`AppCompatDelegate.setApplicationLocales`）。
新增文案在：

- 英文（默认）：`app/src/main/res/values/strings.xml`
- 简体中文：`app/src/main/res/values-b+zh+Hans/strings.xml`

新增一门语言 = 复制一份 `values-<语言>/strings.xml` 并翻译；业务代码不用改。
缺翻译时 Android 自动回退到 `values/strings.xml`。

## 验证情况

- `TotpGeneratorTest`：8 个用例，包含 RFC 6238 官方测试向量、Base32 容错、`otpauth://` 解析、
  验证码提示识别（中英文），全部通过。
- `DisconnectPolicyTest`：覆盖「IO/网络断线自动重连」「远端 EOF/Auth 失败不重连」
  「快速断开优先」等场景，全部通过。
- `:app:assembleOssDebug` 与 `:app:assembleOssRelease`（R8 + 签名）构建通过；APK 用
  `apksigner` 校验签名通过。
- 未做真机登录联调：本机没有可用的 Android 设备/模拟器。Robolectric 全量测试在本机受
  Android SQLite 原生库与缺少 `sh` 的限制，大量用例在测试初始化阶段就失败（与本次改动无关），
  因此只以定向单测 + 构建作为验证。

## 已知限制

- 只在 JVM 单元测试与构建层面验证，未在真机/模拟器上跑过完整登录流程（本机没有可用设备）。
- TOTP 按 6 位/30 秒/G1（HMAC-SHA1）生成，覆盖绝大多数 SSH 双因子部署；若服务器要求
  8 位或 SHA-256，需要再扩展（`TotpGenerator` 已预留 digits/algorithm 参数）。
- 密码和验证码「拼在同一个输入框」的服务器（少数）不会自动拆分，仍会弹窗让你手输。
- 手机深度休眠时 Android 可能暂停进程网络，心跳无法发送；此时断线后会自动重连。

