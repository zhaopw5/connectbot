> ## 个人定制分支 / Personal fork
>
> 基于上游 **v1.12.0**（`ea4ca76`），**只加了一个功能**：SSH 双因子（TOTP）验证码自动填写。
>
> - 在主机设置里粘贴一次 Base32 密钥（或 `otpauth://` 链接），用 Android Keystore 加密、
>   按主机隔离保存，不进入导出；
> - 登录时遇到 `Verification code:` / `OTP` / `passcode` / `your 2nd factor(...)` 等
>   keyboard-interactive 提示，自动填写 6 位验证码；被服务器拒绝时等下一个 30 秒窗口再试；
> - 用 lxplus 这类跳板机（ProxyJump）时，跳板机自己的密码和 2FA 也会自动填写。
>
> 其余功能与上游完全一致（没有加入保活、自动重连、唤醒锁等改动）。
> 中文说明、构建步骤、安装和已知限制见 **[README_CUSTOM.md](README_CUSTOM.md)**。
> 改动明细看 `git log ea4ca76..main`。
>
> ### Personal fork: TOTP auto-fill only
>
> Based on upstream **v1.12.0** (`ea4ca76`). The only added feature is automatic
> one-time-password entry:
>
> - store the Base32 TOTP secret (or an `otpauth://` URI) once per host, encrypted with the
>   Android Keystore and excluded from exports;
> - answer keyboard-interactive prompts such as `Verification code:`, `OTP`, `passcode`, or
>   custom wordings like `your 2nd factor(...)` with a freshly generated 6-digit code;
> - the same applies to the jump host (ProxyJump), e.g. `phone → lxplus (password + 2FA) → target`.
>
> Everything else is unchanged from upstream. See **[README_CUSTOM.md](README_CUSTOM.md)**.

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
