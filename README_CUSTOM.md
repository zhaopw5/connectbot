# ConnectBot Custom Build — TOTP Auto-Fill

This directory contains a locally modified build of
[ConnectBot](https://github.com/connectbot/connectbot), the open-source SSH client for
Android, based on upstream **v1.12.0** (commit `ea4ca76`).

**One feature only**: automatic SSH two-factor (TOTP) code entry, including jump host
(ProxyJump) authentication. Everything else behaves exactly like upstream — no keepalive,
auto-reconnect, wake-lock, or battery-optimization changes.

## Feature

- Paste the Base32 secret (or a full `otpauth://totp/...?secret=...` URI) once in the host
  editor; ConnectBot then fills the 6-digit code on every login.
- The secret is encrypted with the Android Keystore, stored per host, and is **not** included in
  JSON host exports or database backups.
- Recognises prompts such as `Verification code:`, `One-time password`, `OTP`, `passcode`, or
  custom PAM wordings like `your 2nd factor(...)`.
- If the server rejects a code, the retry waits for the next 30-second window instead of
  resending the same value.
- Jump host (ProxyJump) authentication fills the jump host's own password and 2FA code too,
  e.g. `phone → lxplus (password + 2FA) → sysu01`.

## Layout

```
connectbot-custom/                     # this project (ConnectBot source + local changes)
├─ app/                                # Android application
├─ build-logic/                        # build plugins; supports offline mosh binaries
├─ gradle/mosh-cache/                  # pre-seeded mosh binaries (GitHub is unreliable here)
├─ signing/connectbot-custom.keystore  # local signing key (password: connectbot123)
├─ dist/                               # built APKs
├─ build.ps1                           # build debug + signed release in one go
├─ install.ps1                         # install via adb
└─ README_CUSTOM.md                    # this file
```

## Changes relative to upstream v1.12.0

| File | Change |
| --- | --- |
| `app/.../util/TotpGenerator.kt` (new) | RFC 6238 TOTP generation, Base32 parsing, `otpauth://` parsing, prompt detection |
| `app/.../util/TotpGeneratorTest.kt` (new) | RFC test vectors, Base32 tolerance, prompt detection tests |
| `app/.../util/SecurePasswordStorage.kt` | Encrypted per-host storage for the TOTP secret |
| `app/.../transport/SSH.kt` | Auto-answers keyboard-interactive prompts for both the main connection and jump host authentication; retries wait for a fresh code window |
| `app/.../ui/screens/hosteditor/*` | New "Two-factor authentication (TOTP)" section in the host editor: secret input, live code preview, delete action |
| `app/src/main/res/values*/strings.xml` | English and Simplified Chinese strings (other locales fall back to English) |
| `app/build.gradle.kts` | Version name shows `1.12.0-custom.<commit count>` to distinguish local builds |
| `build-logic/.../PrepareMoshArtifacts.kt` | Uses the `gradle/mosh-cache` archives so builds do not depend on GitHub connectivity |

## Build

Toolchain installed on this machine:

- JDK 21: `C:\Android\jdk` (Gradle launcher)
- JDK 17: `C:\Android\jdk17` (required by build-logic, registered in `~/.gradle/gradle.properties`)
- Android SDK: `C:\Android\sdk` (platform android-37.1, build-tools 37.0.0, NDK 28.2)

```powershell
cd C:\Users\zpw\Desktop\myApps\connectbot-custom
.\build.ps1          # builds debug + signed release and copies both to dist\
```

Outputs:

- `dist\ConnectBot-Custom-v1.12.0-oss-release.apk` (package `org.connectbot`, signed)
- `dist\ConnectBot-Custom-v1.12.0-oss-debug.apk` (package `org.connectbot.debug`)

The version name is `1.12.0-custom.<local commit count>`. In the app: host list menu →
Help → “Version …” at the bottom.

## Install

```powershell
.\install.ps1        # requires USB debugging enabled and authorized
```

Or copy the APK from `dist\` to the phone and open it.

> **Note**: the release APK shares its package name with the Play Store build but uses a
> different signing key, so the Play version must be uninstalled first (uninstalling clears its
> host list; export your hosts beforehand). The debug APK has a different package name and can
> coexist with the official app, but the two do not share data.

## Usage

1. Open ConnectBot, create or edit a host, and expand "Advanced options".
2. Fill in username, hostname and port. If the server still uses a password, enter it once in
   the "Password" field so it can be filled automatically.
3. In "Two-factor authentication (TOTP)", paste the server's **Base32 secret**, or the whole
   `otpauth://` URI. The field below shows the current code so you can compare it with your
   authenticator app (e.g. Aegis).
4. Save and connect: password and verification code are filled automatically.
5. Jump host: select lxplus in the target host's "Jump host (ProxyJump)" field. The lxplus host
   itself must have its password and 2FA secret configured. The target host needs the phone's
   own public key — the jump host only forwards TCP, authentication is end-to-end.

## Diagnostic logs

To investigate connection drops, every build also writes persistent logs (added for
troubleshooting; it does not change SSH behaviour):

- Location: the app's private `files/logs/` directory.
  - `app.log` — process start, foreground/background changes, screen on/off, Doze and
    power-save state, service lifecycle, foreground-service notification state;
  - `ssh.log` — connect start, authentication decisions, keyboard-interactive prompt
    matching (never the secret or the code), read/write activity, a 15-second session
    heartbeat, connection loss causes and disconnect decisions;
  - `net.log` — network available/lost and capability changes.
- Format: `yyyy-MM-dd HH:mm:ss.SSS [LEVEL] message`, UTF-8, rotated at 2 MB with one
  `.log.1` backup.
- In the app: host list menu → Help → **View Logs** → **Share diagnostic logs**. The dialog
  also shows Android's retained process-exit reasons, which tell you whether the system
  froze or killed the app.
- With a debug build connected over USB: `adb shell run-as org.connectbot.debug cat files/logs/ssh.log`.

A gap in the heartbeat lines while the app is in the background means the process was frozen
or killed; continuous heartbeat lines while the connection drops point to the network,
NAT idle timeout, or the server.

## Language switch

ConnectBot already provides an in-app language picker (Settings → Language, backed by
`AppCompatDelegate.setApplicationLocales`). New strings live in:

- English (default): `app/src/main/res/values/strings.xml`
- Simplified Chinese: `app/src/main/res/values-b+zh+Hans/strings.xml`

Adding a language means adding `values-<lang>/strings.xml`; no business code changes.

## Verification

- `TotpGeneratorTest`: RFC 6238 test vectors, Base32 tolerance, `otpauth://` parsing, prompt
  detection (English, Chinese, and custom wordings) — all pass.
- `:app:assembleOssDebug` and `:app:assembleOssRelease` (R8 + signing) build successfully, and
  `apksigner` verifies the release signature.
- No on-device login test was performed: this machine has no Android device or emulator. The
  full Robolectric suite fails during setup here because of the Android SQLite native library
  and a missing `sh` (unrelated to these changes).

## Known limitations

- TOTP uses 6 digits / 30 seconds / HMAC-SHA1, which covers most SSH 2FA deployments. Servers
  requiring 8 digits or SHA-256 would need a small extension (`TotpGenerator` already exposes
  `digits` and `algorithm` parameters).
- A few servers put "password + verification code" into a single input; that cannot be split
  automatically and still shows a prompt.
- Without keepalive/auto-reconnect, long screen-off periods can still drop the connection —
  this is upstream behaviour.
