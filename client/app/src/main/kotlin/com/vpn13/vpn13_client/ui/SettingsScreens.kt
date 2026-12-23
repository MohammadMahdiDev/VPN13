package com.vpn13.vpn13_client.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vpn13.vpn13_client.core.VpnEngine
import com.vpn13.vpn13_client.data.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun PageHeader(title: String, subtitle: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowForward, "بازگشت", tint = p.ink) }
        Column(Modifier.weight(1f)) {
            Text(title, color = p.ink, fontSize = 21.sp, fontWeight = FontWeight.Black)
            Text(subtitle, color = p.inkMuted, fontSize = 12.sp)
        }
        actions()
    }
}

@Composable
private fun SectionLabel(text: String) {
    val p = LocalPalette.current
    Text(text, color = p.inkFaint, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp))
}

@Composable
private fun IconBubble(icon: ImageVector, color: Color) {
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = .15f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = color, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun SettingsCard(icon: ImageVector, color: Color, title: String, subtitle: String, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}, content: @Composable ColumnScope.() -> Unit = {}) {
    val p = LocalPalette.current
    GlassCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(icon, color)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                Text(subtitle, color = p.inkMuted, fontSize = 12.sp)
            }
            trailing()
        }
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: MainViewModel, s: UiState, onBack: () -> Unit, openDiagnostics: () -> Unit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    var dnsDraft by rememberSaveable(s.dnsAddress) { mutableStateOf(s.dnsAddress) }
    var dnsMessage by remember { mutableStateOf<String?>(null) }
    var appsDialog by remember { mutableStateOf(false) }
    var logoutDialog by remember { mutableStateOf(false) }
    var coreVersion by remember { mutableStateOf("…") }
    LaunchedEffect(Unit) { coreVersion = withContext(Dispatchers.IO) { VpnEngine.coreVersion() } }
    val presets = listOf("Cloudflare" to "1.1.1.1", "Google" to "8.8.8.8", "Quad9" to "9.9.9.9")

    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        PageHeader("تنظیمات", "ظاهر، DNS، برنامه‌های خارج از تونل و عیب‌یابی.", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp)) {
            SectionLabel("ظاهر")
            SettingsCard(if (s.dark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode, p.accent, "تم تیره",
                if (s.dark) "حالت شب فعال است" else "حالت روشن فعال است", onClick = vm::toggleDark,
                trailing = { Switch(s.dark, { vm.toggleDark() }) })

            SectionLabel("شبکه")
            SettingsCard(Icons.Rounded.Dns, p.accent2, "Remote DNS (Xray)",
                "درخواست‌های DNS پورت 53 از داخل تونل Xray و با TCP به این سرور ارسال می‌شوند. برای اعمال، اتصال را دوباره برقرار کنید.") {
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(dnsDraft, { dnsDraft = it.trim() }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp),
                    label = { Text("آدرس DNS دلخواه") }, placeholder = { Text("مثلاً 1.1.1.1 یا dns.google") },
                    leadingIcon = { Icon(Icons.Rounded.Language, null) },
                    textStyle = TextStyle(textDirection = TextDirection.Ltr, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = p.ink),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false))
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEach { (name, ip) ->
                        FilterChip(selected = dnsDraft == ip, onClick = { dnsDraft = ip }, label = { Text("$name  $ip") },
                            leadingIcon = if (dnsDraft == ip) { { Icon(Icons.Rounded.CheckCircle, null, Modifier.size(16.dp)) } } else null)
                    }
                }
                Spacer(Modifier.height(12.dp))
                GradientButton("ذخیره DNS", {
                    dnsMessage = vm.saveDns(dnsDraft) ?: "DNS ذخیره شد؛ برای اعمال، اتصال را قطع و دوباره وصل کنید."
                }, icon = Icons.Rounded.Save)
                dnsMessage?.let { Spacer(Modifier.height(8.dp)); Text(it, color = p.inkMuted, fontSize = 12.sp) }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    Text("DNS فعال: ", color = p.inkMuted, fontSize = 12.sp)
                    Text(s.dnsAddress, color = p.accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, style = TextStyle(textDirection = TextDirection.Ltr))
                }
            }

            SectionLabel("تونل")
            SettingsCard(Icons.AutoMirrored.Rounded.CallSplit, p.upload, "برنامه‌های خارج از VPN", "ترافیک این برنامه‌ها از تونل VPN عبور نمی‌کند.") {
                Spacer(Modifier.height(12.dp))
                OutlinedButton({ vm.loadInstalledApps(); appsDialog = true }, Modifier.fillMaxWidth()) {
                    if (s.appsLoading) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp) else Icon(Icons.Rounded.Apps, null)
                    Spacer(Modifier.width(8.dp)); Text("انتخاب برنامه‌ها (${s.excludedApps.size})")
                }
                if (s.excludedApps.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        s.excludedApps.forEach { pkg ->
                            val label = s.installedApps.firstOrNull { it.packageName == pkg }?.label ?: pkg
                            Text(label, color = p.inkMuted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clip(CircleShape).background(p.surfaceStrong).border(1.dp, p.border, CircleShape).padding(horizontal = 10.dp, vertical = 5.dp))
                        }
                    }
                }
            }

            SectionLabel("پشتیبانی")
            SettingsCard(Icons.Rounded.BugReport, p.warning, "عیب‌یابی اتصال",
                "زمان‌بندی مراحل Xray، Aether و Psiphon ثبت می‌شود. گزارش شامل کانفیگ، آدرس سرور یا رمز ورود نیست.",
                onClick = openDiagnostics, trailing = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = p.inkMuted) })
            Spacer(Modifier.height(10.dp))
            OutlinedButton({ vm.shareDiagnostics(context) }, Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.IosShare, null); Spacer(Modifier.width(8.dp)); Text("ارسال گزارش عیب‌یابی")
            }

            SectionLabel("حساب کاربری")
            val userName = remember { vm.currentUsername() }
            SettingsCard(Icons.Rounded.AccountCircle, p.accent, if (userName.isNotEmpty()) userName else "حساب کاربری",
                "برای ورود با حساب دیگر یا روی گوشی دیگر، اول خارج شوید.")
            Spacer(Modifier.height(10.dp))
            OutlinedButton({ logoutDialog = true }, Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Icon(Icons.AutoMirrored.Rounded.Logout, null); Spacer(Modifier.width(8.dp)); Text("خروج از حساب کاربری")
            }

            SectionLabel("به‌روزرسانی")
            SettingsCard(Icons.Rounded.SystemUpdate, p.success, "بررسی به‌روزرسانی برنامه",
                "نسخه فعلی ${AppConfig.version}؛ اگر نسخه تازه‌ای باشد همین‌جا دانلود و نصب می‌شود.",
                onClick = { UpdateCenter.requestCheck() })

            SectionLabel("درباره")
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FlagBadge(width = 48.dp, height = 30.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Wordmark(16f)
                        Text("نسخه ${AppConfig.version}  •  Xray ${coreVersion}", color = p.inkMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    BrandMark(40.dp)
                }
                Spacer(Modifier.height(10.dp))
                Text("برای اعمال DNS و فهرست استثناها، اتصال فعلی را قطع و دوباره وصل کنید.", color = p.inkFaint, fontSize = 11.5.sp)
            }
        }
    }

    if (logoutDialog) {
        AlertDialog(
            onDismissRequest = { logoutDialog = false },
            title = { Text("خروج از حساب") },
            text = { Text("اتصال قطع می‌شود و برای استفاده دوباره باید نام کاربری و رمز را وارد کنید.") },
            confirmButton = { TextButton({ logoutDialog = false; vm.logout() }) { Text("خروج", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ logoutDialog = false }) { Text("لغو") } },
        )
    }

    if (appsDialog) {
        var draft by remember(s.excludedApps) { mutableStateOf(s.excludedApps) }
        AlertDialog(
            onDismissRequest = { appsDialog = false },
            title = { Text("برنامه‌های خارج از تونل") },
            text = {
                Box(Modifier.fillMaxWidth().height(440.dp)) {
                    if (s.appsLoading) CircularProgressIndicator(Modifier.align(Alignment.Center))
                    else LazyColumn {
                        items(s.installedApps, key = { it.packageName }) { app ->
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .clickableNoRipple { draft = if (app.packageName in draft) draft - app.packageName else draft + app.packageName }
                                .padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(app.packageName in draft, { c -> draft = if (c) draft + app.packageName else draft - app.packageName })
                                Column(Modifier.weight(1f)) {
                                    Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                                    Text(app.packageName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp, color = p.inkMuted)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { Button({ vm.saveExcluded(draft); appsDialog = false }) { Text("ذخیره") } },
            dismissButton = { TextButton({ appsDialog = false }) { Text("لغو") } },
        )
    }
}

@Composable
fun DiagnosticsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var log by remember { mutableStateOf<List<String>?>(null) }
    suspend fun reload() { log = VpnEngine.diagnosticsLog(context).lines().filter { it.isNotBlank() }.reversed() }
    LaunchedEffect(Unit) { reload() }
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        PageHeader("عیب‌یابی", "رویدادهای اتصال بدون کانفیگ، آدرس یا رمز", onBack) {
            IconButton({ scope.launch { reload() } }) { Icon(Icons.Rounded.Refresh, "به‌روزرسانی", tint = p.ink) }
            IconButton({ scope.launch { VpnEngine.clearDiagnostics(context); reload() } }) { Icon(Icons.Rounded.DeleteSweep, "پاک کردن", tint = p.ink) }
        }
        Row(Modifier.padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassCard(Modifier.weight(1f), padding = 12.dp) {
                Text("رویدادها", color = p.inkMuted, fontSize = 11.sp)
                Text("${log?.size ?: 0}", color = p.ink, fontSize = 20.sp, fontWeight = FontWeight.Black)
            }
            GlassCard(Modifier.weight(1f), padding = 12.dp) {
                Text("خطاها", color = p.inkMuted, fontSize = 11.sp)
                Text("${log?.count { it.contains("failed") || it.contains("error") } ?: 0}", color = p.danger, fontSize = 20.sp, fontWeight = FontWeight.Black)
            }
        }
        Spacer(Modifier.height(10.dp))
        GradientButton("ارسال گزارش عیب‌یابی", { vm.shareDiagnostics(context) }, icon = Icons.Rounded.IosShare, modifier = Modifier.padding(horizontal = 18.dp))
        Spacer(Modifier.height(10.dp))
        val lines = log
        when {
            lines == null -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            lines.isEmpty() -> Text("هنوز رویدادی ثبت نشده است.", color = p.inkMuted, modifier = Modifier.padding(32.dp))
            else -> SelectionContainer {
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(lines) { line ->
                        val parts = line.split(" | ", limit = 3)
                        val bad = line.contains("failed") || line.contains("error")
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (bad) p.danger.copy(alpha = .08f) else p.surface).padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(6.dp).clip(CircleShape).background(if (bad) p.danger else p.accent2))
                                Spacer(Modifier.width(6.dp))
                                Text(parts.getOrNull(1) ?: line, color = p.ink, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                                Text(parts.getOrNull(0)?.substringAfter(' ') ?: "", color = p.inkFaint, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            }
                            parts.getOrNull(2)?.takeIf { it.isNotBlank() }?.let {
                                Text(it, color = p.inkMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace,
                                    style = TextStyle(textDirection = TextDirection.Ltr), modifier = Modifier.horizontalScroll(rememberScrollState()))
                            }
                        }
                    }
                }
            }
        }
    }
}
