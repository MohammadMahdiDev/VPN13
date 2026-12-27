package com.vpn13.vpn13_client.core

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import com.vpn13.vpn13_client.AetherProcessManager
import com.vpn13.vpn13_client.DiagnosticsStore
import com.vpn13.vpn13_client.XrayVpnService
import go.Seq
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import libv2ray.Libv2ray
import java.util.concurrent.Executors

data class InstalledApp(val packageName: String, val label: String)

/**
 * Direct Kotlin replacement for the former `vpn13/xray` MethodChannel: every
 * method maps 1:1 onto what MainActivity's channel handler used to do.
 */
object VpnEngine {
    private val pingDispatcher = Executors.newFixedThreadPool(2).asCoroutineDispatcher()
    @Volatile private var pingEnvironmentInitialized = false

    val status get() = XrayVpnService.status

    fun connect(
        context: Context, config: String, profileName: String, dnsAddress: String,
        excludedApps: List<String>, aetherLink: String?, amneziaConfig: String? = null,
    ) {
        require(config.isNotBlank() || !amneziaConfig.isNullOrBlank()) { "VPN config is empty" }
        val app = context.applicationContext
        val intent = Intent(app, XrayVpnService::class.java)
            .setAction(XrayVpnService.ACTION_START)
            .putExtra(XrayVpnService.EXTRA_CONFIG, config)
            .putExtra(XrayVpnService.EXTRA_AMNEZIA_CONFIG, amneziaConfig)
            .putExtra(XrayVpnService.EXTRA_PROFILE_NAME, profileName)
            .putExtra(XrayVpnService.EXTRA_AETHER_LINK, aetherLink)
            .putExtra(XrayVpnService.EXTRA_DNS, dnsAddress)
            .putStringArrayListExtra(XrayVpnService.EXTRA_EXCLUDED_APPS, ArrayList(excludedApps))
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) app.startForegroundService(intent) else app.startService(intent)
        } catch (error: Exception) {
            DiagnosticsStore.record(app, "service_start_failed", "error_class=${error.javaClass.simpleName} error=${error.message ?: ""}")
            throw error
        }
    }

    fun disconnect(context: Context) {
        val app = context.applicationContext
        app.startService(Intent(app, XrayVpnService::class.java).setAction(XrayVpnService.ACTION_STOP))
    }

    suspend fun measureAetherPing(context: Context, link: String): Int {
        require(link.isNotBlank()) { "Aether link is empty" }
        // Capture session ownership before queueing; the VPN may stop while waiting.
        val sessionExpected = XrayVpnService.isSessionActive()
        val delay = withContext(pingDispatcher) { AetherProcessManager.measurePing(context.applicationContext, link, sessionExpected) }
        if (delay < 0) error("پاسخی از تونل Aether دریافت نشد.")
        return delay
    }

    suspend fun measureOutboundDelay(context: Context, config: String, url: String = "https://www.google.com/generate_204"): Int {
        require(config.isNotBlank()) { "Xray config is empty" }
        val app = context.applicationContext
        val delay = withContext(pingDispatcher) {
            synchronized(this@VpnEngine) {
                if (!pingEnvironmentInitialized) {
                    Seq.setContext(app)
                    Libv2ray.initCoreEnv(app.filesDir.absolutePath, "")
                    pingEnvironmentInitialized = true
                }
            }
            Libv2ray.measureOutboundDelay(com.vpn13.vpn13_client.engine.XrayFlat.migrate(config), url)
        }
        if (delay < 0) error("پاسخی از سرور دریافت نشد.")
        return delay.toInt()
    }

    /** Never throws: diagnostics must not change the connection outcome. */
    fun record(context: Context, event: String, details: String = "") {
        try { DiagnosticsStore.record(context.applicationContext, event, details) } catch (_: Exception) {}
    }

    fun shareDiagnostics(context: Context) {
        val report = DiagnosticsStore.reportFile(context)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", report)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "VPN13 connection diagnostics")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "ارسال گزارش عیب‌یابی VPN13").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    suspend fun diagnosticsLog(context: Context): String = withContext(Dispatchers.IO) { DiagnosticsStore.readLog(context) }
    suspend fun clearDiagnostics(context: Context) = withContext(Dispatchers.IO) { DiagnosticsStore.clear(context) }

    suspend fun installedApps(context: Context): List<InstalledApp> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(launcher, 0).mapNotNull { r ->
            val pkg = r.activityInfo?.applicationInfo?.packageName ?: return@mapNotNull null
            if (pkg == context.packageName) null else InstalledApp(pkg, r.loadLabel(pm).toString())
        }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }

    fun coreVersion(): String = try { Libv2ray.checkVersionX() } catch (_: Throwable) { "Unknown" }
}

/** Bridges ViewModel permission requests to the Activity's result launchers. */
object PermissionBroker {
    @Volatile var vpnRequester: (() -> Unit)? = null
    @Volatile var notificationRequester: (() -> Unit)? = null
    private var vpnResult: CompletableDeferred<Boolean>? = null
    private var notificationResult: CompletableDeferred<Boolean>? = null

    suspend fun requestVpn(): Boolean {
        val launch = vpnRequester ?: return false
        check(vpnResult == null) { "VPN permission request is already pending" }
        val deferred = CompletableDeferred<Boolean>()
        vpnResult = deferred
        try { launch() } catch (e: Exception) { vpnResult = null; throw e }
        return deferred.await()
    }

    fun onVpnResult(granted: Boolean) { vpnResult?.complete(granted); vpnResult = null }

    suspend fun requestNotifications(): Boolean {
        val launch = notificationRequester ?: return true
        check(notificationResult == null) { "Notification permission request is already pending" }
        val deferred = CompletableDeferred<Boolean>()
        notificationResult = deferred
        launch()
        return deferred.await()
    }

    fun onNotificationResult(granted: Boolean) { notificationResult?.complete(granted); notificationResult = null }
}
