> ## 个人定制分支 / Personal fork
>
> 这个 fork 基于上游 **v1.12.0**（`ea4ca76`），在官方代码之上只加了移动端日常使用需要的改动：
>
> | 改动 | 作用 |
> | --- | --- |
> | 双因子验证码自动填写（TOTP） | 在主机设置里粘贴一次 Base32 密钥（或 `otpauth://` 链接），登录时遇到 `Verification code:` / `OTP` / `your 2nd factor(...)` 等提示自动填 6 位码；密钥用 Android Keystore 加密、按主机保存，不进导出 |
> | SSH 保活心跳 | 空闲时每 15 秒发送 `SSH_MSG_IGNORE`，避免会话被 NAT / 移动网络 / 防火墙判为空闲断开 |
> | 断线自动重连 | IO 错误、网络丢失后静默重连，间隔按 2s→4s→8s… 退避（上限 30s）；认证失败和正常退出不重连 |
> | 锁屏保持连接 | 会话期间持有 `PARTIAL_WAKE_LOCK`，锁屏后 CPU 不休眠、心跳照发；设置页提供「允许后台运行」直达电池优化白名单 |
> | 跳板机 2FA | 用 lxplus 做 ProxyJump 跳板时，跳板机自己的密码和 2FA 也会自动填写 |
> | 定制版本号 | 显示为 `1.12.0-custom.<提交数>`，便于区分官方版 |
> | 构建脚本 | `build.ps1` / `install.ps1`，以及 `gradle/mosh-cache` 离线 mosh 二进制，避免构建依赖 GitHub 直连 |
>
> 中文说明、构建步骤、安装和已知限制见 **[README_CUSTOM.md](README_CUSTOM.md)**。
> 除上述改动外，其余文件与上游保持一致；改动明细看 `git log ea4ca76..main`。
>
> ### Personal fork changes (English)
>
> - **TOTP 2FA auto-fill**: store the Base32 secret (or an `otpauth://` URI) once per host,
>   encrypted with the Android Keystore; codes are answered automatically for
>   keyboard-interactive prompts such as `Verification code:`, `OTP`, `passcode`, or custom
>   wordings like `your 2nd factor(...)`.
> - **SSH keepalive**: `SSH_MSG_IGNORE` heartbeat every 15 s so idle sessions are not dropped
>   by NAT, mobile carriers, or firewalls.
> - **Automatic reconnect** with exponential backoff (2 s → 30 s) for IO/network drops;
>   never retries authentication failures or clean logouts.
> - **Screen-off survival**: a partial wake lock during active sessions plus a settings
>   shortcut to the battery-optimization allowlist.
> - **ProxyJump with 2FA**: the jump host's own password and one-time code are filled
>   automatically as well.
> - Custom version name `1.12.0-custom.<commit count>` and local build/install scripts.
>
> See **[README_CUSTOM.md](README_CUSTOM.md)** for details (Chinese).

[![Build Status](https://github.com/connectbot/connectbot/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/connectbot/connectbot/actions/workflows/ci.yml)

# ConnectBot

ConnectBot is a [Secure Shell](https://en.wikipedia.org/wiki/Secure_Shell)
client for Android that lets you connect to remote servers over a
cryptographically secure link.

### Post-quantum support

ConnectBot supports hybrid ML-KEM-768/X25519 or SNTRUP761/X25519 key exchange.
Version 1.12 adds ML-DSA-44/Ed25519 host and client authentication keys on
compatible devices and servers.  Open **Connection info** to check the
negotiated key exchange and server host key separately. [Learn about
post-quantum SSH](https://connectbot.org/guides/post-quantum-ssh/).

## How to install

For details on signing key rotation and how to check APK signatures for
Google Play and GitHub releases, see [Verify your ConnectBot installation](https://connectbot.org/guides/verify-installation/).

### Google Play

[![Get it on Google Play][2]][1]

  [1]: https://play.google.com/store/apps/details?id=org.connectbot
  [2]: https://developer.android.com/images/brand/en_generic_rgb_wo_60.png

The easiest way to get ConnectBot is to [install it from Google Play][1].

### Download a release

ConnectBot can be downloaded from [releases](
https://github.com/connectbot/connectbot/releases) on GitHub. There are
two versions:

-  `google` &mdash; for a version that uses Google Play Services
   to handle upgrading the cryptography provider
-  `oss` &mdash; includes the cryptography provider in the APK which
   increases its size by a few megabytes.

## Architecture

### Major dependencies

The ConnectBot app uses these libraries to provide its functionality:
* [ConnectBot Terminal](https://github.com/connectbot/termlib) &mdash; the
  terminal emulator used by the app is also created and maintained by the
  ConnectBot author, Kenny Root.
* [ConnectBot SSH (cbssh)](https://github.com/connectbot/cbssh) &mdash; a
  Kotlin SSH client library for authentication, interactive shells, SFTP,
  and port forwarding.
* [ConnectBot Telnet (cbtelnet)](https://github.com/connectbot/cbtelnet)
  &mdash; a Kotlin Telnet client library with coroutine-based sessions.

## Compiling

### Android Studio

ConnectBot is most easily developed in [Android Studio](
https://developer.android.com/studio/). You can import this project
directly from its project creation screen by importing from the GitHub URL.

### Command line

To compile ConnectBot using `gradlew`, you must first specify where your
Android SDK is via the `ANDROID_SDK_HOME` environment variable. Then
you can invoke the Gradle wrapper to build:

```sh
./gradlew build
```

### Continuous integration

ConnectBot uses [GitHub Actions](https://github.com/connectbot/connectbot/actions)
for continuous integration. The workflow is defined in
`.github/workflows/ci.yml`.

#### Running workflows locally with `act`

In general, simply running `./gradlew build` should cover all the
checks run in the GitHub Actions continuous integration workflow, but you can
run GitHub Actions workflows locally using [`nektos/act`](https://github.com/nektos/act).
This requires Docker to be installed and running.

To run the main CI workflow (`ci.yml`):

```sh
act -W .github/workflows/ci.yml
```

## Sponsors

<a href="https://blacksmith.sh/"><img src=".github/blacksmith-powered-wob.png" alt="CI powered by Blacksmith" width="400"></a>
