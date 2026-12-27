package com.vpn13.vpn13_client.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vpn13.vpn13_client.data.AppConfig
import com.vpn13.vpn13_client.data.ServerItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Route { Home, Settings, Diagnostics }

private val Ltr = TextStyle(textDirection = TextDirection.Ltr)

@Composable
fun Vpn13Root(vm: MainViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    Vpn13Theme(dark = state.dark) {
        val snackbar = remember { SnackbarHostState() }
        LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
        UpdateHost()
        Scaffold(containerColor = Color.Transparent, snackbarHost = { SnackbarHost(snackbar) }, contentWindowInsets = WindowInsets(0)) { pad ->
            AmbientBackground(connected = state.connected && state.gate == Gate.Home) {
                Box(Modifier.padding(pad)) {
                    AnimatedContent(state.gate, transitionSpec = {
                        (fadeIn(tween(420)) + slideInVertically(tween(420)) { it / 40 }) togetherWith fadeOut(tween(260))
                    }, label = "gate") { gate ->
                        when (gate) {
                            Gate.Checking -> SplashScreen()
                            Gate.Login -> LoginScreen(state.gateMessage, state.dark, vm::toggleDark, vm::login)
                            Gate.Home -> MainNavigation(vm, state)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MainNavigation(vm: MainViewModel, state: UiState) {
    var route by rememberSaveable { mutableStateOf(Route.Home) }
    BackHandler(route != Route.Home) { route = if (route == Route.Diagnostics) Route.Settings else Route.Home }
    AnimatedContent(route, transitionSpec = {
        (fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 24 }) togetherWith (fadeOut(tween(200)))
    }, label = "route") { r ->
        when (r) {
            Route.Home -> HomeScreen(vm, state, openSettings = { route = Route.Settings }, openDiagnostics = { route = Route.Diagnostics })
            Route.Settings -> SettingsScreen(vm, state, onBack = { route = Route.Home }, openDiagnostics = { route = Route.Diagnostics })
            Route.Diagnostics -> DiagnosticsScreen(vm, onBack = { route = Route.Settings })
        }
    }
}

@Composable
private fun SplashScreen() {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        BrandMark(110.dp)
        Spacer(Modifier.height(10.dp))
        Wordmark(26f)
        Spacer(Modifier.height(22.dp))
        LinearProgressIndicator(Modifier.width(120.dp).clip(CircleShape), color = p.accent, trackColor = p.surfaceStrong)
    }
}

@Composable
fun GradientButton(text: String, onClick: () -> Unit, enabled: Boolean = true, busy: Boolean = false, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(
        modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(16.dp))
            .background(if (enabled) p.accentBrush else Brush.linearGradient(listOf(p.surfaceStrong, p.surfaceStrong)))
            .then(if (enabled && !busy) Modifier.clickableNoRipple(onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.4.dp)
        else Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text, color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp)
            if (icon != null) { Spacer(Modifier.width(8.dp)); Icon(icon, null, tint = Color.White) }
        }
    }
}

fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)

@Composable
private fun LoginScreen(initialMessage: String?, dark: Boolean, toggleDark: () -> Unit, onSubmit: suspend (String, String) -> String?) {
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    var user by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var obscure by rememberSaveable { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(initialMessage) }
    fun submit() {
        if (busy) return
        busy = true; error = null
        scope.launch { error = onSubmit(user, code); busy = false }
    }
    Box(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(top = 70.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(132.dp).clip(CircleShape).background(Brush.radialGradient(listOf(p.accent.copy(alpha = .22f), Color.Transparent))), contentAlignment = Alignment.Center) {
                BrandMark(104.dp)
            }
            Spacer(Modifier.height(8.dp))
            Wordmark(30f)
            Text("اتصال امن و پایدار", color = p.inkMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(24.dp))
            GlassCard(Modifier.widthIn(max = 420.dp).fillMaxWidth(), radius = 28.dp, padding = 22.dp) {
                Text("ورود به برنامه", color = p.ink, fontSize = 20.sp, fontWeight = FontWeight.Black, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                Text("برای ادامه، نام کاربری و رمز خود را وارد کنید", color = p.inkMuted, fontSize = 12.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                Spacer(Modifier.height(18.dp))
                OutlinedTextField(
                    value = user, onValueChange = { user = it.trim() }, singleLine = true,
                    label = { Text("نام کاربری") },
                    leadingIcon = { Icon(Icons.Rounded.Person, null, tint = p.accent) },
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next),
                    textStyle = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, textDirection = TextDirection.Ltr, color = p.ink),
                    shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = code, onValueChange = { code = it }, singleLine = true,
                    label = { Text("رمز عبور") },
                    leadingIcon = { Icon(Icons.Rounded.Key, null, tint = p.accent) },
                    trailingIcon = {
                        IconButton({ obscure = !obscure }) { Icon(if (obscure) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, if (obscure) "نمایش رمز" else "پنهان کردن رمز") }
                    },
                    visualTransformation = if (obscure) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { submit() }),
                    textStyle = TextStyle(fontSize = 17.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, textDirection = TextDirection.Ltr, color = p.ink),
                    shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                )
                AnimatedVisibility(error != null) {
                    Row(
                        Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.danger.copy(alpha = .12f))
                            .border(1.dp, p.danger.copy(alpha = .35f), RoundedCornerShape(12.dp)).padding(12.dp),
                    ) {
                        Icon(Icons.Rounded.Info, null, tint = p.danger, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(error.orEmpty(), color = p.danger, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(18.dp))
                GradientButton("ورود به برنامه", ::submit, busy = busy, icon = Icons.AutoMirrored.Rounded.ArrowBack)
            }
            Spacer(Modifier.height(20.dp))
            InscriptionBand(fontSize = 13f, lineHeight = 1.9f, modifier = Modifier.widthIn(max = 420.dp))
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, null, tint = p.inkFaint, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(6.dp))
                Text("دسترسی خصوصی  •  نسخه ${AppConfig.version}", color = p.inkFaint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        // «البیعة لله» flag, top-left corner (End in RTL).
        FlagBadge(Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 12.dp))
        IconButton(toggleDark, Modifier.align(Alignment.TopStart).padding(top = 6.dp, start = 6.dp)) {
            Icon(if (dark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, if (dark) "حالت روشن" else "حالت تاریک", tint = p.accent)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(vm: MainViewModel, s: UiState, openSettings: () -> Unit, openDiagnostics: () -> Unit) {
    val p = LocalPalette.current
    var sheet by rememberSaveable { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(s.connectedAt) { while (s.connectedAt != null) { now = System.currentTimeMillis(); delay(1000) } }
    val elapsed = s.connectedAt?.let { now - it }?.coerceAtLeast(0) ?: 0L

    val statusLabel = when {
        s.connected -> "تونل برقرار است"
        s.checkingHandshake -> "در حال سنجش سرور…"
        s.phase == VpnPhase.Connecting || s.canCancel -> "در حال اتصال…"
        s.phase == VpnPhase.Disconnecting -> "در حال قطع اتصال…"
        else -> "آماده اتصال"
    }
    val hint = when {
        s.selected == null -> "ابتدا یک سرور انتخاب کنید"
        s.canCancel -> "برای لغو، دوباره دکمه را لمس کنید"
        s.connected -> "برای قطع، دکمه را لمس کنید"
        else -> "برای اتصال، دکمه را لمس کنید"
    }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        // Top bar: brand (start/right), theme + settings + flag (end/left).
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            BrandMark(40.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Wordmark(20f)
                Text("اتصال امن و خصوصی", color = p.inkFaint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            GlassIconButton(if (s.dark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, "تغییر تم", p.accent, vm::toggleDark)
            Spacer(Modifier.width(8.dp))
            GlassIconButton(Icons.Rounded.Tune, "تنظیمات", p.ink, openSettings)
            Spacer(Modifier.width(10.dp))
            FlagBadge()
        }
        PullToRefreshBox(isRefreshing = s.refreshing, onRefresh = vm::refreshServers, modifier = Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(2.dp))
                InscriptionBand()
                Spacer(Modifier.height(16.dp))
                // Hero: the whole connection state in one card.
                val stateColor = when {
                    s.connected -> p.success
                    s.canCancel || s.phase != VpnPhase.Disconnected || s.checkingHandshake -> p.warning
                    else -> p.inkMuted
                }
                val heroGlow by animateColorAsState(if (s.connected) p.success else if (s.canCancel || s.waiting) p.accent else p.accent.copy(alpha = .5f), tween(600), label = "hero")
                GlassCard(Modifier.fillMaxWidth(), radius = 32.dp, padding = 20.dp,
                    fill = if (p.isDark) Color(0x0FFFFFFF) else Color(0xF2FFFFFF),
                    borderColor = heroGlow.copy(alpha = .35f)) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        AnimatedContent(statusLabel, transitionSpec = { (fadeIn() + slideInVertically { it / 3 }) togetherWith (fadeOut() + slideOutVertically { -it / 3 }) }, label = "status") {
                            StatusPill(it, stateColor)
                        }
                        Spacer(Modifier.height(6.dp))
                        PowerButton(
                            mode = if (s.connected) PowerMode.Connected else if (s.canCancel || s.waiting) PowerMode.Working else PowerMode.Idle,
                            enabled = !s.waiting && s.selected != null, cancellable = s.canCancel && !s.connected, waiting = s.waiting,
                            onClick = vm::onPowerTap, size = 200.dp,
                        )
                        Text(durationText(elapsed), color = if (s.connected) p.ink else p.inkFaint, fontSize = 34.sp, fontWeight = FontWeight.Black, style = Ltr, letterSpacing = 1.5.sp)
                        Text(if (s.connected) "ترافیک شما رمزنگاری شده است" else hint, color = if (s.connected) p.success else p.inkMuted, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        if (s.connected && s.connectionPingMs != null) {
                            Spacer(Modifier.height(10.dp))
                            InfoChip("پینگ \u2066${s.connectionPingMs} ms\u2069", color = pingColor(s.connectionPingMs))
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                ServerCard(s) { sheet = true }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("دانلود", Icons.Rounded.SouthWest, s.status.downloadSpeed, s.status.downloadTotal, p.download, Modifier.weight(1f))
                    StatTile("آپلود", Icons.Rounded.NorthEast, s.status.uploadSpeed, s.status.uploadTotal, p.upload, Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Rounded.ShowChart, null, tint = p.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("سرعت زنده", color = p.ink, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text("مجموع \u2066${bytesText(s.status.uploadTotal + s.status.downloadTotal)}\u2069", color = p.inkMuted, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth().height(110.dp), contentAlignment = Alignment.Center) {
                        SpeedChart(s.speedHistory, s.uploadHistory, Modifier.fillMaxSize())
                        if (!s.connected) Text("برای دیدن آمار زنده متصل شوید", color = p.inkFaint, fontSize = 12.sp)
                    }
                }
                s.connectionError?.let { Spacer(Modifier.height(12.dp)); ErrorCard(it) }
                s.listError?.let { Spacer(Modifier.height(12.dp)); ErrorCard(it) }
                Spacer(Modifier.height(10.dp))
                TextButton(openDiagnostics) {
                    Icon(Icons.Rounded.BugReport, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("عیب‌یابی اتصال", fontSize = 12.sp)
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
    if (sheet) ServerSheet(vm, s, onDismiss = { sheet = false })
}

@Composable
private fun StatTile(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, speed: Long, total: Long, color: Color, modifier: Modifier) {
    val p = LocalPalette.current
    GlassCard(modifier, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(26.dp).clip(CircleShape).background(color.copy(alpha = .16f)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = color, modifier = Modifier.size(15.dp)) }
            Spacer(Modifier.width(8.dp))
            Text(title, color = p.inkMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        AnimatedContent(speedText(speed), transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(200)) }, label = "speed") {
            Text(it, color = p.ink, fontSize = 18.sp, fontWeight = FontWeight.Black, style = Ltr, maxLines = 1)
        }
        Text("کل: \u2066${bytesText(total)}\u2069", color = color, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun ServerAvatar(server: ServerItem?, size: androidx.compose.ui.unit.Dp = 44.dp, highlighted: Boolean = false) {
    val p = LocalPalette.current
    val flag = server?.let { serverFlag(it.name, it.description) }
    Box(
        Modifier.size(size).clip(RoundedCornerShape(14.dp))
            .background(if (highlighted && flag == null) p.accentBrush else Brush.linearGradient(listOf(p.surfaceStrong, p.surfaceStrong)))
            .border(1.dp, if (highlighted) p.accent.copy(alpha = .6f) else p.border, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        when {
            server == null -> Icon(Icons.Rounded.Public, null, tint = p.accent)
            flag != null -> Text(flag, fontSize = (size.value * .46f).sp)
            else -> Icon(Icons.Rounded.Dns, null, tint = if (highlighted) Color.White else p.accent, modifier = Modifier.size(size * .5f))
        }
    }
}

@Composable
private fun ServerCard(s: UiState, onClick: () -> Unit) {
    val p = LocalPalette.current
    val server = s.selected
    val ping = server?.let { s.connectionPingMs ?: s.pingResults[it.id] }
    GlassCard(Modifier.fillMaxWidth(), onClick = onClick, padding = 14.dp, borderColor = p.accent.copy(alpha = .35f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ServerAvatar(server, highlighted = true)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("مسیر اتصال", color = p.inkMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text(server?.name ?: if (s.loading) "در حال دریافت سرورها…" else "هنوز سروری انتخاب نشده", color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (server != null) {
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Badge(protocolLabel(server.config, server.name, server.description), p.accent)
                        server.description?.takeIf { it.isNotEmpty() }?.let {
                            Spacer(Modifier.width(6.dp)); Text(it, color = p.inkFaint, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            if (ping != null) {
                Text(if (ping < 0) "بدون پاسخ" else "$ping ms", color = pingColor(ping), fontSize = 11.5.sp, fontWeight = FontWeight.Black, style = Ltr)
                Spacer(Modifier.width(6.dp))
            }
            Icon(Icons.Rounded.UnfoldMore, null, tint = p.accent)
        }
    }
}

@Composable
fun ErrorCard(details: String) {
    val p = LocalPalette.current
    val friendly = remember(details) { friendlyError(details) }
    var expanded by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    GlassCard(Modifier.fillMaxWidth().animateContentSize(), fill = p.danger.copy(alpha = .10f), borderColor = p.danger.copy(alpha = .32f), radius = 18.dp, padding = 14.dp) {
        Row {
            Icon(Icons.Rounded.WifiTetheringError, null, tint = p.danger)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(friendly.title, color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                Text(friendly.hint, color = p.inkMuted, fontSize = 12.sp)
            }
        }
        TextButton({ expanded = !expanded }, Modifier.align(Alignment.End)) {
            Text(if (expanded) "بستن جزئیات فنی" else "جزئیات فنی", color = p.danger, fontSize = 12.sp)
        }
        if (expanded) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.surface).padding(10.dp)) {
            SelectionContainer(Modifier.weight(1f)) { Text(details, color = p.inkMuted, fontSize = 11.sp) }
            IconButton({ clipboard.setText(AnnotatedString(details)) }) { Icon(Icons.Rounded.ContentCopy, "کپی", tint = p.inkMuted, modifier = Modifier.size(17.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ServerSheet(vm: MainViewModel, s: UiState, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    val q = query.trim().lowercase()
    val filtered = s.servers.filter { it.name.lowercase().contains(q) || (it.description ?: "").lowercase().contains(q) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = if (p.isDark) Color(0xFF111522) else Color(0xFFF9FAFD)) {
        Column(Modifier.padding(horizontal = 18.dp)) {
            Text("سرورها", color = p.ink, fontSize = 22.sp, fontWeight = FontWeight.Black)
            Text("${s.servers.size} مسیر در دسترس؛ پینگ با درخواست واقعی سنجیده می‌شود.", color = p.inkMuted, fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(16.dp),
                placeholder = { Text("جستجوی کشور یا نام سرور…") }, leadingIcon = { Icon(Icons.Rounded.Search, null, tint = p.accent) },
                trailingIcon = { if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(Icons.Rounded.Close, "پاک کردن") } })
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(vm::testAll, Modifier.weight(1f), enabled = !s.testingAll && s.servers.isNotEmpty()) {
                    if (s.testingAll) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp) else Icon(Icons.Rounded.Bolt, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp)); Text("تست همه")
                }
                FilledTonalButton(vm::refreshServers, Modifier.weight(1f), enabled = !s.loading && !s.refreshing) {
                    if (s.refreshing) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp) else Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("به‌روزرسانی فهرست")
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("${filtered.size} از ${s.servers.size} سرور", color = p.inkFaint, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            when {
                s.loading && s.servers.isEmpty() -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                filtered.isEmpty() -> Text("سروری با این عبارت پیدا نشد.", color = p.inkMuted, modifier = Modifier.fillMaxWidth().padding(32.dp), textAlign = TextAlign.Center)
                else -> LazyColumn(Modifier.fillMaxWidth().heightIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 28.dp)) {
                    items(filtered, key = { it.id }) { server ->
                        ServerRow(server, s, onSelect = {
                            if (s.canSelectServer) {
                                scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                                vm.selectServer(server)
                            }
                        }, onTest = { vm.testServer(server) })
                    }
                }
            }
            s.listError?.let { ErrorCard(it); Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ServerRow(server: ServerItem, s: UiState, onSelect: () -> Unit, onTest: () -> Unit) {
    val p = LocalPalette.current
    val chosen = server.id == s.selectedId
    val testing = server.id in s.pingTesting
    val ping = s.pingResults[server.id]
    GlassCard(Modifier.fillMaxWidth(), onClick = onSelect, radius = 18.dp, padding = 12.dp,
        fill = if (chosen) p.accent.copy(alpha = .12f) else p.surface, borderColor = if (chosen) p.accent.copy(alpha = .6f) else p.border) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ServerAvatar(server, highlighted = chosen)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(server.name, color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (chosen) { Spacer(Modifier.width(6.dp)); Icon(Icons.Rounded.CheckCircle, null, tint = p.accent, modifier = Modifier.size(16.dp)) }
                }
                server.description?.takeIf { it.isNotEmpty() }?.let { Text(it, color = p.inkMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Badge(protocolLabel(server.config, server.name, server.description), p.accent2)
                    Spacer(Modifier.width(8.dp))
                    if (testing) CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 1.6.dp, color = p.accent)
                    else Box(Modifier.size(7.dp).clip(CircleShape).background(pingColor(ping)))
                    Spacer(Modifier.width(6.dp))
                    Text(when { testing -> "در حال تست"; ping == null -> "تست نشده"; ping < 0 -> "بدون پاسخ"; else -> "$ping ms" },
                        color = p.inkMuted, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, style = Ltr)
                }
            }
            IconButton(onTest, enabled = !testing && !s.testingAll) { Icon(Icons.Rounded.Speed, "تست پینگ", tint = if (testing || s.testingAll) p.inkFaint else p.accent) }
        }
    }
}
