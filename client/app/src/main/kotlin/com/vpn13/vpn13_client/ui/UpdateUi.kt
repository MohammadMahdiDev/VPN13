package com.vpn13.vpn13_client.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.vpn13.vpn13_client.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/** In-app update: latest GitHub Release of MohammadMahdiDev/VPN13. */
object UpdateCenter {
    var manualCheck by mutableStateOf(0)
    fun requestCheck() { manualCheck++ }
}

private data class ReleaseInfo(val version: String, val apkUrl: String, val notes: String)

private val http = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()

private fun newer(remote: String, local: String): Boolean {
    fun parts(v: String) = v.trim().removePrefix("v").split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
    val r = parts(remote); val l = parts(local)
    for (i in 0 until maxOf(r.size, l.size)) {
        val a = r.getOrElse(i) { 0 }; val b = l.getOrElse(i) { 0 }
        if (a != b) return a > b
    }
    return false
}

private suspend fun fetchRelease(): ReleaseInfo? = withContext(Dispatchers.IO) {
    val req = Request.Builder()
        .url("https://api.github.com/repos/MohammadMahdiDev/VPN13/releases/latest")
        .header("Accept", "application/vnd.github+json").build()
    http.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@withContext null
        val json = JSONObject(resp.body?.string() ?: return@withContext null)
        val tag = json.optString("tag_name")
        val assets = json.optJSONArray("assets") ?: return@withContext null
        // Prefer the arm64 APK (most phones), else universal, else any APK.
        var best: String? = null; var bestScore = -1
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i); val name = a.optString("name").lowercase()
            if (!name.endsWith(".apk")) continue
            val score = when {
                "arm64" in name -> 3
                "universal" in name -> 2
                "armeabi" in name || "x86" in name -> 0
                else -> 1
            }
            if (score > bestScore) { bestScore = score; best = a.optString("browser_download_url") }
        }
        val url = best ?: return@withContext null
        ReleaseInfo(tag.removePrefix("v"), url, json.optString("body").take(600))
    }
}

private suspend fun downloadApk(ctx: Context, url: String, onProgress: (Float) -> Unit): File? =
    withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url).build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext null
            val body = resp.body ?: return@withContext null
            val total = body.contentLength()
            val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
            val file = File(dir, "vpn13-update.apk")
            body.byteStream().use { input ->
                file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024); var done = 0L; var lastPct = -1
                    while (true) {
                        val n = input.read(buf); if (n < 0) break
                        out.write(buf, 0, n); done += n
                        val pct = if (total > 0) (done * 100 / total).toInt() else -1
                        if (pct != lastPct && pct >= 0) { lastPct = pct; withContext(Dispatchers.Main) { onProgress(done.toFloat() / total) } }
                    }
                }
            }
            if (total > 0 && file.length() != total) return@withContext null
            file
        }
    }

/** Opens the system installer; returns false when the user must first allow installs from this app. */
private fun installApk(ctx: Context, file: File): Boolean {
    if (Build.VERSION.SDK_INT >= 26 && !ctx.packageManager.canRequestPackageInstalls()) {
        ctx.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return false
    }
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
    ctx.startActivity(
        Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    )
    return true
}

/** Auto-checks once on launch (silent on failure); manual checks via UpdateCenter.requestCheck(). */
@Composable
fun UpdateHost() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf<ReleaseInfo?>(null) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var dismissed by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf<String?>(null) }
    var downloaded by remember { mutableStateOf<File?>(null) }

    fun check(manual: Boolean) {
        scope.launch {
            val r = runCatching { fetchRelease() }.getOrNull()
            when {
                r == null -> if (manual) message = "بررسی به‌روزرسانی ممکن نشد؛ اتصال اینترنت را بررسی کنید."
                newer(r.version, BuildConfig.VERSION_NAME) -> { release = r; dismissed = false }
                manual -> message = "برنامه به‌روز است (نسخه ${BuildConfig.VERSION_NAME})."
            }
        }
    }

    LaunchedEffect(Unit) { check(manual = false) }
    LaunchedEffect(UpdateCenter.manualCheck) { if (UpdateCenter.manualCheck > 0) check(manual = true) }

    val r = release
    if (r != null && !dismissed) {
        AlertDialog(
            onDismissRequest = { if (progress == null) dismissed = true },
            shape = RoundedCornerShape(24.dp),
            title = { Text("به‌روزرسانی جدید", fontWeight = FontWeight.Black) },
            text = {
                Column {
                    Text("نسخه ${r.version} آماده است (نسخه فعلی ${BuildConfig.VERSION_NAME}).", fontSize = 14.sp)
                    if (r.notes.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(r.notes, fontSize = 12.sp, maxLines = 6)
                    }
                    failed?.let {
                        Spacer(Modifier.height(10.dp))
                        Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                    progress?.let { p ->
                        Spacer(Modifier.height(14.dp))
                        LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        Text("در حال دانلود… ${(p * 100).toInt()}٪", fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = progress == null,
                    onClick = {
                        failed = null
                        val ready = downloaded
                        if (ready != null && ready.exists()) {
                            if (installApk(ctx, ready)) dismissed = true
                            else failed = "اجازه «نصب برنامه‌های ناشناس» را برای VPN13 بدهید و برگردید، سپس «نصب» را بزنید."
                            return@TextButton
                        }
                        progress = 0f
                        scope.launch {
                            val file = runCatching { downloadApk(ctx, r.apkUrl) { progress = it } }.getOrNull()
                            progress = null
                            if (file != null) {
                                downloaded = file
                                if (installApk(ctx, file)) dismissed = true
                                else failed = "اجازه «نصب برنامه‌های ناشناس» را برای VPN13 بدهید و برگردید، سپس «نصب» را بزنید."
                            } else failed = "دانلود ناموفق بود. اتصال اینترنت را بررسی و دوباره تلاش کنید."
                        }
                    },
                ) { Text(when { downloaded != null -> "نصب"; failed != null -> "تلاش دوباره"; else -> "دانلود و نصب" }, fontWeight = FontWeight.Black) }
            },
            dismissButton = {
                TextButton(enabled = progress == null, onClick = { dismissed = true }) { Text("بعداً") }
            },
        )
    }
    message?.let { m ->
        AlertDialog(
            onDismissRequest = { message = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("به‌روزرسانی برنامه", fontWeight = FontWeight.Black) },
            text = { Text(m, fontSize = 14.sp) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("باشه") } },
        )
    }
}
