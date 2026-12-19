package org.snapbill.app.service

import android.content.Context
import org.json.JSONObject
import org.snapbill.app.BuildConfig
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

data class UpdateInfo(
    val version: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val assetName: String,
    val size: Long
)

sealed class UpdateCheckResult {
    data class UpToDate(val latestVersion: String) : UpdateCheckResult()
    data class Available(val info: UpdateInfo) : UpdateCheckResult()
}

object UpdateService {

    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/wlt18779784787/SnapBill/releases/latest"
    private const val CONNECT_TIMEOUT = 15_000
    private const val READ_TIMEOUT = 120_000
    private const val MAX_REDIRECTS = 5

    fun checkLatest(currentVersion: String): UpdateCheckResult {
        val json = getJson(LATEST_RELEASE_URL)
        val tag = json.optString("tag_name").trim()
        val version = tag.removePrefix("v").removePrefix("V")
        if (version.isBlank()) throw IOException("没有找到可用的版本信息")

        if (compareVersions(version, currentVersion) <= 0) {
            return UpdateCheckResult.UpToDate(version)
        }

        var downloadUrl = ""
        var assetName = ""
        var size = 0L
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    downloadUrl = asset.optString("browser_download_url")
                    assetName = name
                    size = asset.optLong("size")
                    break
                }
            }
        }
        if (downloadUrl.isBlank()) {
            throw IOException("新版本 $version 还没有可下载的安装包")
        }
        return UpdateCheckResult.Available(
            UpdateInfo(
                version = version,
                releaseNotes = json.optString("body").trim(),
                downloadUrl = downloadUrl,
                assetName = assetName,
                size = size
            )
        )
    }

    fun downloadApk(
        context: Context,
        info: UpdateInfo,
        onProgress: (Int) -> Unit
    ): File {
        val dir = File(context.filesDir, "updates").apply { mkdirs() }
        val safeVersion = info.version.replace(Regex("[^0-9A-Za-z._-]"), "_")
        val target = File(dir, "miaojii-$safeVersion.apk")
        val temp = File(dir, "miaojii-$safeVersion.apk.part")

        var conn: HttpURLConnection? = null
        try {
            conn = openConnection(info.downloadUrl)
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
            if (total > 0 && downloaded < total) throw IOException("安装包下载不完整，请重试")

            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            onProgress(100)
            return target
        } catch (e: IOException) {
            temp.delete()
            throw e
        } catch (e: Exception) {
            temp.delete()
            throw IOException("下载失败：${e.message ?: "未知错误"}")
        } finally {
            conn?.disconnect()
        }
    }

    fun compareVersions(a: String, b: String): Int {
        val pa = Regex("\\d+").findAll(a).map { it.value.toIntOrNull() ?: 0 }.toList()
        val pb = Regex("\\d+").findAll(b).map { it.value.toIntOrNull() ?: 0 }.toList()
        val count = maxOf(pa.size, pb.size)
        for (i in 0 until count) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    private fun getJson(url: String): JSONObject {
        val conn = openConnection(url)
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
            throw IOException("检查更新失败：${e.message ?: "未知错误"}")
        } finally {
            conn.disconnect()
        }
    }

    private fun openConnection(url: String): HttpURLConnection {
        var current = try {
            URL(url)
        } catch (e: Exception) {
            throw IOException("地址不正确")
        }
        repeat(MAX_REDIRECTS + 1) {
            val conn = try {
                current.openConnection() as HttpURLConnection
            } catch (e: Exception) {
                throw IOException("网络连接失败，请检查网络")
            }
            conn.instanceFollowRedirects = false
            conn.requestMethod = "GET"
            conn.connectTimeout = CONNECT_TIMEOUT
            conn.readTimeout = READ_TIMEOUT
            conn.setRequestProperty("User-Agent", "Miaojii-Android/${BuildConfig.VERSION_NAME}")
            conn.setRequestProperty("Accept", "application/vnd.github+json")

            val code = try {
                conn.responseCode
            } catch (e: SocketTimeoutException) {
                conn.disconnect()
                throw IOException("请求超时，请检查网络")
            } catch (e: UnknownHostException) {
                conn.disconnect()
                throw IOException("网络连接失败，请检查网络")
            } catch (e: IOException) {
                conn.disconnect()
                throw IOException("网络连接失败，请检查网络")
            }

            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) throw IOException("下载地址重定向异常")
                current = try {
                    URL(current, location)
                } catch (e: Exception) {
                    throw IOException("下载地址不正确")
                }
            } else {
                return conn
            }
        }
        throw IOException("下载地址重定向次数过多")
    }
}
