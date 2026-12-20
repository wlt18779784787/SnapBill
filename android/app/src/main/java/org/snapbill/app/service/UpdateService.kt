package org.snapbill.app.service

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import org.json.JSONObject
import org.snapbill.app.BuildConfig
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.security.MessageDigest

data class UpdateInfo(
    val version: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val assetName: String,
    val size: Long,
    val sha256: String = "",
    val downloadUrls: List<String> = emptyList()
)

sealed class UpdateCheckResult {
    data class UpToDate(val latestVersion: String) : UpdateCheckResult()
    data class Available(val info: UpdateInfo) : UpdateCheckResult()
}

object UpdateService {

    private const val REPO = "wlt18779784787/SnapBill"
    private const val UPDATE_BRANCH = "update-channel"
    private const val API_LATEST_URL =
        "https://api.github.com/repos/$REPO/releases/latest"
    private const val RAW_MANIFEST_URL =
        "https://raw.githubusercontent.com/$REPO/$UPDATE_BRANCH/latest.json"
    private const val PAGES_MANIFEST_URL =
        "https://wlt18779784787.github.io/SnapBill/latest.json"
    private const val RAW_BASE_URL =
        "https://raw.githubusercontent.com/$REPO/$UPDATE_BRANCH"
    private const val PAGES_BASE_URL =
        "https://wlt18779784787.github.io/SnapBill"
    private const val RELEASE_DOWNLOAD_BASE =
        "https://github.com/$REPO/releases/download"

    private val CHECK_URLS = listOf(
        RAW_MANIFEST_URL,
        API_LATEST_URL,
        PAGES_MANIFEST_URL
    )

    private const val CHECK_CONNECT_TIMEOUT = 7_000
    private const val CHECK_READ_TIMEOUT = 20_000
    private const val DOWNLOAD_CONNECT_TIMEOUT = 15_000
    private const val DOWNLOAD_READ_TIMEOUT = 120_000
    private const val MAX_REDIRECTS = 5

    fun checkLatest(currentVersion: String): UpdateCheckResult {
        var lastError: IOException? = null
        for (url in CHECK_URLS) {
            try {
                val json = getJson(url, CHECK_CONNECT_TIMEOUT, CHECK_READ_TIMEOUT)
                return parseLatest(json, currentVersion)
            } catch (e: IOException) {
                lastError = e
            }
        }
        throw lastError ?: IOException("检查更新失败，请稍后重试")
    }

    fun downloadApk(
        context: Context,
        info: UpdateInfo,
        onProgress: (Int) -> Unit
    ): File {
        val urls = mergeUrls(
            info.downloadUrls,
            listOf(info.downloadUrl)
        )
        if (urls.isEmpty()) throw IOException("没有可用的下载地址")

        val dir = File(context.filesDir, "updates").apply { mkdirs() }
        val safeVersion = info.version.replace(Regex("[^0-9A-Za-z._-]"), "_")
        val target = File(dir, "miaojii-$safeVersion.apk")
        val temp = File(dir, "miaojii-$safeVersion.apk.part")

        var lastError: IOException? = null
        for (url in urls) {
            try {
                onProgress(0)
                downloadFromUrl(url, temp, info, onProgress)
                verifyDownloadedApk(context, temp)
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
                onProgress(100)
                return target
            } catch (e: IOException) {
                temp.delete()
                lastError = e
            } catch (e: Exception) {
                temp.delete()
                lastError = IOException("下载失败：${e.message ?: "未知错误"}", e)
            }
        }
        throw lastError ?: IOException("下载失败，请稍后重试")
    }

    private fun parseLatest(
        json: JSONObject,
        currentVersion: String
    ): UpdateCheckResult =
        if (json.has("tag_name")) {
            parseGitHubRelease(json, currentVersion)
        } else {
            parseMirrorManifest(json, currentVersion)
        }

    private fun parseGitHubRelease(
        json: JSONObject,
        currentVersion: String
    ): UpdateCheckResult {
        val tag = json.optString("tag_name").trim()
        val version = tag.removePrefix("v").removePrefix("V")
        if (version.isBlank()) throw IOException("没有找到可用的版本信息")
        if (compareVersions(version, currentVersion) <= 0) {
            return UpdateCheckResult.UpToDate(version)
        }

        var assetName = ""
        var browserUrl = ""
        var assetApiUrl = ""
        var size = 0L
        var sha256 = ""
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                val name = asset.optString("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    assetName = name
                    browserUrl = asset.optString("browser_download_url").trim()
                    assetApiUrl = asset.optString("url").trim()
                    size = asset.optLong("size")
                    sha256 = normalizeSha256(asset.optString("digest"))
                    break
                }
            }
        }
        if (assetName.isBlank() && browserUrl.isBlank()) {
            throw IOException("新版本 $version 还没有可下载的安装包")
        }
        if (assetName.isBlank()) {
            assetName = browserUrl.substringAfterLast('/').substringBefore('?')
        }
        val constructed = buildStandardDownloadUrls(tag, version, assetName)
        val mirrorUrls = constructed.take(2)
        val fallbackBrowser = browserUrl.ifBlank { constructed.last() }
        val downloadUrls = mergeUrls(
            mirrorUrls,
            listOf(assetApiUrl, fallbackBrowser)
        )
        return UpdateCheckResult.Available(
            UpdateInfo(
                version = version,
                releaseNotes = json.optString("body").trim(),
                downloadUrl = downloadUrls.firstOrNull().orEmpty(),
                assetName = assetName,
                size = size,
                sha256 = sha256,
                downloadUrls = downloadUrls
            )
        )
    }

    private fun parseMirrorManifest(
        json: JSONObject,
        currentVersion: String
    ): UpdateCheckResult {
        val version = json.optString("version").trim()
            .ifBlank { json.optString("tag").trim().removePrefix("v").removePrefix("V") }
        if (version.isBlank()) throw IOException("没有找到可用的版本信息")
        if (compareVersions(version, currentVersion) <= 0) {
            return UpdateCheckResult.UpToDate(version)
        }

        val tag = json.optString("tag").trim().ifBlank { "v$version" }
        val assetName = json.optString("assetName").trim()
            .ifBlank { "miaojii-v$version.apk" }
        val declaredUrls = mutableListOf<String>()
        val urls = json.optJSONArray("downloadUrls")
        if (urls != null) {
            for (index in 0 until urls.length()) {
                val value = urls.optString(index).trim()
                if (value.isNotBlank()) declaredUrls += value
            }
        }
        val mirrorUrls = declaredUrls.filter(::isMirrorUrl)
        val nonMirrorUrls = declaredUrls.filterNot(::isMirrorUrl)
        val assetApiUrl = json.optString("assetApiUrl").trim()
        val constructed = buildStandardDownloadUrls(tag, version, assetName)
        val downloadUrls = mergeUrls(
            mirrorUrls.ifEmpty { constructed.take(2) },
            listOf(assetApiUrl),
            nonMirrorUrls
        )
        if (downloadUrls.isEmpty()) {
            throw IOException("新版本 $version 还没有可下载的安装包")
        }
        return UpdateCheckResult.Available(
            UpdateInfo(
                version = version,
                releaseNotes = json.optString("releaseNotes").trim()
                    .ifBlank { json.optString("body").trim() },
                downloadUrl = downloadUrls.first(),
                assetName = assetName,
                size = json.optLong("size"),
                sha256 = normalizeSha256(json.optString("sha256")),
                downloadUrls = downloadUrls
            )
        )
    }

    private fun buildStandardDownloadUrls(
        tag: String,
        version: String,
        assetName: String
    ): List<String> {
        val normalizedTag = if (tag.startsWith("v", ignoreCase = true)) tag else "v$version"
        val encodedName = URLEncoder.encode(assetName, "UTF-8").replace("+", "%20")
        return listOf(
            "$RAW_BASE_URL/$encodedName",
            "$PAGES_BASE_URL/$encodedName",
            "$RELEASE_DOWNLOAD_BASE/$normalizedTag/$encodedName"
        )
    }

    private fun downloadFromUrl(
        url: String,
        temp: File,
        info: UpdateInfo,
        onProgress: (Int) -> Unit
    ) {
        temp.delete()
        var conn: HttpURLConnection? = null
        try {
            val accept = if (isGitHubAssetApiUrl(url)) {
                "application/octet-stream"
            } else {
                "*/*"
            }
            conn = openConnection(
                url,
                accept = accept,
                connectTimeout = DOWNLOAD_CONNECT_TIMEOUT,
                readTimeout = DOWNLOAD_READ_TIMEOUT
            )
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("下载失败（HTTP $code）")

            val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.size
            var downloaded = 0L
            var lastPercent = -1
            conn.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0) {
                            val percent = (downloaded * 100 / total).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                }
            }

            if (downloaded <= 0) throw IOException("下载的安装包为空，请重试")
            if (total > 0 && downloaded < total) {
                throw IOException("安装包下载不完整，请重试")
            }
            if (info.sha256.isNotBlank() &&
                !sha256(temp).equals(info.sha256, ignoreCase = true)
            ) {
                throw IOException("安装包校验失败，请重试")
            }
        } catch (e: SocketTimeoutException) {
            throw IOException("下载超时，请重试", e)
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            throw IOException("下载失败：${e.message ?: "未知错误"}", e)
        } finally {
            conn?.disconnect()
            if (!temp.exists() || temp.length() == 0L) temp.delete()
        }
    }

    private fun verifyDownloadedApk(context: Context, file: File) {
        val packageManager = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val current = packageInfo(packageManager, context.packageName, flags)
        val archive = packageArchiveInfo(packageManager, file.absolutePath, flags)
        if (archive == null || archive.packageName != context.packageName) {
            throw IOException("安装包内容异常，已取消更新")
        }
        val currentSigners = signingDigests(current)
        val archiveSigners = signingDigests(archive)
        if (currentSigners.isEmpty() || currentSigners != archiveSigners) {
            throw IOException("安装包签名校验失败，已取消更新")
        }
    }

    @Suppress("DEPRECATION")
    private fun packageInfo(
        packageManager: PackageManager,
        packageName: String,
        flags: Int
    ): PackageInfo = packageManager.getPackageInfo(packageName, flags)

    @Suppress("DEPRECATION")
    private fun packageArchiveInfo(
        packageManager: PackageManager,
        path: String,
        flags: Int
    ): PackageInfo? = packageManager.getPackageArchiveInfo(path, flags)

    @Suppress("DEPRECATION")
    private fun signingDigests(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            info.signatures
        }
        return signatures.orEmpty().map { sha256(it.toByteArray()) }.toSet()
    }

    fun compareVersions(a: String, b: String): Int {
        val pa = Regex("\\d+").findAll(a).map { it.value.toIntOrNull() ?: 0 }.toList()
        val pb = Regex("\\d+").findAll(b).map { it.value.toIntOrNull() ?: 0 }.toList()
        val count = maxOf(pa.size, pb.size)
        for (index in 0 until count) {
            val x = pa.getOrElse(index) { 0 }
            val y = pb.getOrElse(index) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    private fun getJson(
        url: String,
        connectTimeout: Int,
        readTimeout: Int
    ): JSONObject {
        val conn = openConnection(
            url,
            accept = "application/json, application/vnd.github+json",
            connectTimeout = connectTimeout,
            readTimeout = readTimeout
        )
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val serverMsg = runCatching { JSONObject(text).optString("message") }.getOrDefault("")
                throw IOException(
                    when {
                        code == 403 && serverMsg.contains("rate limit", ignoreCase = true) ->
                            "检查更新太频繁，请稍后再试"
                        code == 404 -> "没有找到发布版本"
                        serverMsg.isNotBlank() -> "检查更新失败：$serverMsg"
                        else -> "检查更新失败（HTTP $code）"
                    }
                )
            }
            return runCatching { JSONObject(text) }
                .getOrElse { throw IOException("检查更新失败：返回数据异常") }
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            throw IOException("检查更新失败：${e.message ?: "未知错误"}", e)
        } finally {
            conn.disconnect()
        }
    }

    private fun openConnection(
        url: String,
        accept: String,
        connectTimeout: Int,
        readTimeout: Int
    ): HttpURLConnection {
        var current = try {
            URL(url)
        } catch (e: Exception) {
            throw IOException("地址不正确", e)
        }
        repeat(MAX_REDIRECTS + 1) {
            val conn = try {
                current.openConnection() as HttpURLConnection
            } catch (e: Exception) {
                throw IOException("网络连接失败，请检查网络", e)
            }
            conn.instanceFollowRedirects = false
            conn.requestMethod = "GET"
            conn.connectTimeout = connectTimeout
            conn.readTimeout = readTimeout
            conn.setRequestProperty("User-Agent", "Miaojii-Android/${BuildConfig.VERSION_NAME}")
            conn.setRequestProperty("Accept", accept)

            val code = try {
                conn.responseCode
            } catch (e: SocketTimeoutException) {
                conn.disconnect()
                throw IOException("请求超时，请检查网络", e)
            } catch (e: UnknownHostException) {
                conn.disconnect()
                throw IOException("网络连接失败，请检查网络", e)
            } catch (e: IOException) {
                conn.disconnect()
                throw IOException("网络连接失败，请检查网络", e)
            }

            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) throw IOException("下载地址重定向异常")
                current = try {
                    URL(current, location)
                } catch (e: Exception) {
                    throw IOException("下载地址不正确", e)
                }
            } else {
                return conn
            }
        }
        throw IOException("下载地址重定向次数过多")
    }

    private fun mergeUrls(vararg groups: List<String>): List<String> =
        groups.flatMap { group ->
            group.map { it.trim() }
        }.filter { it.startsWith("https://") }.distinct()

    private fun isMirrorUrl(url: String): Boolean =
        url.startsWith("https://raw.githubusercontent.com/") ||
            url.startsWith("https://wlt18779784787.github.io/")

    private fun isGitHubAssetApiUrl(url: String): Boolean =
        url.startsWith("https://api.github.com/") && url.contains("/releases/assets/")

    private fun normalizeSha256(value: String): String {
        val clean = value.trim().lowercase().removePrefix("sha256:")
        return if (clean.matches(Regex("[0-9a-f]{64}"))) clean else ""
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().toHex()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).toHex()

    private fun ByteArray.toHex(): String =
        joinToString("") { byte -> (byte.toInt() and 0xff).toString(16).padStart(2, '0') }
}
