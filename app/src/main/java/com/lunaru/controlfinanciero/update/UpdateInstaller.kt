package com.lunaru.controlfinanciero.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Downloads the new APK and installs it through Android's [PackageInstaller].
 *
 * No FileProvider is required: the APK bytes are streamed directly from the app's
 * cache into an install session. On Android 8+ the user must grant the app permission
 * to install unknown apps once ([canInstall]/[needsInstallPermission]).
 */
object UpdateInstaller {

    private const val TAG = "UpdateInstaller"
    const val ACTION_INSTALL_RESULT = "com.lunaru.controlfinanciero.INSTALL_RESULT"

    /** True when the OS requires the user to allow installing unknown apps (API 26+). */
    fun needsInstallPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return !context.packageManager.canRequestPackageInstalls()
    }

    /** Downloads [apkUrl] into the app cache, reporting progress in the `0f..1f` range. */
    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (Float) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val outputFile = File(dir, "update.apk")
        if (outputFile.exists()) outputFile.delete()

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "ControlFinanciero-Updater")
            }

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("Descarga falló: HTTP ${connection.responseCode}")
            }

            val totalBytes = connection.contentLengthLong
            connection.inputStream.use { input ->
                FileOutputStream(outputFile).use { output ->
                    val buffer = ByteArray(8 * 1024)
                    var downloaded = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0) {
                            onProgress((downloaded.toFloat() / totalBytes).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            outputFile
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Opens an install session for [apkFile] and commits it. Android shows its standard
     * install-confirmation UI; the result is delivered to [InstallResultReceiver].
     */
    fun install(context: Context, apkFile: File) {
        val packageInstaller = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(
            PackageInstaller.SessionParams.MODE_FULL_INSTALL,
        ).apply {
            setAppPackageName(context.packageName)
        }

        val sessionId = packageInstaller.createSession(params)
        val session = packageInstaller.openSession(sessionId)

        try {
            session.openWrite("base.apk", 0, apkFile.length()).use { output ->
                FileInputStream(apkFile).use { input ->
                    input.copyTo(output)
                }
                session.fsync(output)
            }

            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val intent = Intent(context, InstallResultReceiver::class.java).apply {
                action = ACTION_INSTALL_RESULT
            }
            val pendingIntent = PendingIntent.getBroadcast(context, sessionId, intent, flags)

            session.commit(pendingIntent.intentSender)
            Log.d(TAG, "Sesión de instalación $sessionId confirmada")
        } catch (e: Exception) {
            Log.e(TAG, "Error instalando el APK", e)
            session.abandon()
            throw e
        } finally {
            session.close()
        }
    }
}
