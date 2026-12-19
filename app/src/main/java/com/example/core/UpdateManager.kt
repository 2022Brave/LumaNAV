package com.example.core

import android.content.Context
import android.app.DownloadManager
import android.os.Environment
import android.content.pm.PackageManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateState(
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val downloadProgress: Int = 0,
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val latestVersion: String? = null,
    val releaseNotes: String = "",
    val apkUrl: String? = null,
    val statusMessage: String = "Not checked yet",
    val updateAvailable: Boolean = false,
    val downloadReady: Boolean = false,
    val latestCode: Int = -1,
    val installing: Boolean = false
)

object UpdateManager {
    private const val RELEASE_API =
        "https://api.github.com/repos/2022Brave/LumaNAV/releases/latest"
    private const val APK_MIME = "application/vnd.android.package-archive"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutableState = MutableStateFlow(AppUpdateState())
    val state: StateFlow<AppUpdateState> = mutableState.asStateFlow()

    private val checkInFlight = java.util.concurrent.atomic.AtomicBoolean(false)

    fun check(context: Context, force: Boolean = false) {
        if (!checkInFlight.compareAndSet(false, true)) return
        scope.launch {
          try {
            refreshDownload(context)
            if (mutableState.value.downloading || mutableState.value.downloadReady || mutableState.value.installing) return@launch
            mutableState.value = mutableState.value.copy(
                checking = true,
                statusMessage = "Checking LumaNAV development updates…"
            )
            val result = runCatching {
                // The personal development channel is checked first. Its raw manifest
                // avoids GitHub API rate limits and is updated after each successful CI build.
                val release = fetchLatestDevelopmentUpdate()
                val tag = release.optString("tag_name").removePrefix("v")
                val latestCode = release.optInt("version_code", -1).takeIf { it > 0 }
                val currentCode = BuildConfig.VERSION_CODE
                val assets = release.optJSONArray("assets")
                var apkUrl: String? = null
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url").takeIf { it.isNotBlank() }
                            break
                        }
                    }
                }
                val latestIsNewer = OtaVersionPolicy.isNewer(latestCode, tag, currentCode, BuildConfig.VERSION_NAME)
                AppUpdateState(
                    currentVersion = BuildConfig.VERSION_NAME,
                    latestVersion = tag,
                    latestCode = latestCode ?: -1,
                    releaseNotes = release.optString("body").ifBlank { "No release notes provided." },
                    apkUrl = apkUrl,
                    updateAvailable = latestIsNewer && apkUrl != null,
                    statusMessage = when {
                        latestIsNewer && apkUrl == null -> "Release $tag exists, but no APK asset was attached."
                        latestIsNewer -> "Development update available"
                        else -> "You're up to date"
                    }
                )
            }
            mutableState.value = result.getOrElse { error ->
                val detail = error.message ?: error.javaClass.simpleName
                android.util.Log.e("LumaNAV-Updater", "Development update check failed", error)
                mutableState.value.copy(statusMessage = "Update check failed: $detail")
            }.copy(checking = false)
          } finally {
            checkInFlight.set(false)
          }
        }
    }

    private fun fetchLatestDevelopmentUpdate(): JSONObject {
        // Raw GitHub files are CDN-cached. A unique query prevents an old manifest
        // from making the app report that it is already up to date.
        val manifestUrl =
            "https://raw.githubusercontent.com/2022Brave/LumaNAV/feature/drive-smart-modules/latest-dev.json?t=${System.currentTimeMillis()}"
        val response = requestGitHubJson(manifestUrl)
        if (response.first == HttpURLConnection.HTTP_OK) {
            val manifest = JSONObject(response.second)
            val versionName = manifest.optString("versionName").ifBlank {
                throw IllegalStateException("Development OTA manifest is missing versionName")
            }
            val apkUrl = manifest.optString("apkUrl")
            val assets = org.json.JSONArray()
            if (apkUrl.isNotBlank()) {
                val assetName = Uri.parse(apkUrl).lastPathSegment?.takeIf { it.endsWith(".apk", true) }
                    ?: "LumaNAV-development-update.apk"
                assets.put(JSONObject().put("name", assetName).put("browser_download_url", apkUrl))
            }
            return JSONObject()
                .put("tag_name", versionName)
                .put("version_code", manifest.optInt("versionCode", -1))
                .put("body", manifest.optString("notes", "Development build"))
                .put("assets", assets)
        }
        if (response.first == HttpURLConnection.HTTP_NOT_FOUND) {
            // Before the first development OTA has been published, retain stable OTA support.
            return fetchLatestRelease()
        }
        throw IllegalStateException(
            "Development manifest request failed: HTTP ${response.first}: ${githubErrorMessage(response.second)}"
        )
    }

    private fun fetchLatestRelease(): JSONObject {
        val latestUrl = "https://api.github.com/repos/2022Brave/LumaNAV/releases/latest"
        val latestResponse = requestGitHubJson(latestUrl)
        if (latestResponse.first == HttpURLConnection.HTTP_OK) {
            return JSONObject(latestResponse.second)
        }
        if (latestResponse.first == HttpURLConnection.HTTP_FORBIDDEN ||
            latestResponse.first == 429
        ) {
            return fetchLatestReleaseManifest()
        }
        if (latestResponse.first != HttpURLConnection.HTTP_NOT_FOUND) {
            throw IllegalStateException("HTTP ${latestResponse.first}: ${githubErrorMessage(latestResponse.second)}")
        }

        val listResponse = requestGitHubJson(
            "https://api.github.com/repos/2022Brave/LumaNAV/releases?per_page=1"
        )
        if (listResponse.first !in 200..299) {
            throw IllegalStateException("HTTP ${listResponse.first}: ${githubErrorMessage(listResponse.second)}")
        }
        val releases = org.json.JSONArray(listResponse.second)
        if (releases.length() == 0) {
            throw IllegalStateException("HTTP 404: No published release found")
        }
        return releases.getJSONObject(0)
    }

    private fun fetchLatestReleaseManifest(): JSONObject {
        val manifestResponse = requestGitHubJson(
            "https://raw.githubusercontent.com/2022Brave/LumaNAV/main/latest.json"
        )
        if (manifestResponse.first !in 200..299) {
            throw IllegalStateException(
                "GitHub API rate limited and raw manifest fallback failed: HTTP ${manifestResponse.first}"
            )
        }
        val manifest = JSONObject(manifestResponse.second)
        val versionName = manifest.optString("versionName").ifBlank {
            throw IllegalStateException("Updater manifest is missing versionName")
        }
        val apkUrl = manifest.optString("apkUrl")
        val assets = org.json.JSONArray()
        if (apkUrl.isNotBlank()) {
            val assetName = Uri.parse(apkUrl).lastPathSegment?.takeIf { it.endsWith(".apk", true) }
                ?: "LumaNAV-update.apk"
            assets.put(JSONObject().put("name", assetName).put("browser_download_url", apkUrl))
        }
        return JSONObject()
            .put("tag_name", versionName)
            .put("version_code", manifest.optInt("versionCode", -1))
            .put("body", manifest.optString("notes", "No release notes provided."))
            .put("assets", assets)
    }

    private fun requestGitHubJson(endpoint: String): Pair<Int, String> {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 12_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "LumaNAV-Android")
            setRequestProperty("Cache-Control", "no-cache, no-store, max-age=0")
            setRequestProperty("Pragma", "no-cache")
        }
        return try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            code to body
        } finally {
            connection.disconnect()
        }
    }

    private fun githubErrorMessage(body: String): String {
        if (body.isBlank()) return "GitHub did not provide an error description"
        return runCatching { JSONObject(body).optString("message").ifBlank { body.take(180) } }
            .getOrDefault(body.take(180))
    }

    private fun preferences(context: Context) = context.getSharedPreferences("lumanav_ota_download", Context.MODE_PRIVATE)
    private fun manager(context: Context) = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    private fun downloadFile(context: Context, name: String): File? {
        if (!name.matches(Regex("lumanav-[0-9]+[.]apk"))) return null
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return null
        return File(File(dir, "lumanav-updates"), name)
    }

    /** Called from the resumed activity only. Android owns the transfer even with the screen off. */
    suspend fun refreshDownload(context: Context) = withContext(Dispatchers.IO) { refreshStoredDownload(context.applicationContext) }

    @Synchronized
    private fun refreshStoredDownload(context: Context) {
        // Do not change the tracked file or reset the UI while the installer request owns it.
        if (mutableState.value.installing) return
        val prefs = preferences(context)
        val id = prefs.getLong("id", -1L)
        if (id < 0L) return
        val code = prefs.getInt("code", -1)
        val version = prefs.getString("version", null)
        if (OtaVersionPolicy.isObsolete(code, version, BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)) {
            runCatching { manager(context).remove(id) }
            prefs.edit().clear().apply()
            mutableState.value = AppUpdateState()
            return
        }
        val filename = prefs.getString("file", "").orEmpty()
        val snapshot = mutableState.value.copy(
            latestVersion = version, latestCode = code,
            releaseNotes = prefs.getString("notes", "").orEmpty(),
            apkUrl = prefs.getString("url", null), updateAvailable = true, checking = false
        )
        val reading = runCatching {
            // A null/throwing provider is not proof that the persisted request disappeared.
            val cursor = manager(context).query(DownloadManager.Query().setFilterById(id))
                ?: error("Download provider temporarily unavailable")
            cursor.use {
                if (!it.moveToFirst()) return@use TransferReading(OtaTransferObservation.MISSING)
                val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val bytes = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                val observation = when (status) {
                    DownloadManager.STATUS_SUCCESSFUL -> OtaTransferObservation.COMPLETE
                    DownloadManager.STATUS_FAILED -> OtaTransferObservation.FAILED
                    DownloadManager.STATUS_PAUSED -> OtaTransferObservation.PAUSED
                    DownloadManager.STATUS_PENDING, DownloadManager.STATUS_RUNNING -> OtaTransferObservation.ACTIVE
                    else -> OtaTransferObservation.UNAVAILABLE
                }
                val reason = if (observation == OtaTransferObservation.FAILED)
                    it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)) else null
                val fileBytes = if (observation == OtaTransferObservation.COMPLETE) {
                    val file = downloadFile(context, filename)
                    // A valid destination may temporarily be inaccessible during storage recovery.
                    if (file == null && filename.matches(Regex("lumanav-[0-9]+[.]apk"))) {
                        return@use TransferReading(OtaTransferObservation.UNAVAILABLE)
                    }
                    if (file?.isFile == true) file.length() else 0L
                } else 0L
                TransferReading(observation, bytes, total, fileBytes, reason)
            }
        }.getOrElse {
            android.util.Log.w("LumaNAV-Updater", "Download status query failed", it)
            TransferReading(OtaTransferObservation.UNAVAILABLE)
        }
        applyTransferState(context, id, snapshot, reading.observation, reading.bytes,
            reading.total, reading.fileBytes, reading.reason)
    }

    private data class TransferReading(
        val observation: OtaTransferObservation,
        val bytes: Long = 0L,
        val total: Long = -1L,
        val fileBytes: Long = 0L,
        val reason: Int? = null
    )

    // All calls run under refreshStoredDownload's monitor on the IO dispatcher.
    private fun applyTransferState(
        context: Context, id: Long, snapshot: AppUpdateState, observation: OtaTransferObservation,
        bytes: Long = 0L, total: Long = -1L, fileBytes: Long = 0L, reason: Int? = null
    ) {
        val previous = mutableState.value
        val sameRelease = previous.latestCode == snapshot.latestCode &&
            previous.latestVersion == snapshot.latestVersion && previous.apkUrl == snapshot.apkUrl
        val result = OtaDownloadPolicy.evaluate(observation, bytes, total, fileBytes,
            previousProgress = if (sameRelease) previous.downloadProgress else 0, failureReason = reason)
        if (!result.keepRequest) {
            runCatching { manager(context).remove(id) }
            preferences(context).edit().clear().apply()
        }
        mutableState.value = snapshot.copy(
            downloading = result.downloading, downloadReady = result.ready,
            downloadProgress = result.progress, statusMessage = result.message
        )
    }

    @Synchronized
    fun downloadAndInstall(context: Context) {
        val app = context.applicationContext
        val snapshot = mutableState.value
        if (checkInFlight.get() || snapshot.checking || snapshot.downloading || snapshot.installing) return
        if (snapshot.downloadReady) {
            mutableState.value = snapshot.copy(installing = true, statusMessage = "Verifying update…")
            scope.launch {
                try {
                    installDownloaded(app)
                } finally {
                    synchronized(this@UpdateManager) {
                        mutableState.value = mutableState.value.copy(installing = false)
                    }
                }
            }
            return
        }
        val url = snapshot.apkUrl ?: return
        val version = snapshot.latestVersion ?: return
        if (!snapshot.updateAvailable) return
        mutableState.value = snapshot.copy(downloading = true, downloadProgress = 0,
            downloadReady = false, statusMessage = "Queuing background download")
        scope.launch {
            runCatching {
                val uri = Uri.parse(url)
                require(uri.scheme == "https" && uri.host == "github.com" &&
                    uri.path.orEmpty().startsWith("/2022Brave/LumaNAV/releases/download/")) {
                    "Unexpected update source"
                }
                val prefs = preferences(app)
                val existing = prefs.getLong("id", -1L)
                if (existing >= 0L) {
                    refreshStoredDownload(app)
                    return@launch
                }
                val filename = "lumanav-${System.currentTimeMillis()}.apk"
                val file = downloadFile(app, filename) ?: error("Update storage unavailable")
                check(file.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
                val request = DownloadManager.Request(uri)
                    .setTitle("LumaNAV $version")
                    .setDescription("Software update")
                    .setMimeType(APK_MIME)
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalFilesDir(app, Environment.DIRECTORY_DOWNLOADS, "lumanav-updates/$filename")
                val id = manager(app).enqueue(request)
                if (!prefs.edit().putLong("id", id).putString("version", version)
                        .putInt("code", snapshot.latestCode).putString("url", url)
                        .putString("notes", snapshot.releaseNotes).putString("file", filename).commit()) {
                    manager(app).remove(id)
                    error("Could not save download information")
                }
                refreshStoredDownload(app)
            }.onFailure { error ->
                mutableState.value = snapshot.copy(downloading = false, downloadReady = false,
                    statusMessage = "Download failed: ${error.message ?: "unknown error"}")
            }
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun installDownloaded(context: Context) {
        val prefs = preferences(context)
        val file = downloadFile(context, prefs.getString("file", "").orEmpty())
        val pm = context.packageManager
        val result = runCatching {
            require(file?.isFile == true && file.length() > 0L) { "Downloaded file missing or empty" }
            val apk = requireNotNull(file)
            val archive = pm.getPackageArchiveInfo(apk.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
                ?: error("Invalid APK")
            val installed = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            require(archive.packageName == context.packageName && archive.longVersionCode > installed.longVersionCode &&
                (prefs.getInt("code", -1) <= 0 || archive.longVersionCode == prefs.getInt("code", -1).toLong())) {
                "Unexpected APK package or version"
            }
            val installedSigners = installed.signingInfo?.apkContentsSigners?.toSet().orEmpty()
            val archiveSigners = archive.signingInfo?.apkContentsSigners?.toSet().orEmpty()
            require(installedSigners.isNotEmpty() && installedSigners == archiveSigners) { "Signing certificate mismatch" }
            apk
        }
        if (result.isFailure) {
            val id = prefs.getLong("id", -1L)
            if (id >= 0L) runCatching { manager(context).remove(id) }
            prefs.edit().clear().apply()
            mutableState.value = mutableState.value.copy(downloadReady = false, downloading = false,
                downloadProgress = 0, statusMessage = "Update verification failed · retry")
            return
        }
        withContext(Dispatchers.Main) {
            runCatching {
                if (!pm.canRequestPackageInstalls()) {
                    mutableState.value = mutableState.value.copy(statusMessage = "Allow installation, then tap Install update again")
                    context.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } else {
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", result.getOrThrow())
                    context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, APK_MIME)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }.onFailure {
                mutableState.value = mutableState.value.copy(statusMessage = "Could not open installer · retry")
            }
        }
    }
}
