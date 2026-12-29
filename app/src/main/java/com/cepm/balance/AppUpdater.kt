package com.cepm.balance

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

object AppUpdater {

    const val REPO_SLUG = "SamRollins/cepm-widget"
    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/$REPO_SLUG/releases/latest"
    private const val RELEASES_URL =
        "https://api.github.com/repos/$REPO_SLUG/releases?per_page=30"
    private const val USER_AGENT = "cepm-balance-widget-android"
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val MAX_REDIRECTS = 5

    private val EXECUTOR: ExecutorService = Executors.newSingleThreadExecutor()
    private val MAIN = Handler(Looper.getMainLooper())

    class ReleaseInfo(
        val tagName: String,
        val name: String,
        val body: String,
        val htmlUrl: String,
        val apkName: String,
        val apkUrl: String,
        val apkSize: Long
    )

    interface CheckCallback {
        fun onResult(release: ReleaseInfo, updateAvailable: Boolean)
        fun onError(message: String)
    }

    interface DownloadCallback {
        fun onProgress(percent: Int, downloadedBytes: Long, totalBytes: Long)
        fun onComplete(apkFile: File)
        fun onError(message: String)
    }

    fun getInstalledVersionName(context: Context): String {
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.versionName ?: "1.0"
        } catch (e: Exception) {
            "1.0"
        }
    }

    fun checkForUpdate(context: Context, includeBeta: Boolean, callback: CheckCallback) {
        val currentVersion = getInstalledVersionName(context)
        // La casilla Beta de Actualizaciones decide si se miran también las betas.
        val betaChannel = includeBeta
        EXECUTOR.execute {
            var conn: HttpURLConnection? = null
            try {
                conn = openWithRedirects(if (betaChannel) RELEASES_URL else LATEST_RELEASE_URL, true)
                val code = conn.responseCode
                if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                    MAIN.post { callback.onError("Aún no hay releases publicadas en GitHub.") }
                    return@execute
                }
                if (code < 200 || code >= 300) {
                    MAIN.post { callback.onError("GitHub respondió con código $code.") }
                    return@execute
                }

                val jsonText = readStream(conn.inputStream)
                val info: ReleaseInfo
                if (betaChannel) {
                    val releases = JSONArray(jsonText)
                    var best: ReleaseInfo? = null
                    for (i in 0 until releases.length()) {
                        val json = releases.optJSONObject(i) ?: continue
                        if (json.optBoolean("draft", false)) continue
                        val candidate = parseRelease(json)
                        if (candidate.tagName.isEmpty()) continue
                        if (best == null || isNewerVersion(candidate.tagName, best.tagName)) {
                            best = candidate
                        }
                    }
                    if (best == null) {
                        MAIN.post { callback.onError("Aún no hay releases publicadas en GitHub.") }
                        return@execute
                    }
                    info = best
                } else {
                    info = parseRelease(JSONObject(jsonText))
                }
                val available = isNewerVersion(info.tagName, currentVersion)
                MAIN.post { callback.onResult(info, available) }
            } catch (e: Exception) {
                val msg = if (!e.message.isNullOrEmpty()) e.message!! else "No se pudo verificar actualizaciones."
                MAIN.post { callback.onError(msg) }
            } finally {
                conn?.disconnect()
            }
        }
    }

    private fun parseRelease(json: JSONObject): ReleaseInfo {
        val tagName = json.optString("tag_name", "").trim()
        val name = json.optString("name", tagName).trim()
        val body = json.optString("body", "").trim()
        val htmlUrl = json.optString("html_url", "")

        var apkName = ""
        var apkUrl = ""
        var apkSize = -1L

        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val assetName = asset.optString("name", "")
                if (assetName.lowercase().endsWith(".apk")) {
                    apkName = assetName
                    apkUrl = asset.optString("browser_download_url", "")
                    apkSize = asset.optLong("size", -1L)
                    break
                }
            }
        }

        return ReleaseInfo(tagName, name, body, htmlUrl, apkName, apkUrl, apkSize)
    }

    /**
     * Convierte las notas de la release (Markdown) en texto limpio para la app.
     */
    fun formatReleaseNotes(body: String?): String {
        if (body == null) return ""
        val normalized = body.replace("\r\n", "\n").replace("\r", "\n")
        val out = StringBuilder()
        for (line in normalized.split("\n")) {
            var clean = line.trim()
            if (clean.startsWith(">")) {
                clean = clean.substring(1).trim()
            }
            clean = clean.replace(Regex("^#{1,6}\\s+"), "")
            clean = clean.replace(Regex("^[-*+]\\s+"), "\u2022 ")
            clean = clean.replace("**", "").replace("__", "").replace("`", "")
            out.append(clean).append('\n')
        }
        return out.toString().replace(Regex("\n{3,}"), "\n\n").trim()
    }

    fun downloadApk(context: Context, release: ReleaseInfo, callback: DownloadCallback) {
        if (release.apkUrl.isEmpty()) {
            MAIN.post { callback.onError("La release no incluye un archivo APK.") }
            return
        }
        val appCtx = context.applicationContext
        EXECUTOR.execute {
            var conn: HttpURLConnection? = null
            try {
                val dir = ApkFileProvider.getUpdatesDir(appCtx)
                val oldFiles = dir.listFiles()
                if (oldFiles != null) {
                    for (old in oldFiles) {
                        if (old.isFile) {
                            old.delete()
                        }
                    }
                }

                val fileName = sanitizeApkName(release.apkName)
                val outFile = File(dir, fileName)

                conn = openWithRedirects(release.apkUrl, false)
                val code = conn.responseCode
                if (code < 200 || code >= 300) {
                    MAIN.post { callback.onError("Error al descargar el APK (HTTP $code).") }
                    return@execute
                }

                var total = conn.contentLengthLong
                if (total <= 0) {
                    total = release.apkSize
                }

                val totalBytes = total
                var downloaded = 0L
                var lastPercent = -1

                BufferedInputStream(conn.inputStream).use { input ->
                    FileOutputStream(outFile).use { out ->
                        val buffer = ByteArray(16 * 1024)
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            out.write(buffer, 0, read)
                            downloaded += read
                            val percent = if (totalBytes > 0) {
                                Math.min(100L, downloaded * 100L / totalBytes).toInt()
                            } else {
                                -1
                            }
                            if (percent != lastPercent || totalBytes <= 0) {
                                lastPercent = percent
                                val p = percent
                                val d = downloaded
                                MAIN.post { callback.onProgress(p, d, totalBytes) }
                            }
                        }
                        out.flush()
                    }
                }

                if (outFile.length() == 0L) {
                    outFile.delete()
                    MAIN.post { callback.onError("El archivo descargado está vacío.") }
                    return@execute
                }

                MAIN.post { callback.onComplete(outFile) }
            } catch (e: Exception) {
                val msg = if (!e.message.isNullOrEmpty()) e.message!! else "Error durante la descarga del APK."
                MAIN.post { callback.onError(msg) }
            } finally {
                conn?.disconnect()
            }
        }
    }

    /**
     * Lanza el instalador del sistema para el APK descargado.
     * @return true si se lanzó el instalador, false si falta el permiso de fuentes desconocidas.
     */
    fun installApk(activity: Activity, apkFile: File): Boolean {
        if (!activity.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + activity.packageName)
            )
            activity.startActivity(settingsIntent)
            return false
        }
        val apkUri = ApkFileProvider.getUriForFile(apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW)
        installIntent.setDataAndType(apkUri, "application/vnd.android.package-archive")
        installIntent.addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
        )
        activity.startActivity(installIntent)
        return true
    }

    fun isNewerVersion(remoteRaw: String?, localRaw: String?): Boolean {
        val remoteBeta = isBetaVersion(remoteRaw)
        val localBeta = isBetaVersion(localRaw)
        val remote = parseVersionParts(remoteRaw)
        val local = parseVersionParts(localRaw)
        if (remote.isEmpty() || local.isEmpty()) {
            val r = stripPrefix(remoteRaw)
            val l = stripPrefix(localRaw)
            return r.isNotEmpty() && !r.equals(l, ignoreCase = true)
        }
        val max = Math.max(remote.size, local.size)
        for (i in 0 until max) {
            val r = if (i < remote.size) remote[i] else 0
            val l = if (i < local.size) local[i] else 0
            if (r != l) {
                return r > l
            }
        }
        // Mismo número: una versión estable es más nueva que una beta.
        return localBeta && !remoteBeta
    }

    fun isBetaVersion(raw: String?): Boolean {
        return raw != null && raw.lowercase(Locale.ROOT).contains("beta")
    }

    private fun stripPrefix(v: String?): String {
        if (v == null) return ""
        var clean = v.trim()
        if (clean.startsWith("v") || clean.startsWith("V")) {
            clean = clean.substring(1)
        }
        return clean.trim()
    }

    private fun parseVersionParts(raw: String?): List<Int> {
        val parts = ArrayList<Int>()
        val clean = stripPrefix(raw)
        if (clean.isEmpty()) return parts
        val tokens = clean.split(Regex("[^0-9]+"))
        for (token in tokens) {
            if (token.isNotEmpty()) {
                try {
                    parts.add(token.toInt())
                } catch (ignored: NumberFormatException) {
                    return ArrayList()
                }
            }
        }
        return parts
    }

    private fun sanitizeApkName(name: String?): String {
        if (name == null || name.trim().isEmpty()) {
            return "cepm-balance-update.apk"
        }
        var safe = name.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_")
        if (!safe.lowercase().endsWith(".apk")) {
            safe += ".apk"
        }
        return safe
    }

    @Throws(Exception::class)
    private fun openWithRedirects(urlStr: String, isApiInitial: Boolean): HttpURLConnection {
        var current = urlStr
        var isApi = isApiInitial
        for (i in 0 until MAX_REDIRECTS) {
            val url = URL(current)
            val conn = url.openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.setRequestProperty("User-Agent", USER_AGENT)
            if (isApi) {
                conn.setRequestProperty("Accept", "application/vnd.github+json")
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 || code == 308
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location == null || location.isEmpty()) {
                    throw Exception("Redirección sin destino.")
                }
                current = URL(url, location).toString()
                isApi = false
                continue
            }
            return conn
        }
        throw Exception("Demasiadas redirecciones.")
    }

    @Throws(Exception::class)
    private fun readStream(input: InputStream): String {
        val sb = StringBuilder()
        BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8)).use { reader ->
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                sb.append(line).append('\n')
            }
        }
        return sb.toString()
    }
}
