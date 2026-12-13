/*
 * ConnectBot: simple, powerful, open-source SSH client for Android
 * Copyright 2026 Kenny Root
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.connectbot.util

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * RFC 6238 time-based one-time password generator used for two-factor authentication.
 *
 * The secret is the Base32 shared key shown by the server (or encoded in an
 * `otpauth://totp/...?secret=...` provisioning URI). Only HMAC-SHA1 is supported by
 * most SSH two-factor deployments, but SHA-256/SHA-512 keys from a provisioning URI
 * are handled as well.
 */
object TotpGenerator {
    const val DEFAULT_PERIOD_SECONDS: Int = 30
    const val DEFAULT_DIGITS: Int = 6

    /** Wait until the current code was generated at least this many seconds ago. */
    private const val MIN_REMAINING_SECONDS: Long = 4L

    private val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".toCharArray()

    /** Returns the current one-time password for [secret], or null when the secret is invalid. */
    fun currentCode(
        secret: String?,
        timestampMs: Long = System.currentTimeMillis(),
        digits: Int = DEFAULT_DIGITS,
        periodSeconds: Int = DEFAULT_PERIOD_SECONDS,
        algorithm: String = "HmacSHA1",
    ): String? = try {
        val key = decodeBase32(secret)
        if (key.isEmpty()) {
            null
        } else {
            val counter = Math.floorDiv(timestampMs / 1000L, periodSeconds.toLong())
            val counterBytes = ByteBuffer.allocate(8).putLong(counter).array()
            val mac = Mac.getInstance(algorithm)
            mac.init(SecretKeySpec(key, algorithm))
            val hash = mac.doFinal(counterBytes)
            val offset = hash[hash.size - 1].toInt() and 0x0F
            val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
                ((hash[offset + 1].toInt() and 0xFF) shl 16) or
                ((hash[offset + 2].toInt() and 0xFF) shl 8) or
                (hash[offset + 3].toInt() and 0xFF)
            val otp = binary % pow10(digits)
            String.format(Locale.US, "%0${digits}d", otp)
        }
    } catch (e: Exception) {
        null
    }

    /** Seconds until the code currently valid at [timestampMs] expires. */
    fun secondsRemaining(
        timestampMs: Long = System.currentTimeMillis(),
        periodSeconds: Int = DEFAULT_PERIOD_SECONDS,
    ): Long {
        val nowSeconds = timestampMs / 1000L
        return periodSeconds - (nowSeconds % periodSeconds)
    }

    /**
     * Suspend until a code generated now would stay valid for at least [MIN_REMAINING_SECONDS].
     * Servers reject a code that expires while the login round trip is in flight, so we wait
     * for the next 30-second window instead of submitting a nearly expired code.
     */
    suspend fun waitForFreshWindow(periodSeconds: Int = DEFAULT_PERIOD_SECONDS) {
        val remaining = secondsRemaining(periodSeconds = periodSeconds)
        if (remaining in 1..MIN_REMAINING_SECONDS) {
            kotlinx.coroutines.delay((remaining + 1) * 1000L)
        }
    }

    /** True when [secret] looks like a usable Base32 key. */
    fun isValidSecret(secret: String?): Boolean = try {
        decodeBase32(secret).isNotEmpty()
    } catch (e: Exception) {
        false
    }

    /** Upper-cases and strips spacing/separators that people often paste with the key. */
    fun normalizeSecret(secret: String?): String = secret
        .orEmpty()
        .filterNot { it.isWhitespace() || it == '-' || it == '=' }
        .uppercase(Locale.US)

    /**
     * Extracts the Base32 secret from a pasted `otpauth://` provisioning URI. Anything that is
     * not a provisioning URI is normalized and returned unchanged so users can paste the bare
     * key as well.
     */
    fun secretFromInput(input: String?): String {
        val trimmed = input.orEmpty().trim()
        if (!trimmed.startsWith("otpauth://", ignoreCase = true)) return normalizeSecret(trimmed)

        val query = trimmed.substringAfter('?', "")
        for (pair in query.split('&')) {
            val name = pair.substringBefore('=', "")
            if (!name.equals("secret", ignoreCase = true)) continue
            return normalizeSecret(pair.substringAfter('=', ""))
        }
        return ""
    }

    /** Digits/period/algorithm encoded in a provisioning URI, falling back to RFC defaults. */
    fun optionsFromInput(input: String?): TotpOptions {
        val trimmed = input.orEmpty().trim()
        if (!trimmed.startsWith("otpauth://", ignoreCase = true)) return TotpOptions()
        val params = trimmed.substringAfter('?', "")
            .split('&')
            .mapNotNull { pair ->
                val name = pair.substringBefore('=', "")
                if (name.isEmpty()) null else name.lowercase(Locale.US) to pair.substringAfter('=', "")
            }
            .toMap()
        val digits = params["digits"]?.toIntOrNull()?.takeIf { it in 6..8 } ?: DEFAULT_DIGITS
        val period = params["period"]?.toIntOrNull()?.takeIf { it in 10..120 } ?: DEFAULT_PERIOD_SECONDS
        val algorithm = when (params["algorithm"]?.uppercase(Locale.US)) {
            "SHA256" -> "HmacSHA256"
            "SHA512" -> "HmacSHA512"
            else -> "HmacSHA1"
        }
        return TotpOptions(digits, period, algorithm)
    }

    data class TotpOptions(
        val digits: Int = DEFAULT_DIGITS,
        val periodSeconds: Int = DEFAULT_PERIOD_SECONDS,
        val algorithm: String = "HmacSHA1",
    )

    /**
     * Whether a keyboard-interactive prompt is asking for a one-time password.
     *
     * Prompts are usually "Verification code:", "One-time password:", "Passcode:" or
     * "Enter OTP token". Echoing prompts (text shown on screen) are never OTP prompts, and
     * anything that mentions a password/passphrase is left for the normal password flow.
     */
    fun isTotpPrompt(text: String?, echo: Boolean): Boolean {
        val prompt = text.orEmpty().trim().lowercase(Locale.US)
        if (prompt.isBlank()) return false

        // Phrases that only appear on a one-time-code prompt. Besides the usual wording this
        // covers custom PAM prompts such as "your 2nd factor(pezhao)".
        val oneTimeMarkers = listOf(
            "otp",
            "one-time",
            "one time",
            "2fa",
            "two-factor",
            "two factor",
            "2nd factor",
            "second factor",
            "verification code",
            "verify code",
            "authentication code",
            "authenticator code",
            "passcode",
            "security code",
            "verification",
            "token",
            "验证码",
            "动态码",
            "口令",
            "令牌",
        )
        val mentionsPassword = prompt.contains("password") ||
            prompt.contains("passphrase") ||
            prompt.contains("密码")
        val explicitOtp = oneTimeMarkers.any { prompt.contains(it) }

        // A real password/passphrase prompt must never be answered with a code.
        if (mentionsPassword && !explicitOtp) return false
        if (explicitOtp) return true

        // Short prompts such as "Code:" or "Enter code" are one-time codes as well.
        return prompt.contains("code") || prompt.contains("pin")
        // The echo flag is deliberately ignored: a few PAM modules mark the code prompt as
        // visible, and an explicitly stored key should still be able to answer it.
    }

    private fun decodeBase32(secret: String?): ByteArray {
        val clean = normalizeSecret(secret)
        require(clean.isNotEmpty()) { "Empty TOTP secret" }

        val output = ByteArray(clean.length * 5 / 8 + 1)
        var buffer = 0
        var bitsLeft = 0
        var count = 0
        for (char in clean) {
            val value = when (char) {
                in 'A'..'Z' -> char - 'A'
                in '2'..'7' -> char - '2' + 26
                else -> throw IllegalArgumentException("Invalid Base32 character: $char")
            }
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                output[count++] = ((buffer shr (bitsLeft - 8)) and 0xFF).toByte()
                bitsLeft -= 8
            }
        }
        return output.copyOf(count)
    }

    private fun pow10(digits: Int): Int = when (digits) {
        6 -> 1_000_000
        7 -> 10_000_000
        8 -> 100_000_000
        else -> 1_000_000
    }

    /** SHA-1 digest helper kept for callers that want a stable key fingerprint of the secret. */
    fun secretFingerprint(secret: String?): String? = try {
        val key = decodeBase32(secret)
        if (key.isEmpty()) null else MessageDigest.getInstance("SHA-256").digest(key)
            .take(4)
            .joinToString("") { String.format(Locale.US, "%02x", it) }
    } catch (e: Exception) {
        null
    }
}
