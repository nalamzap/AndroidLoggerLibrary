package dev.nalamzap.logger.core

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.RequiresApi
import java.io.*
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.locks.ReentrantLock
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.concurrent.withLock

class Logger private constructor(private val context: Context) {

    interface ILogUploader {
        fun upload(file: File, onComplete: (Boolean, String?) -> Unit)
    }

    companion object {
        private const val TAG = "LibraryLogger"
        private const val LOG_FILE_NAME = "app_logs.txt"
        private const val ZIP_FILE_NAME = "logs_archive.zip"
        private const val MAX_LOG_FILE_SIZE_BYTES = 5 * 1024 * 1024 // 5 MB
        private const val LOG_DIR = "library_logs"

        @Volatile private var instance: Logger? = null
        private val lock = ReentrantLock()

        fun init(context: Context, enableCrashReporting: Boolean = true) {
            if (instance == null) {
                synchronized(this) {
                    if (instance == null) {
                        val logger = Logger(context.applicationContext)
                        instance = logger
                        if (enableCrashReporting) {
                            CrashMonitor.install()
                        }
                    }
                }
            }
        }

        fun get(): Logger =
            instance ?: throw IllegalStateException("Logger not initialized. Call Logger.init(context) first.")

        fun d(tag: String, message: String) = get().write("DEBUG", tag, message)
        fun i(tag: String, message: String) = get().write("INFO", tag, message)
        fun w(tag: String, message: String) = get().write("WARN", tag, message)
        fun e(tag: String, message: String, throwable: Throwable? = null) =
            get().write("ERROR", tag, message, throwable)
        fun wtf(tag: String, message: String) = get().write("WTF", tag, message)
    }

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault())

    private fun write(level: String, tag: String, message: String, throwable: Throwable? = null) {
        val timestamp = dateFormat.format(Date())
        val logText = buildString {
            append("[$timestamp][$level][$tag] $message")
            if (throwable != null) append("\n${Log.getStackTraceString(throwable)}")
            append("\n")
        }

        // Always print to Logcat too
        when (level) {
            "DEBUG" -> Log.d(tag, message)
            "INFO" -> Log.i(tag, message)
            "WARN" -> Log.w(tag, message)
            "ERROR" -> Log.e(tag, message, throwable)
            "WTF" -> Log.wtf(tag, message)
        }

        lock.withLock {
            try {
                appendToInternalLog(logText)
            } catch (e: Exception) {
                Log.e(TAG, "Log write failed", e)
            }
        }
    }

    private fun appendToInternalLog(text: String) {
        val dir = File(context.filesDir, LOG_DIR)
        if (!dir.exists()) dir.mkdirs()
        val logFile = File(dir, LOG_FILE_NAME)

        FileOutputStream(logFile, true).use { it.write(text.toByteArray()) }

        if (logFile.length() > MAX_LOG_FILE_SIZE_BYTES) {
            addFileToZipAndClear(logFile)
        }
    }

    private fun addFileToZipAndClear(file: File) {
        val zipFile = File(file.parent, ZIP_FILE_NAME)
        try {
            val tempZip = File(file.parent, "temp_logs.zip")

            ZipOutputStream(BufferedOutputStream(FileOutputStream(tempZip))).use { zos ->
                if (zipFile.exists()) {
                    java.util.zip.ZipInputStream(FileInputStream(zipFile)).use { zis ->
                        var entry = zis.nextEntry
                        val buffer = ByteArray(4096)
                        while (entry != null) {
                            zos.putNextEntry(ZipEntry(entry.name))
                            var len: Int
                            while (zis.read(buffer).also { len = it } > 0) {
                                zos.write(buffer, 0, len)
                            }
                            zos.closeEntry()
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                }

                FileInputStream(file).use { fis ->
                    val entryName = "log_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.txt"
                    zos.putNextEntry(ZipEntry(entryName))
                    fis.copyTo(zos)
                    zos.closeEntry()
                }
            }

            if (zipFile.exists()) zipFile.delete()
            tempZip.renameTo(zipFile)
            file.delete()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update zip", e)
        }
    }

    fun finalizeZip(): File? {
        lock.withLock {
            val dir = File(context.filesDir, LOG_DIR)
            val file = File(dir, LOG_FILE_NAME)
            if (file.exists() && file.length() > 0) {
                addFileToZipAndClear(file)
            }
            val zipFile = File(dir, ZIP_FILE_NAME)
            return if (zipFile.exists()) zipFile else null
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    fun downloadLogs(
        onComplete: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val zipFile = finalizeZip()
        if (zipFile == null) {
            onError("No logs to download.")
            return
        }

        try {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, "AppLogs_${System.currentTimeMillis()}.zip")
                put(MediaStore.Downloads.MIME_TYPE, "application/zip")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val resolver = context.contentResolver
            val uri: Uri? = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    zipFile.inputStream().use { input -> input.copyTo(out) }
                }
                onComplete()
            } else {
                onError("Could not create download entry.")
            }
        } catch (e: IOException) {
            onError("Download failed: ${e.message}")
        }
    }

    fun uploadLogs(
        uploader: ILogUploader,
        onComplete: (Boolean, String?) -> Unit
    ) {
        val zipFile = finalizeZip()
        if (zipFile == null) {
            onComplete(false, "No logs to upload.")
            return
        }
        uploader.upload(zipFile, onComplete)
    }
}

internal object CrashMonitor {
    fun install() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Logger.e("CRASH", "Uncaught exception on thread ${thread.name}", throwable)
            // Allow some time for the log to be written
            Thread.sleep(300)
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }
}
