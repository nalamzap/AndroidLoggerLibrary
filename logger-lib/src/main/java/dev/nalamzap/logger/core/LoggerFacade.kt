package dev.nalamzap.logger.core

import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi

object LoggerFacade {

    fun init(context: Context, enableCrashReporting: Boolean = true) = 
        Logger.init(context, enableCrashReporting)

    fun d(tag: String, msg: String) = Logger.d(tag, msg)
    fun i(tag: String, msg: String) = Logger.i(tag, msg)
    fun w(tag: String, msg: String) = Logger.w(tag, msg)
    fun e(tag: String, msg: String, throwable: Throwable? = null) = Logger.e(tag, msg, throwable)
    fun wtf(tag: String, msg: String) = Logger.wtf(tag, msg)

    @RequiresApi(Build.VERSION_CODES.Q)
    fun downloadLogs(
        onComplete: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) = Logger.get().downloadLogs(onComplete, onError)

    fun uploadLogs(
        uploader: Logger.ILogUploader,
        onComplete: (Boolean, String?) -> Unit
    ) = Logger.get().uploadLogs(uploader, onComplete)

    fun finalizeZip() = Logger.get().finalizeZip()
}
