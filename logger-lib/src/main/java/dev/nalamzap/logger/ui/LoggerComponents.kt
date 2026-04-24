package dev.nalamzap.logger.ui

import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nalamzap.logger.core.Logger

object LoggerUI {

    /**
     * A button that automatically gathers all logs into a ZIP and saves them to the
     * device's 'Downloads' folder.
     */
    @Composable
    fun LogDownloadButton(
        modifier: Modifier = Modifier,
        text: String = "Download Logs",
        enabled: Boolean = true,
        shape: Shape = ButtonDefaults.shape,
        colors: ButtonColors = ButtonDefaults.buttonColors(),
        elevation: ButtonElevation? = ButtonDefaults.buttonElevation(),
        border: androidx.compose.foundation.BorderStroke? = null,
        contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
        onDownloadStarted: () -> Unit = {},
        onDownloadComplete: () -> Unit = {},
        onDownloadError: (String) -> Unit = {}
    ) {
        val context = LocalContext.current
        
        Button(
            onClick = {
                try {
                    onDownloadStarted()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Logger.get().downloadLogs(
                            onComplete = {
                                Toast.makeText(context, "Logs saved to Downloads", Toast.LENGTH_LONG).show()
                                onDownloadComplete()
                            },
                            onError = { error ->
                                Toast.makeText(context, "Error: $error", Toast.LENGTH_LONG).show()
                                onDownloadError(error)
                            }
                        )
                    } else {
                        val msg = "Download requires Android 10+"
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        onDownloadError(msg)
                    }
                } catch (e: IllegalStateException) {
                    Toast.makeText(context, "Logger not initialized!", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = modifier,
            enabled = enabled,
            shape = shape,
            colors = colors,
            elevation = elevation,
            border = border,
            contentPadding = contentPadding
        ) {
            Text(text)
        }
    }

    /**
     * A button that gathers logs and uploads them using a provided [uploader].
     * Shows a progress indicator while uploading.
     */
    @Composable
    fun LogUploadButton(
        uploader: Logger.ILogUploader,
        modifier: Modifier = Modifier,
        text: String = "Upload Logs",
        enabled: Boolean = true,
        shape: Shape = ButtonDefaults.shape,
        colors: ButtonColors = ButtonDefaults.buttonColors(),
        elevation: ButtonElevation? = ButtonDefaults.buttonElevation(),
        border: androidx.compose.foundation.BorderStroke? = null,
        contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
        onUploadStarted: () -> Unit = {},
        onUploadResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        val context = LocalContext.current
        var isUploading by remember { mutableStateOf(false) }

        Button(
            onClick = {
                try {
                    isUploading = true
                    onUploadStarted()
                    Logger.get().uploadLogs(uploader) { success, error ->
                        isUploading = false
                        if (success) {
                            Toast.makeText(context, "Logs uploaded successfully", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Upload failed: $error", Toast.LENGTH_LONG).show()
                        }
                        onUploadResult(success, error)
                    }
                } catch (e: IllegalStateException) {
                    isUploading = false
                    Toast.makeText(context, "Logger not initialized!", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = modifier,
            enabled = enabled && !isUploading,
            shape = shape,
            colors = colors,
            elevation = elevation,
            border = border,
            contentPadding = contentPadding
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (isUploading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Uploading...")
                } else {
                    Text(text)
                }
            }
        }
    }
}
