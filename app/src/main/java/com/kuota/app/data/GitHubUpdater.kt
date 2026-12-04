package com.kuota.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import com.kuota.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest

data class UpdateCheckResult(
    val currentVersion: String,
    val latestVersion: String?,
    val hasUpdate: Boolean,
    val downloadUrl: String?,
    val releasePageUrl: String,
    val error: String? = null,
)

/**
 * Checks GitHub Releases via standard web redirect (`github.com/<repo>/releases/latest` ->
 * `/releases/tag/vX.Y.Z`) WITHOUT calling `api.github.com`, avoiding API rate limits.
 */
object GitHubUpdater {
    private val TAG_REGEX = Regex("""^v?\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?$""")

    private val httpClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private val downloadClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun checkForUpdates(): UpdateCheckResult = withContext(Dispatchers.IO) {
        val repo = BuildConfig.GITHUB_REPO
        val latestUrl = "https://github.com/$repo/releases/latest"
        val current = normalizeVersion(BuildConfig.VERSION_NAME)

        runCatching {
            val req = Request.Builder()
                .url(latestUrl)
                .header("User-Agent", "Kuota-Android/${BuildConfig.VERSION_NAME}")
                .head()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val location = resp.header("Location").orEmpty()
                val tag = extractTagFromLocation(location)
                    ?: return@withContext UpdateCheckResult(
                        currentVersion = current,
                        latestVersion = null,
                        hasUpdate = false,
                        downloadUrl = null,
                        releasePageUrl = latestUrl,
                        error = "No hay releases publicadas todavía.",
                    )

                val latestNormalized = normalizeVersion(tag)
                val hasUpdate = compareSemver(latestNormalized, current) > 0
                val apkUrl = "https://github.com/$repo/releases/download/$tag/app-release.apk"
                UpdateCheckResult(
                    currentVersion = current,
                    latestVersion = latestNormalized,
                    hasUpdate = hasUpdate,
                    downloadUrl = apkUrl,
                    releasePageUrl = "https://github.com/$repo/releases/tag/$tag",
                )
            }
        }.getOrElse { err ->
            UpdateCheckResult(
                currentVersion = current,
                latestVersion = null,
                hasUpdate = false,
                downloadUrl = null,
                releasePageUrl = latestUrl,
                error = err.message ?: "Error verificando actualizaciones",
            )
        }
    }

    suspend fun downloadAndInstallApk(context: Context, downloadUrl: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(downloadUrl.startsWith("https://github.com/${BuildConfig.GITHUB_REPO}/releases/download/")) {
                    "Origen de descarga no autorizado"
                }

                val checksumUrl = downloadUrl.substringBeforeLast('/') + "/checksums.sha256"
                val expectedSha256 = fetchExpectedApkSha256(checksumUrl)
                    ?: error("No se encontró checksums.sha256 para verificar la integridad del APK")

                val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
                val apkFile = File(updatesDir, "kuota-update.apk")

                val req = Request.Builder()
                    .url(downloadUrl)
                    .header("User-Agent", "Kuota-Android/${BuildConfig.VERSION_NAME}")
                    .build()

                downloadClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("Error descargando APK (HTTP ${resp.code})")
                    }
                    val body = resp.body ?: error("Respuesta vacía al descargar APK")
                    apkFile.outputStream().use { out ->
                        body.byteStream().copyTo(out)
                    }
                }

                val actualSha256 = sha256Hex(apkFile)
                if (!actualSha256.equals(expectedSha256, ignoreCase = true)) {
                    apkFile.delete()
                    error("Verificación SHA-256 fallida: el APK descargado no coincide con el release")
                }

                if (!verifySigningCertificate(context, apkFile)) {
                    apkFile.delete()
                    error("El certificado de firma del APK no coincide con la aplicación instalada")
                }

                withContext(Dispatchers.Main) {
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        apkFile,
                    )
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(intent)
                }
            }
        }

    private fun fetchExpectedApkSha256(checksumUrl: String): String? {
        val req = Request.Builder()
            .url(checksumUrl)
            .header("User-Agent", "Kuota-Android/${BuildConfig.VERSION_NAME}")
            .build()
        downloadClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val text = resp.body?.string().orEmpty()
            for (line in text.lineSequence()) {
                val trimmed = line.trim()
                if (trimmed.endsWith("app-release.apk") || trimmed.contains("app-release.apk")) {
                    val hash = trimmed.split(Regex("""\s+""")).firstOrNull().orEmpty()
                    if (hash.matches(Regex("""^[0-9a-fA-F]{64}$"""))) return hash
                }
            }
        }
        return null
    }

    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    @Suppress("DEPRECATION")
    private fun verifySigningCertificate(context: Context, apkFile: File): Boolean {
        val pm = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val installed = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val archive = pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
                ?: return false
            val installedDigests = installed.signingInfo?.apkContentsSigners?.map {
                MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).toList()
            }?.toSet().orEmpty()
            val archiveDigests = archive.signingInfo?.apkContentsSigners?.map {
                MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).toList()
            }?.toSet().orEmpty()
            installedDigests.isNotEmpty() && installedDigests.intersect(archiveDigests).isNotEmpty()
        } else {
            val installed = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            val archive = pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNATURES)
                ?: return false
            val installedDigests = installed.signatures?.map {
                MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).toList()
            }?.toSet().orEmpty()
            val archiveDigests = archive.signatures?.map {
                MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).toList()
            }?.toSet().orEmpty()
            installedDigests.isNotEmpty() && installedDigests.intersect(archiveDigests).isNotEmpty()
        }
    }

    internal fun extractTagFromLocation(location: String): String? {
        val marker = "/releases/tag/"
        val idx = location.indexOf(marker)
        if (idx < 0) return null
        return location.substring(idx + marker.length)
            .substringBefore("?")
            .substringBefore("#")
            .trim()
            .takeIf { it.isNotEmpty() && TAG_REGEX.matches(it) }
    }

    internal fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V")

    internal fun compareSemver(a: String, b: String): Int {
        val pa = a.split("-").first().split(".").map { it.toIntOrNull() ?: 0 }
        val pb = b.split("-").first().split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(pa.size, pb.size)
        for (i in 0 until maxLen) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
