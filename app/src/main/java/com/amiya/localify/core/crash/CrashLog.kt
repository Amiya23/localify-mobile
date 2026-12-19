package com.amiya.localify.core.crash

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Local crash log: the last uncaught exception, written next to the app's own data.
 *
 * Why not a crash-reporting SDK: the app has no INTERNET permission by design, and adding
 * one to ship stack traces would undo that. A local file is enough to (a) stop losing the
 * trace the moment the process dies, and (b) let the user copy the report themselves when
 * they choose to. Nothing leaves the device on its own.
 *
 * Kept deliberately small: the handler must be able to write while the process is being
 * torn down, so it does the minimum amount of work and never allocates a coroutine.
 */
class CrashLog(private val context: Context) {

    private val file: File get() = File(context.filesDir, FILE_NAME)

    /**
     * Install the handler. Chained: the previous handler (the platform one) still runs,
     * so logcat output and the system's own crash handling are unchanged.
     */
    fun install() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                write(thread, error)
            } catch (_: Throwable) {
                // A crash handler that throws would replace the real crash with its own.
            } finally {
                previous?.uncaughtException(thread, error)
            }
        }
    }

    private fun write(thread: Thread, error: Throwable) {
        val text = buildString {
            append("time=").append(timestamp()).append('\n')
            append("thread=").append(thread.name).append('\n')
            append("app=").append(appVersion()).append('\n')
            append("sdk=").append(android.os.Build.VERSION.SDK_INT)
                .append(" device=").append(android.os.Build.MODEL).append('\n')
            append('\n')
            append(error.stackTraceToString())
        }
        // Written on a separate thread so a slow filesystem cannot stall the dying process
        // past the point where the system kills it.
        val writer = Executors.newSingleThreadExecutor()
        try {
            val future = writer.submit { file.writeText(text) }
            future.get(WRITE_TIMEOUT_SECONDS, java.util.concurrent.TimeUnit.SECONDS)
        } finally {
            writer.shutdown()
        }
    }

    /** Last recorded crash, or null when the app has not crashed since the last clear. */
    fun read(): String? = try {
        if (file.exists()) file.readText().takeIf { it.isNotBlank() } else null
    } catch (_: Exception) {
        null
    }

    fun clear() {
        try {
            file.delete()
        } catch (_: Exception) {
            // Nothing to do: an undeletable report is not worth failing a user action over.
        }
    }

    private fun timestamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

    private fun appVersion(): String = try {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        // longVersionCode is API 28; minSdk is 26, so fall back to the deprecated int field
        // there instead of crashing the crash reporter.
        @Suppress("DEPRECATION")
        val code = if (android.os.Build.VERSION.SDK_INT >= 28) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }
        "${info.versionName} ($code)"
    } catch (_: Exception) {
        "unknown"
    }

    companion object {
        /** Not in `cacheDir`: the cache is the first thing the system reclaims. */
        const val FILE_NAME = "last_crash.txt"
        private const val WRITE_TIMEOUT_SECONDS = 2L
    }
}
