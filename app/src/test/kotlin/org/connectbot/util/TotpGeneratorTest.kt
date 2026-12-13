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

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class TotpGeneratorTest {
    // RFC 6238 Appendix B: the ASCII secret "12345678901234567890" in Base32.
    private val rfcSecret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"

    @Test
    fun `matches RFC 6238 SHA-1 vectors`() {
        assertThat(TotpGenerator.currentCode(rfcSecret, 59_000L, digits = 8)).isEqualTo("94287082")
        assertThat(TotpGenerator.currentCode(rfcSecret, 1_111_111_109_000L, digits = 8)).isEqualTo("07081804")
        assertThat(TotpGenerator.currentCode(rfcSecret, 2_000_000_000_000L, digits = 8)).isEqualTo("69279037")
    }

    @Test
    fun `produces six digits by default`() {
        assertThat(TotpGenerator.currentCode(rfcSecret, 59_000L)).isEqualTo("287082")
    }

    @Test
    fun `accepts keys with spaces dashes and lowercase`() {
        assertThat(TotpGenerator.currentCode("gezd gnbv gy3t qojq gezd gnbv gy3t qojq", 59_000L)).isEqualTo("287082")
        assertThat(TotpGenerator.currentCode("GEZD-GNBV-GY3T-QOJQ-GEZD-GNBV-GY3T-QOJQ", 59_000L)).isEqualTo("287082")
    }

    @Test
    fun `extracts the secret from an otpauth URI`() {
        val uri = "otpauth://totp/lxplus:user?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&issuer=CERN&digits=6&period=30"
        assertThat(TotpGenerator.secretFromInput(uri)).isEqualTo(rfcSecret)
        assertThat(TotpGenerator.isValidSecret(TotpGenerator.secretFromInput(uri))).isTrue()
    }

    @Test
    fun `rejects invalid keys and empty input`() {
        assertThat(TotpGenerator.isValidSecret("")).isFalse()
        assertThat(TotpGenerator.isValidSecret("NOT-BASE32-!")).isFalse()
        assertThat(TotpGenerator.currentCode("!!!")).isNull()
    }

    @Test
    fun `seconds remaining stays inside the period`() {
        assertThat(TotpGenerator.secondsRemaining(59_000L)).isEqualTo(1L)
        assertThat(TotpGenerator.secondsRemaining(60_000L)).isEqualTo(30L)
        assertThat(TotpGenerator.secondsRemaining(0L)).isEqualTo(30L)
    }

    @Test
    fun `detects verification code prompts`() {
        assertThat(TotpGenerator.isTotpPrompt("Verification code:", echo = false)).isTrue()
        assertThat(TotpGenerator.isTotpPrompt("One-time password (OTP):", echo = false)).isTrue()
        assertThat(TotpGenerator.isTotpPrompt("Enter passcode", echo = false)).isTrue()
        assertThat(TotpGenerator.isTotpPrompt("请输入验证码", echo = false)).isTrue()
    }

    @Test
    fun `detects custom second factor prompts`() {
        assertThat(TotpGenerator.isTotpPrompt("your 2nd factor(pezhao)", echo = false)).isTrue()
        assertThat(TotpGenerator.isTotpPrompt("Your 2nd factor(PeZhao)", echo = true)).isTrue()
        assertThat(TotpGenerator.isTotpPrompt("Second factor:", echo = false)).isTrue()
        assertThat(TotpGenerator.isTotpPrompt("Enter code", echo = false)).isTrue()
        assertThat(TotpGenerator.isTotpPrompt("6-digit PIN:", echo = false)).isTrue()
    }

    @Test
    fun `never treats password prompts as one-time codes`() {
        assertThat(TotpGenerator.isTotpPrompt("Password:", echo = false)).isFalse()
        assertThat(TotpGenerator.isTotpPrompt("Passphrase for key:", echo = false)).isFalse()
        assertThat(TotpGenerator.isTotpPrompt("请输入密码", echo = false)).isFalse()
        assertThat(TotpGenerator.isTotpPrompt("Login:", echo = false)).isFalse()
        assertThat(TotpGenerator.isTotpPrompt("", echo = false)).isFalse()
    }
}
