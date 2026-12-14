package com.galaxymedia.tvsetup

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import com.galaxymedia.tvsetup.model.AppEntry
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class SelfRelease(val version: String, val apkUrl: String, val sigUrl: String)

/** Result of fetching Galaxy Media's own update: either a checked file, or the reason it was refused. */
sealed class SelfDownload {
    data class Ok(val file: File) : SelfDownload()
    data class Fail(val why: String) : SelfDownload()
}

data class AppStatus(val app: AppEntry, val state: String) {
    fun line(): String = state.padEnd(8) + app.name
}

/**
 * No special access needed: it compares the settings file to what is installed,
 * downloads APKs, and hands them to Android's normal installer (one tap per app).
 */
class AppUpdater(private val ctx: Context, private val prefs: Prefs) {

    fun isInstalled(pkg: String): Boolean = try {
        ctx.packageManager.getPackageInfo(pkg, 0); true
    } catch (e: PackageManager.NameNotFoundException) { false }

    fun canInstall(): Boolean =
        if (Build.VERSION.SDK_INT >= 26) ctx.packageManager.canRequestPackageInstalls() else true

    fun statuses(apps: List<AppEntry>): List<AppStatus> = apps.map { a ->
        val installed = isInstalled(a.packageName)
        val state = when {
            a.managedByStore -> "store"
            a.apkUrl.isBlank() || a.apkUrl.startsWith("REPLACE") -> "no-link"
            !installed -> "MISSING"
            prefs.getAppVersion(a.packageName) == 0 -> {
                // Already on the TV before we tracked it: adopt it at the current version.
                prefs.setAppVersion(a.packageName, a.version); "ok"
            }
            a.autoUpdate && a.version > prefs.getAppVersion(a.packageName) -> "UPDATE"
            else -> "ok"
        }
        AppStatus(a, state)
    }

    /** Why the last download() returned null (shown in the log). */
    var lastError: String = ""

    fun download(app: AppEntry): File? = try {
        lastError = ""
        val conn = (URL(app.apkUrl).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true; connectTimeout = 15000; readTimeout = 60000
        }
        val file = File(ctx.cacheDir, "${app.packageName}.apk")
        conn.inputStream.use { inp -> file.outputStream().use { inp.copyTo(it) } }
        // Optional pin: if the settings file lists a sha256 for this app, the file must match it.
        if (app.sha256.isNotBlank() && !ReleaseVerifier.matchesPin(file, app.sha256)) {
            file.delete()
            lastError = "checksum does not match the settings file, NOT installed"
            null
        } else file
    } catch (e: Exception) { null }


    /** Newest Galaxy TV Setup release on GitHub (public repo, no login needed). */
    fun latestRelease(): SelfRelease? = try {
        val conn = (URL("https://api.github.com/repos/galaxystreamingservice-droid/galaxy-tv/releases/latest")
            .openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000; readTimeout = 15000
            setRequestProperty("User-Agent", "galaxy-tv-setup")
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        val j = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        val tag = j.getString("tag_name").trimStart('v', 'V')
        val assets = j.getJSONArray("assets")
        var url = ""
        var apkName = ""
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            if (a.getString("name").endsWith(".apk")) { url = a.getString("browser_download_url"); apkName = a.getString("name"); break }
        }
        // The owner's signature for that exact file is published next to it as "<name>.apk.sig".
        var sigUrl = ""
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            if (apkName.isNotEmpty() && a.getString("name") == "$apkName.sig") { sigUrl = a.getString("browser_download_url"); break }
        }
        if (url.isBlank()) null else SelfRelease(tag, url, sigUrl)
    } catch (e: Exception) { null }

    fun isNewer(remote: String, local: String): Boolean {
        val r = remote.split(".").map { it.toIntOrNull() ?: 0 }
        val l = local.split(".").map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(r.size, l.size)) {
            val a = r.getOrElse(i) { 0 }; val b = l.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    fun downloadTo(url: String, fileName: String): File? = try {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true; connectTimeout = 15000; readTimeout = 60000
        }
        val file = File(ctx.cacheDir, fileName)
        conn.inputStream.use { inp -> file.outputStream().use { inp.copyTo(it) } }
        file
    } catch (e: Exception) { null }

    fun fetchBytes(url: String, maxBytes: Int): ByteArray? {
        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true; connectTimeout = 15000; readTimeout = 30000
            }
            val out = java.io.ByteArrayOutputStream()
            conn.inputStream.use { inp ->
                val buf = ByteArray(1024)
                while (true) {
                    val n = inp.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > maxBytes) throw java.io.IOException("too big")
                }
            }
            out.toByteArray()
        } catch (e: Exception) { null }
    }

    /**
     * Downloads the newest Galaxy Media and refuses to hand it to Android's installer unless the
     * owner's signature checks out. A hijacked GitHub login cannot create that signature.
     */
    fun downloadSelfVerified(rel: SelfRelease): SelfDownload {
        if (rel.sigUrl.isBlank()) return SelfDownload.Fail("this release has no signature file, so it was NOT installed")
        val sig = fetchBytes(rel.sigUrl, 4096) ?: return SelfDownload.Fail("couldn't download the signature file")
        val file = downloadTo(rel.apkUrl, "galaxy-self.apk") ?: return SelfDownload.Fail("download error")
        if (!ReleaseVerifier.isSignedByOwner(file, sig)) {
            file.delete()
            return SelfDownload.Fail("signature check FAILED, the update was NOT installed")
        }
        return SelfDownload.Ok(file)
    }

    fun installIntent(file: File): Intent {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    fun markPending(app: AppEntry) = prefs.markPending(app.packageName, app.version, System.currentTimeMillis())

    /** Call when the app comes back to the front: records installs that really happened. */
    fun reconcilePending(log: (String) -> Unit) {
        for (pkg in prefs.pendingPackages()) {
            val started = prefs.pendingStartedAt(pkg)
            val updatedAt = try { ctx.packageManager.getPackageInfo(pkg, 0).lastUpdateTime } catch (e: Exception) { 0L }
            if (updatedAt >= started && updatedAt > 0L) {
                prefs.setAppVersion(pkg, prefs.pendingVersion(pkg))
                log("installed $pkg")
            } else {
                log("not installed (cancelled?) $pkg")
            }
            prefs.clearPending(pkg)
        }
    }
}
