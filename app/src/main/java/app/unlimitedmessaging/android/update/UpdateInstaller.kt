package app.unlimitedmessaging.android.update

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.util.Log
import androidx.core.content.FileProvider
import app.unlimitedmessaging.android.R
import app.unlimitedmessaging.android.analytics.Telemetry
import app.unlimitedmessaging.android.analytics.UpdateLinkSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Locale

/** Where a download started from the update card is. */
sealed interface UpdateDownload {
    data object Idle : UpdateDownload

    /** [percent] is null until the server has sent the size. */
    data class Running(val percent: Int?) : UpdateDownload
}

/**
 * Downloads the new APK with the system's DownloadManager (into the app's
 * own folder: no storage permission) and hands it to Android's installer,
 * which asks the user to confirm, and the first time to allow installs from
 * this app. Anything that goes wrong falls back to the website's download
 * page in the browser, which has the same APK and walks through installing
 * it by hand.
 */
class UpdateInstaller(context: Context, private val telemetry: Telemetry) {
    private val appContext = context.applicationContext
    private val downloads = appContext.getSystemService(DownloadManager::class.java)

    private val _state = MutableStateFlow<UpdateDownload>(UpdateDownload.Idle)
    val state: StateFlow<UpdateDownload> = _state.asStateFlow()

    suspend fun downloadAndInstall(update: AvailableUpdate) {
        if (_state.value is UpdateDownload.Running) return
        _state.value = UpdateDownload.Running(null)
        try {
            val uri = download(update)
            if (uri == null) openInBrowser(update) else install(uri, update)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "in-app update failed: ${e.javaClass.simpleName}")
            openInBrowser(update)
        } finally {
            _state.value = UpdateDownload.Idle
        }
    }

    /** The downloaded APK, or null when the download failed. */
    private suspend fun download(update: AvailableUpdate): Uri? {
        val folder = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return null
        // Earlier APKs are useless once installed.
        folder.listFiles { file -> file.name.endsWith(".apk") }?.forEach(File::delete)
        val file = File(folder, "unlimited-messaging-${update.versionName}.apk")
        val request = DownloadManager.Request(Uri.parse(update.apkUrl))
            .setTitle(appContext.getString(R.string.update_download_title, update.versionName))
            .setMimeType(APK_MIME)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .setDestinationUri(Uri.fromFile(file))
        val id = downloads.enqueue(request)
        try {
            while (true) {
                downloads.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
                    if (!cursor.moveToFirst()) return null
                    when (cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                        DownloadManager.STATUS_SUCCESSFUL -> {
                            if (!isThisApp(file)) return null
                            return FileProvider.getUriForFile(appContext, "${appContext.packageName}.updates", file)
                        }
                        DownloadManager.STATUS_FAILED -> return null
                        else -> {
                            val done = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                            val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                            _state.value = UpdateDownload.Running(if (total > 0) (done * 100 / total).toInt() else null)
                        }
                    }
                }
                delay(POLL_MS)
            }
        } catch (e: CancellationException) {
            downloads.remove(id)
            throw e
        }
    }

    /**
     * Whether the file is an APK of this very app. Android then refuses it
     * unless it carries the same signature; an APK of another package would
     * be offered as a new app, under our name in the notification.
     */
    private fun isThisApp(file: File): Boolean {
        val found = appContext.packageManager.getPackageArchiveInfo(file.path, 0)?.packageName
        if (found != appContext.packageName) Log.w(TAG, "downloaded file is not this app: $found")
        return found == appContext.packageName
    }

    private fun install(apk: Uri, update: AvailableUpdate) {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(apk, APK_MIME)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            appContext.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            openInBrowser(update)
        }
    }

    private fun openInBrowser(update: AvailableUpdate) {
        try {
            val page = Uri.parse(DownloadPage.url(Locale.getDefault().language))
            appContext.startActivity(Intent(Intent.ACTION_VIEW, page).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            telemetry.updateLinkOpened(UpdateLinkSource.INSTALL_FALLBACK, update.versionName)
        } catch (_: ActivityNotFoundException) {
        }
    }

    private companion object {
        const val TAG = "UpdateInstaller"
        const val APK_MIME = "application/vnd.android.package-archive"
        const val POLL_MS = 500L
    }
}
