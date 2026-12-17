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

package org.connectbot.logging

import android.content.Context
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Persistent diagnostic log used to investigate connection drops.
 *
 * Each component writes to its own file under `<app files>/logs/`:
 * - `app.log`: process start, foreground/background changes, screen and Doze state,
 *   service lifecycle and foreground-notification changes.
 * - `ssh.log`: connection lifecycle, authentication decisions (never secrets or codes),
 *   read/write activity and the periodic session heartbeat.
 * - `net.log`: network availability callbacks.
 *
 * Format: `yyyy-MM-dd HH:mm:ss.SSS [LEVEL] message`. Files are UTF-8, rotated at 2 MB with
 * one `.log.1` backup. Logging must never break the app, so every write swallows I/O errors.
 */
object DiagnosticLogger {
    private const val MAX_FILE_BYTES = 2L * 1024 * 1024
    private const val TAG = "ConnectBotDiag"

    private val writer = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "connectbot-diag-log").apply { isDaemon = true }
    }
    private val lock = Any()

    @Volatile
    private var logsDirectory: File? = null

    /** Must be called once from Application.onCreate before any component logs. */
    fun init(context: Context) {
        try {
            val dir = File(context.filesDir, "logs")
            if (!dir.exists()) dir.mkdirs()
            logsDirectory = dir
        } catch (e: Exception) {
            Log.w(TAG, "Could not create log directory", e)
        }
    }

    fun info(component: String, message: String) = write(component, "INFO", message, null)

    fun warn(component: String, message: String, throwable: Throwable? = null) =
        write(component, "WARN", message, throwable)

    fun error(component: String, message: String, throwable: Throwable? = null) =
        write(component, "ERROR", message, throwable)

    /** Blocks briefly until previously queued lines are on disk (used before reading/sharing). */
    fun flush() {
        try {
            writer.submit {}.get(500, TimeUnit.MILLISECONDS)
        } catch (_: Exception) {
        }
    }

    /** Directory holding the log files, or null when logging has not been initialized. */
    fun directory(): File? = logsDirectory

    /** Current log files, newest names first, plus their rotated backups. */
    fun logFiles(context: Context): List<File> {
        val dir = logsDirectory ?: File(context.filesDir, "logs")
        return dir.listFiles { file -> file.isFile && (file.name.endsWith(".log") || file.name.endsWith(".log.1")) }
            ?.sortedBy { it.name }
            .orEmpty()
    }

    /** All persisted log content with a header per file. */
    fun readAll(context: Context): String {
        flush()
        val builder = StringBuilder()
        synchronized(lock) {
            for (file in logFiles(context)) {
                try {
                    builder.append("===== ").append(file.name).append(" (")
                        .append(file.length()).append(" bytes) =====\n")
                    builder.append(file.readText(Charsets.UTF_8))
                    builder.append('\n')
                } catch (_: Exception) {
                }
            }
        }
        return builder.toString()
    }

    private fun write(component: String, level: String, message: String, throwable: Throwable?) {
        val dir = logsDirectory ?: return
        val timestamp = synchronized(DATE_FORMAT) { DATE_FORMAT.format(Date()) }
        val line = buildString {
            append(timestamp)
            append(" [")
            append(level)
            append("] ")
            append(message)
            if (throwable != null) {
                append('\n')
                append(Log.getStackTraceString(throwable))
            }
            append('\n')
        }
        try {
            writer.execute {
                synchronized(lock) {
                    try {
                        val file = File(dir, "$component.log")
                        if (file.length() > MAX_FILE_BYTES) {
                            val backup = File(dir, "$component.log.1")
                            backup.delete()
                            file.renameTo(backup)
                        }
                        FileOutputStream(file, true).use { it.write(line.toByteArray(Charsets.UTF_8)) }
                    } catch (_: Exception) {
                        // Logging failures must never affect the running app.
                    }
                }
            }
        } catch (_: Exception) {
            // Executor is shut down or the process is exiting.
        }
    }

    private val DATE_FORMAT = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
}
