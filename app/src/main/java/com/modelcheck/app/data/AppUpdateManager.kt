package com.modelcheck.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AppReleaseInfo(
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val isPrerelease: Boolean,
    val publishedAt: String,
    val htmlUrl: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long
)

data class AppUpdateState(
    val currentVersion: String = "",
    val isChecking: Boolean = false,
    val availableRelease: AppReleaseInfo? = null,
    val isUpToDate: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val readyApkPath: String? = null,
    val dismissBanner: Boolean = false,
    val errorMessage: String? = null
)

enum class InstallLaunchResult {
    LAUNCHED,
    NEEDS_INSTALL_PERMISSION,
    FILE_MISSING
}

/**
 * Semantic Version comparator supporting tags like "v1.2.0-beta.1", "1.2.0-beta.2",
 * "1.2.0-rc.1", "1.2.0", and "-debug" build suffixes.
 *
 * Ordering rules:
 *  - Major.Minor.Patch compared numerically
 *  - Stable (no prerelease) > rc > beta > alpha
 *  - Within the same prerelease track, numeric suffix compared numerically (beta.2 > beta.1, beta.10 > beta.2)
 */
object VersionComparator {

    private data class ParsedVersion(
        val major: Int,
        val minor: Int,
        val patch: Int,
        val prereleaseRank: Int, // 0=alpha, 1=beta, 2=rc, 3=other, 4=stable
        val prereleaseNum: Int
    )

    private fun parse(raw: String): ParsedVersion {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .removeSuffix("-debug")

        val parts = cleaned.split("-", limit = 2)
        val nums = parts[0].split(".").mapNotNull { it.toIntOrNull() }
        val major = nums.getOrElse(0) { 0 }
        val minor = nums.getOrElse(1) { 0 }
        val patch = nums.getOrElse(2) { 0 }

        if (parts.size < 2 || parts[1].isBlank()) {
            return ParsedVersion(major, minor, patch, prereleaseRank = 4, prereleaseNum = Int.MAX_VALUE)
        }

        val pre = parts[1].lowercase(Locale.US)
        val rank = when {
            pre.startsWith("alpha") -> 0
            pre.startsWith("beta") -> 1
            pre.startsWith("rc") -> 2
            else -> 3
        }
        val preNum = Regex("(\\d+)").find(pre)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        return ParsedVersion(major, minor, patch, prereleaseRank = rank, prereleaseNum = preNum)
    }

    fun compare(a: String, b: String): Int {
        val va = parse(a)
        val vb = parse(b)
        if (va.major != vb.major) return va.major.compareTo(vb.major)
        if (va.minor != vb.minor) return va.minor.compareTo(vb.minor)
        if (va.patch != vb.patch) return va.patch.compareTo(vb.patch)
        if (va.prereleaseRank != vb.prereleaseRank) return va.prereleaseRank.compareTo(vb.prereleaseRank)
        return va.prereleaseNum.compareTo(vb.prereleaseNum)
    }

    fun isNewer(candidate: String, current: String): Boolean = compare(candidate, current) > 0
}

/**
 * Checks GitHub Releases for newer ModelCheck versions (stable and optionally beta pre-releases),
 * streams APK downloads with progress reporting, and invokes the native Android PackageInstaller
 * via FileProvider.
 */
class AppUpdateManager(
    private val repoOwner: String = "AtomoGentile",
    private val repoName: String = "ModelCheck",
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun checkForUpdate(
        currentVersionName: String,
        includePrereleases: Boolean
    ): Result<AppReleaseInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://api.github.com/repos/$repoOwner/$repoName/releases?per_page=15"
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "ModelCheck-Android/$currentVersionName")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("GitHub Releases HTTP ${resp.code}")
                }
                val body = resp.body?.string().orEmpty()
                val releases = json.parseToJsonElement(body).jsonArray

                val candidates = mutableListOf<AppReleaseInfo>()
                for (el in releases) {
                    val obj = el.jsonObject
                    val isDraft = obj["draft"]?.jsonPrimitive?.booleanOrNull ?: false
                    if (isDraft) continue
                    val isPre = obj["prerelease"]?.jsonPrimitive?.booleanOrNull ?: false
                    if (isPre && !includePrereleases) continue

                    val tag = obj["tag_name"]?.jsonPrimitive?.contentOrNull ?: continue
                    val assets = obj["assets"]?.jsonArray ?: continue
                    val apkAsset = assets.map { it.jsonObject }.firstOrNull { asset ->
                        val name = asset["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        name.endsWith(".apk", ignoreCase = true)
                    } ?: continue

                    val downloadUrl = apkAsset["browser_download_url"]?.jsonPrimitive?.contentOrNull ?: continue
                    val fileName = apkAsset["name"]?.jsonPrimitive?.contentOrNull ?: "ModelCheck-$tag.apk"
                    val size = apkAsset["size"]?.jsonPrimitive?.longOrNull ?: 0L

                    candidates += AppReleaseInfo(
                        tagName = tag,
                        title = obj["name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: "ModelCheck $tag",
                        releaseNotes = obj["body"]?.jsonPrimitive?.contentOrNull.orEmpty().trim(),
                        isPrerelease = isPre,
                        publishedAt = obj["published_at"]?.jsonPrimitive?.contentOrNull.orEmpty().take(10),
                        htmlUrl = obj["html_url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        apkDownloadUrl = downloadUrl,
                        apkFileName = fileName,
                        apkSizeBytes = size
                    )
                }

                candidates
                    .filter { VersionComparator.isNewer(it.tagName, currentVersionName) }
                    .maxWithOrNull { a, b -> VersionComparator.compare(a.tagName, b.tagName) }
            }
        }
    }

    suspend fun downloadApk(
        context: Context,
        release: AppReleaseInfo,
        onProgress: (progress: Float, downloaded: Long, total: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            // Clean previous cached APKs to save storage
            updatesDir.listFiles()?.forEach { old ->
                if (old.name != release.apkFileName) old.delete()
            }

            val targetFile = File(updatesDir, release.apkFileName)
            val req = Request.Builder()
                .url(release.apkDownloadUrl)
                .header("User-Agent", "ModelCheck-Android")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Download APK fallito (HTTP ${resp.code})")
                val body = resp.body ?: error("Risposta APK vuota")
                val total = body.contentLength().takeIf { it > 0 } ?: release.apkSizeBytes
                var downloaded = 0L

                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            val fraction = if (total > 0) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                            onProgress(fraction, downloaded, total)
                        }
                        output.flush()
                    }
                }
            }
            targetFile
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists()) return InstallLaunchResult.FILE_MISSING

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return InstallLaunchResult.NEEDS_INSTALL_PERMISSION
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(installIntent)
        return InstallLaunchResult.LAUNCHED
    }
}
