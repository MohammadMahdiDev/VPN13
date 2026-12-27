package com.vpn13.vpn13_client.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.vpn13.vpn13_client.R
import kotlin.math.max
import kotlin.math.min

const val SALAWAT = "اللهم صل علی محمد و آل محمد الائمه و المهدیین و سلم تسلیما"

/**
 * «Aurora» backdrop: three slowly drifting colour fields, a faint star field and a
 * perspective grid horizon. When protected, the aurora warms into mint.
 */
@Composable
fun AmbientBackground(connected: Boolean, content: @Composable BoxScope.() -> Unit) {
    val p = LocalPalette.current
    val glow by animateColorAsState(if (connected) p.success.copy(alpha = if (p.isDark) .30f else .22f) else p.bgGlowA.copy(alpha = if (p.isDark) .70f else .75f), tween(1200), label = "glow")
    val glowC by animateColorAsState(if (connected) p.accent2.copy(alpha = .28f) else p.accent.copy(alpha = if (p.isDark) .22f else .16f), tween(1200), label = "glowC")
    // Static aurora: no per-frame redraw of the whole screen (smooth on mid-range phones).
    val drift = .5f
    val twinkle = .35f
    val stars = remember {
        val rnd = java.util.Random(13)
        List(46) { floatArrayOf(rnd.nextFloat(), rnd.nextFloat() * .62f, .6f + rnd.nextFloat() * 1.4f, rnd.nextFloat()) }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(p.bg)
            .background(Brush.verticalGradient(listOf(p.bgGlowA.copy(alpha = if (p.isDark) .28f else .35f), Color.Transparent, p.bgGlowB.copy(alpha = if (p.isDark) .22f else .30f))))
            .drawBehind {
                val w = size.width; val h = size.height
                val dx = (drift - .5f) * w * .18f
                drawCircle(Brush.radialGradient(listOf(glow, Color.Transparent), center = Offset(w * .82f + dx, h * .10f), radius = w * .95f))
                drawCircle(Brush.radialGradient(listOf(p.bgGlowB.copy(alpha = if (p.isDark) .55f else .6f), Color.Transparent), center = Offset(w * .08f - dx, h * .78f), radius = w * .85f))
                drawCircle(Brush.radialGradient(listOf(glowC, Color.Transparent), center = Offset(w * .35f + dx * .6f, h * .42f), radius = w * .55f))
                if (p.isDark) stars.forEach { st ->
                    val a = (.25f + .55f * kotlin.math.abs(kotlin.math.sin((twinkle + st[3]) * 3.14159f))) * .7f
                    drawCircle(Color.White.copy(alpha = a), radius = st[2] * density * .9f, center = Offset(st[0] * w, st[1] * h))
                }
                // Perspective grid horizon near the bottom.
                val horizon = h * .80f
                val line = (if (connected) p.success else p.accent).copy(alpha = if (p.isDark) .10f else .07f)
                for (i in 0..7) {
                    val y = horizon + (h - horizon) * (i / 7f) * (i / 7f)
                    drawLine(line, Offset(0f, y), Offset(w, y), strokeWidth = density * .8f)
                }
                for (i in -6..6) {
                    val xTop = w / 2f + i * w * .06f
                    val xBot = w / 2f + i * w * .26f
                    drawLine(line, Offset(xTop, horizon), Offset(xBot, h), strokeWidth = density * .8f)
                }
                drawRect(Brush.verticalGradient(listOf(p.bg, Color.Transparent), startY = horizon - 2f, endY = horizon + (h - horizon) * .5f), topLeft = Offset(0f, horizon - 2f), size = Size(w, (h - horizon) * .5f))
            },
        content = content,
    )
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, radius: Dp = 22.dp, borderColor: Color? = null, fill: Color? = null, padding: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(radius)
    Column(
        modifier
            .shadow(if (p.isDark) 6.dp else 14.dp, shape, ambientColor = p.accent.copy(alpha = if (p.isDark) .22f else .10f), spotColor = p.accent.copy(alpha = if (p.isDark) .22f else .14f))
            .clip(shape)
            .background(fill ?: p.surface)
            // Soft top sheen + light-catching edge: glass reads brighter at the top.
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (p.isDark) .07f else .45f), Color.Transparent)))
            .border(
                1.dp,
                if (borderColor != null) Brush.linearGradient(listOf(borderColor, borderColor))
                else Brush.verticalGradient(listOf(Color.White.copy(alpha = if (p.isDark) .20f else .85f), p.border)),
                shape,
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

/**
 * Cartouche: a band whose short ends come to a point — exact geometry of the
 * former app's CartoucheBorder (point = 14, clamped to half the height).
 */
class CartoucheShape(private val point: Dp = 14.dp, private val inset: Dp = 0.dp) : Shape {
    fun path(size: Size, density: Density, extraInset: Float = 0f): Path = with(density) {
        val i = inset.toPx() + extraInset
        val l = i; val t = i; val r = size.width - i; val b = size.height - i
        val pt = min(point.toPx(), (b - t) / 2f)
        val cy = (t + b) / 2f
        Path().apply {
            moveTo(l + pt, t); lineTo(r - pt, t); lineTo(r, cy); lineTo(r - pt, b); lineTo(l + pt, b); lineTo(l, cy); close()
        }
    }
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Generic(path(size, density))
}

/**
 * The salawat inscription band, replicated from the former `InscriptionBand`:
 * surface fill, 1.2dp outer stroke in the accent at 75 %, a second hairline
 * (60 % width, 60 % opacity) inset by 4dp, 24/9dp padding, ExtraBold
 * centred text in the accent colour.
 */
@Composable
fun InscriptionBand(text: String = SALAWAT, fontSize: Float = 12.5f, lineHeight: Float = 1.8f, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val line = p.inscription.copy(alpha = .75f)
    val shape = remember { CartoucheShape() }
    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(p.inscriptionFill)
            .drawBehind {
                val w = 1.2.dp.toPx()
                drawPath(shape.path(size, this, w / 2f), line, style = Stroke(w))
                drawPath(shape.path(size, this, 4.dp.toPx()), line.copy(alpha = line.alpha * .6f), style = Stroke(w * .6f))
            }
            .padding(horizontal = 24.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = p.inscription, fontSize = fontSize.sp, lineHeight = lineHeight.em, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
    }
}

/** «البیعة لله» flag in its framed badge (same framing as the former app). */
@Composable
fun FlagBadge(modifier: Modifier = Modifier, width: Dp = 44.dp, height: Dp = 28.dp) {
    val p = LocalPalette.current
    Box(
        modifier
            .semantics { contentDescription = "پرچم البیعة لله" }
            .clip(RoundedCornerShape(5.dp))
            .background(if (p.isDark) Color(0xFF111827) else Color.White)
            .border(1.dp, p.inscription.copy(alpha = .6f), RoundedCornerShape(5.dp))
            .padding(2.dp)
    ) {
        Image(
            painterResource(R.drawable.flag_albayah), contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(width, height).clip(RoundedCornerShape(3.dp)),
        )
    }
}

@Composable
fun BrandMark(size: Dp) {
    val p = LocalPalette.current
    Image(painterResource(if (p.isDark) R.drawable.vpn13_mark else R.drawable.vpn13_mark_light), contentDescription = "VPN13", modifier = Modifier.size(size))
}

@Composable
fun Wordmark(fontSize: Float = 20f) {
    val p = LocalPalette.current
    Text(
        androidx.compose.ui.text.buildAnnotatedString {
            append("VPN")
            pushStyle(androidx.compose.ui.text.SpanStyle(color = p.accent2)); append("13"); pop()
        },
        color = p.ink, fontSize = fontSize.sp, fontWeight = FontWeight.Black, letterSpacing = .5.sp,
        style = androidx.compose.ui.text.TextStyle(textDirection = androidx.compose.ui.text.style.TextDirection.Ltr),
    )
}

enum class PowerMode { Idle, Working, Connected }

/**
 * Power orb: a conic gradient ring that rotates, orbiting sparks while connecting,
 * sonar waves radiating when protected, and a glassy 3D core.
 */
@Composable
fun PowerButton(mode: PowerMode, enabled: Boolean, cancellable: Boolean, waiting: Boolean, onClick: () -> Unit, size: Dp = 210.dp) {
    val p = LocalPalette.current
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .94f else 1f, tween(140), label = "press")
    val connected = mode == PowerMode.Connected
    val working = mode == PowerMode.Working
    val tint by animateColorAsState(if (connected) p.success else p.accent, tween(500), label = "tint")
    val tint2 by animateColorAsState(if (connected) p.accent2 else p.accent2, tween(500), label = "tint2")
    // Idle: fully static (no frame loop). Working/connected: light infinite animations only.
    var spin = 0f; var wave = 0f; var pulse = 1f
    if (working || connected) {
        val infinite = rememberInfiniteTransition(label = "power")
        spin = infinite.animateFloat(0f, 360f, infiniteRepeatable(tween(if (working) 1100 else 12000, easing = LinearEasing)), label = "spin").value
        wave = infinite.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "wave").value
        pulse = infinite.animateFloat(.65f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse").value
    }
    val glowAlpha by animateFloatAsState(if (connected) 1f else if (working) .65f else .3f, tween(700), label = "glowA")
    val icon = when { waiting -> Icons.Rounded.HourglassTop; cancellable -> Icons.Rounded.Close; else -> Icons.Rounded.PowerSettingsNew }

    Box(
        Modifier.size(size).scale(scale)
            .semantics { contentDescription = if (connected) "قطع اتصال" else if (cancellable) "لغو اتصال" else "اتصال" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2f
            val ringR = r * .74f
            // Halo
            drawCircle(Brush.radialGradient(listOf(tint.copy(alpha = .42f * glowAlpha * (if (connected) pulse else 1f)), Color.Transparent), radius = r), radius = r)
            // Sonar waves when protected
            if (connected) for (k in 0..2) {
                val f = (wave + k / 3f) % 1f
                drawCircle(tint.copy(alpha = (1f - f) * .45f), radius = ringR + (r - ringR) * f * 1.05f, style = Stroke(1.6.dp.toPx() * (1f - f) + .5f))
            }
            // Track + tick marks
            drawCircle(tint.copy(alpha = .14f), radius = ringR, style = Stroke(10.dp.toPx()))
            for (i in 0 until 60) {
                val ang = Math.toRadians(i * 6.0 + spin * .15).toFloat()
                val inner = ringR + 9.dp.toPx(); val outer = inner + (if (i % 5 == 0) 6.dp.toPx() else 3.dp.toPx())
                drawLine(tint.copy(alpha = if (i % 5 == 0) .45f else .2f),
                    Offset(center.x + inner * kotlin.math.cos(ang), center.y + inner * kotlin.math.sin(ang)),
                    Offset(center.x + outer * kotlin.math.cos(ang), center.y + outer * kotlin.math.sin(ang)), strokeWidth = 1.2.dp.toPx())
            }
            // Rotating conic ring
            rotate(spin) {
                drawCircle(
                    Brush.sweepGradient(listOf(Color.Transparent, tint2.copy(alpha = .9f), tint, Color.Transparent)),
                    radius = ringR, style = Stroke(if (working) 5.dp.toPx() else 4.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            if (connected) drawCircle(tint.copy(alpha = .9f), radius = ringR, style = Stroke(2.dp.toPx()))
            // Orbiting sparks while connecting
            if (working) for (k in 0..2) {
                val ang = Math.toRadians((spin * 1.6 + k * 120).toDouble()).toFloat()
                val pos = Offset(center.x + ringR * kotlin.math.cos(ang), center.y + ringR * kotlin.math.sin(ang))
                drawCircle(Brush.radialGradient(listOf(Color.White, tint2.copy(alpha = .0f)), center = pos, radius = 9.dp.toPx()), radius = 9.dp.toPx(), center = pos)
            }
        }
        val inner = size * .56f
        Box(
            Modifier.size(inner).clip(CircleShape)
                .background(
                    if (connected) Brush.linearGradient(listOf(p.success, p.accent2))
                    else if (working) Brush.linearGradient(listOf(p.accent, p.accent2))
                    else Brush.linearGradient(listOf(p.surfaceStrong, p.surface))
                )
                .drawBehind {
                    // glassy highlight
                    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = if (connected || working) .38f else .16f), Color.Transparent),
                        center = Offset(this.size.width * .32f, this.size.height * .26f), radius = this.size.width * .55f))
                }
                .border(1.dp, if (connected || working) Color.White.copy(alpha = .3f) else p.border, CircleShape)
                .clickable(interaction, indication = null, enabled = enabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress); onClick()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = if (connected) Color(0xFF06231A) else if (working) Color.White else if (enabled || waiting) tint else p.inkFaint, modifier = Modifier.size(inner * .40f))
        }
    }
}

/** Live speed chart: smoothed download area + upload line. */
@Composable
fun SpeedChart(down: List<Float>, up: List<Float>, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Canvas(modifier) {
        val n = max(down.size, 2)
        val maxV = max(1f, max(down.maxOrNull() ?: 0f, up.maxOrNull() ?: 0f)) * 1.15f
        val step = size.width / (60 - 1).toFloat()
        fun pathOf(values: List<Float>, close: Boolean): Path {
            val path = Path()
            if (values.isEmpty()) return path
            val start = size.width - step * (values.size - 1)
            values.forEachIndexed { i, v ->
                val x = start + i * step
                val y = size.height - (v / maxV) * size.height
                if (i == 0) path.moveTo(x, y) else {
                    val px = start + (i - 1) * step
                    val py = size.height - (values[i - 1] / maxV) * size.height
                    path.cubicTo((px + x) / 2, py, (px + x) / 2, y, x, y)
                }
            }
            if (close) { path.lineTo(size.width, size.height); path.lineTo(start, size.height); path.close() }
            return path
        }
        for (g in 1..3) {
            val y = size.height * g / 4f
            drawLine(p.border, Offset(0f, y), Offset(size.width, y), 1f)
        }
        if (n >= 2 && down.isNotEmpty()) {
            drawPath(pathOf(down, true), Brush.verticalGradient(listOf(p.download.copy(alpha = .35f), Color.Transparent)))
            drawPath(pathOf(down, false), p.download, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
            drawPath(pathOf(up, false), p.upload, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

@Composable
fun Badge(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text, color = color, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = .4.sp,
        modifier = modifier.clip(RoundedCornerShape(6.dp)).background(color.copy(alpha = .14f)).padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

@Composable
fun pingColor(ping: Int?): Color {
    val p = LocalPalette.current
    return when {
        ping == null -> p.inkFaint
        ping < 0 -> p.danger
        ping < 300 -> p.success
        ping < 800 -> p.warning
        else -> p.danger
    }
}

// ───────────── formatting & mapping helpers (ported from home.dart) ─────────────

fun bytesText(n: Long): String = when {
    n < 1024 -> "$n B"
    n < 1048576 -> String.format(java.util.Locale.US, "%.1f KB", n / 1024.0)
    n < 1073741824 -> String.format(java.util.Locale.US, "%.1f MB", n / 1048576.0)
    else -> String.format(java.util.Locale.US, "%.2f GB", n / 1073741824.0)
}

fun speedText(n: Long) = "${bytesText(n)}/s"

fun durationText(ms: Long): String {
    val s = ms / 1000
    return String.format(java.util.Locale.US, "%02d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60)
}

data class FriendlyError(val title: String, val hint: String)

fun friendlyError(raw: String): FriendlyError {
    val lower = raw.lowercase()
    return when {
        raw.contains("مجوز VPN") -> FriendlyError("اجازهٔ ساخت VPN داده نشد", "برای اتصال، پیام درخواست مجوز VPN اندروید را تأیید کنید.")
        raw.contains("فهرست ذخیره‌شده") -> FriendlyError("به‌روزرسانی فهرست سرورها انجام نشد", "فعلاً فهرست ذخیره‌شده نمایش داده می‌شود؛ بعداً دوباره تلاش کنید.")
        raw.contains("فهرست سرورها") -> FriendlyError("فهرست سرورها دریافت نشد", "اتصال اینترنت را بررسی کنید و فهرست را دوباره به‌روز کنید.")
        raw.contains("مهلت") || lower.contains("timeout") || lower.contains("timed out") -> FriendlyError("سرور به‌موقع پاسخ نداد", "ممکن است سرور شلوغ یا مسدود باشد؛ سرور دیگری را امتحان کنید.")
        raw.contains("درخواست آزمایشی") -> FriendlyError("این سرور فعلاً در دسترس نیست", "تست اتصال ناموفق بود؛ سرور دیگری انتخاب کنید یا کمی بعد دوباره تلاش کنید.")
        listOf("socketexception", "unknownhost", "failed host lookup", "network is unreachable", "connection refused").any { lower.contains(it) } ->
            FriendlyError("ارتباط شبکه برقرار نشد", "اینترنت دستگاه را بررسی کنید و دوباره تلاش کنید.")
        lower.contains("aether") -> FriendlyError("هسته Aether با خطا متوقف شد", "سرور دیگری را امتحان کنید یا از تنظیمات، گزارش عیب‌یابی بفرستید.")
        lower.contains("xray") -> FriendlyError("هسته اتصال با خطا متوقف شد", "دوباره وصل شوید یا سرور دیگری را امتحان کنید.")
        else -> FriendlyError("اتصال برقرار نشد", "سرور دیگری را امتحان کنید؛ اگر مشکل ادامه داشت جزئیات فنی را برای پشتیبانی بفرستید.")
    }
}

private val countryKeywords = linkedMapOf(
    "DE" to listOf("germany", "german", "frankfurt", "آلمان"), "NL" to listOf("netherlands", "holland", "amsterdam", "هلند"),
    "FI" to listOf("finland", "helsinki", "فنلاند"), "FR" to listOf("france", "paris", "فرانسه"),
    "GB" to listOf("united kingdom", "uk", "england", "london", "انگلیس", "بریتانیا"), "US" to listOf("united states", "usa", "america", "آمریکا", "امریکا"),
    "CA" to listOf("canada", "کانادا"), "TR" to listOf("turkey", "turkiye", "istanbul", "ترکیه"), "AE" to listOf("emirates", "uae", "dubai", "امارات", "دبی"),
    "SE" to listOf("sweden", "stockholm", "سوئد"), "NO" to listOf("norway", "نروژ"), "DK" to listOf("denmark", "دانمارک"),
    "CH" to listOf("switzerland", "zurich", "سوئیس"), "AT" to listOf("austria", "vienna", "اتریش"), "PL" to listOf("poland", "warsaw", "لهستان"),
    "IT" to listOf("italy", "milan", "ایتالیا"), "ES" to listOf("spain", "madrid", "اسپانیا"), "RU" to listOf("russia", "moscow", "روسیه"),
    "AM" to listOf("armenia", "yerevan", "ارمنستان"), "GE" to listOf("georgia", "tbilisi", "گرجستان"), "LT" to listOf("lithuania", "لیتوانی"),
    "LV" to listOf("latvia", "لتونی"), "EE" to listOf("estonia", "استونی"), "RO" to listOf("romania", "رومانی"), "BG" to listOf("bulgaria", "بلغارستان"),
    "CZ" to listOf("czech", "prague", "چک"), "HU" to listOf("hungary", "مجارستان"), "IE" to listOf("ireland", "ایرلند"), "BE" to listOf("belgium", "بلژیک"),
    "QA" to listOf("qatar", "قطر"), "IN" to listOf("india", "هند"), "SG" to listOf("singapore", "سنگاپور"), "HK" to listOf("hong kong", "هنگ کنگ"),
    "JP" to listOf("japan", "tokyo", "ژاپن"), "KR" to listOf("korea", "seoul", "کره"), "AU" to listOf("australia", "استرالیا"), "BR" to listOf("brazil", "برزیل"),
)

fun serverFlag(name: String, description: String?): String? {
    val text = "$name ${description ?: ""}"
    val cps = text.codePoints().toArray()
    for (i in 0 until cps.size - 1) {
        if (cps[i] in 0x1F1E6..0x1F1FF && cps[i + 1] in 0x1F1E6..0x1F1FF) return String(cps, i, 2)
    }
    val lower = text.lowercase()
    for ((code, words) in countryKeywords) for (k in words) {
        val hit = if (Regex("^[a-z ]+$").matches(k)) Regex("(^|[^a-z])$k($|[^a-z])").containsMatchIn(lower) else lower.contains(k)
        if (hit) return String(code.map { 0x1F1E6 + (it - 'A') }.toIntArray(), 0, 2)
    }
    return null
}

/** Protocol badge text, same detection as the former `_protocolTag`. */
fun protocolLabel(config: String, name: String, description: String?): String {
    val c = config.trimStart().lowercase()
    val hint = "${description ?: ""} $name".lowercase()
    fun has(k: String) = c.startsWith("$k://") || c.contains("\"type\":\"$k\"") || c.contains("\"type\": \"$k\"") ||
        c.contains("\"protocol\":\"$k\"") || c.contains("\"protocol\": \"$k\"") || hint.contains(k)
    if (c.startsWith("aether://") || hint.contains("aether")) {
        val proto = Regex("protocol=([a-z\\-]+)").find(c)?.groupValues?.get(1)
        return when (proto) { "wg-over-masque" -> "AETHER • WG/MASQUE"; "mim" -> "AETHER • MIM"; "wireguard", "wg" -> "AETHER • WG"; else -> "AETHER" }
    }
    if (c.startsWith("[interface]") || hint.contains("amneziawg")) return "AMNEZIAWG"
    return when {
        has("vless") -> "VLESS"
        has("vmess") -> "VMESS"
        has("trojan") -> "TROJAN"
        has("hysteria2") || has("hy2") -> "HY2"
        has("shadowsocks") || has("ss") -> "SS"
        has("wireguard") -> "WG"
        else -> "V13"
    }
}


/** Status capsule: coloured dot + label; the colour tells the state at a glance. */
@Composable
fun StatusPill(text: String, color: Color, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val c by animateColorAsState(color, tween(450), label = "pill")
    Row(
        modifier.clip(RoundedCornerShape(50)).background(c.copy(alpha = if (p.isDark) .14f else .10f))
            .border(1.dp, c.copy(alpha = .38f), RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(c))
        Spacer(Modifier.width(8.dp))
        Text(text, color = c, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
    }
}

/** Small rounded info chip (ping, protocol, …). */
@Composable
fun InfoChip(text: String, modifier: Modifier = Modifier, color: Color? = null) {
    val p = LocalPalette.current
    Text(
        text, color = color ?: p.inkMuted, fontSize = 11.5.sp, fontWeight = FontWeight.Bold,
        style = androidx.compose.ui.text.TextStyle(textDirection = androidx.compose.ui.text.style.TextDirection.Content),
        modifier = modifier.clip(RoundedCornerShape(50)).background(p.surfaceStrong).border(1.dp, p.border, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

/** Round glass icon button used in the top bar. */
@Composable
fun GlassIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, tint: Color, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier.size(42.dp).clip(CircleShape).background(p.surface).border(1.dp, p.border, CircleShape)
            .clickable(onClick = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp)) }
}
