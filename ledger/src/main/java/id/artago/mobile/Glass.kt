package id.artago.mobile

import androidx.compose.foundation.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

val green = Color(0xFF85F5D5)
val paper = Color(0xFF102B37)
val ink = Color(0xFF08262F)
val muted = Color(0xFFB7CEDA)
val coral = Color(0xFFFFB5AA)
val line = Color(0x35D6F9FF)
val tint = Color(0x14DEFFFF)
val corners = RoundedCornerShape(18.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassTheme(font: FontFamily, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = green, onPrimary = ink, background = ink,
        onBackground = Color.White, surface = paper, onSurface = Color.White, onSurfaceVariant = muted,
        surfaceContainer = paper, surfaceContainerHigh = Color(0xF51B3947),
        primaryContainer = Color(0xFF255A5E), outline = Color(0x667DB4C6), error = coral)) {
        Box(Modifier.fillMaxSize().background(Color(0xFF06131F))) {
            Canvas(Modifier.fillMaxSize()) {
                fun glow(x: Float, y: Float, r: Float, c: Color) {
                    val p = Offset(x * size.width, y * size.height)
                    drawRect(Brush.radialGradient(listOf(c, c.copy(alpha = 0f)), p, r * size.width))
                }
                glow(.12f, .07f, .94f, Color(0xFF0B5059))
                glow(1.08f, .28f, .91f, Color(0xE5314179))
                glow(.91f, .19f, .36f, Color(0x882E8AC3))
                glow(.06f, .42f, .32f, Color(0x6635ADA5))
                glow(.86f, .72f, .5f, Color(0x78353380))
                glow(-.06f, .87f, .75f, Color(0xDB135F65))
            }
            CompositionLocalProvider(LocalContentColor provides Color.White, LocalRippleConfiguration provides null) {
                ProvideTextStyle(LocalTextStyle.current.copy(fontFamily = font, fontSize = 16.sp,
                    lineHeight = TextUnit.Unspecified, fontFeatureSettings = "tnum"), content)
            }
        }
    }
}

fun Modifier.frost(radius: Int = 22, strong: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius.dp)
    val colors = if (strong) listOf(Color(0x91358185), Color(0x4A36969D), Color(0x55254380))
        else listOf(Color(0x2FF0FFFF), Color(0x0DCCEEFF), Color(0x17BBDEFF))
    return clip(shape).polished(radius).background(Brush.linearGradient(colors))
}

// Keep the press overlay, clip, and fixed rim on the same radius.
fun Modifier.liquidFrost(radius: Int = 22, strong: Boolean = false, passive: Boolean = false,
    enabled: Boolean = true, gap: Dp = 10.dp): Modifier =
    liquid(enabled, passive, radius, gap = gap, rim = true).frost(radius, strong)

@Composable
fun Glass(modifier: Modifier = Modifier.liquid(passive = true, radius = 22, rim = true), body: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().frost().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp), content = body)
}

@Composable
fun Money(label: String, max: Int, color: Color = Color.White, modifier: Modifier = Modifier) {
    BasicText(visibleAmount(label), modifier.bounceOnChange(visibleAmount(label)), maxLines = 1, style = LocalTextStyle.current.copy(
        color = color, fontWeight = FontWeight.Medium, lineHeight = TextUnit.Unspecified,
        letterSpacing = (-0.035).em), autoSize = TextAutoSize.StepBased(11.sp, max.sp, 1.sp))
}

@Composable
fun Brand() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.ribbon), null, Modifier.size(36.dp))
        Text("ARTAGO", Modifier.padding(start = 8.dp), fontSize = 19.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun PageHeading(title: String) {
    Text(title, Modifier.padding(bottom = 16.dp), fontSize = 30.sp, fontWeight = FontWeight.Medium)
}

@Composable
fun Section(title: String) {
    Text(title, fontSize = 19.sp, fontWeight = FontWeight.Medium)
}

@Composable
fun BalanceCard(data: MonthBalance, details: () -> Unit) {
    val total = data.total
    Box(Modifier.fillMaxWidth().liquidFrost(26, strong = true).clickable(interactionSource = null, indication = null, onClick = details)) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            drawRect(Brush.radialGradient(listOf(Color(0x763CF9DA), Color.Transparent),
                Offset(w * .94f, h * .98f), w * .46f))
            repeat(34) { i ->
                val k = i / 33f
                val wave = Path().apply {
                    moveTo(w * .2f, h * 1.2f)
                    cubicTo(w * (.76f - k * .25f), h * (.68f + k * .33f),
                        w * (.86f + k * .2f), h * (1.3f - k), w * 1.07f, h * (.12f + k * .57f))
                }
                drawPath(wave, Color(0xFFAAFFF1).copy(alpha = .06f + k * k * .19f), style = Stroke(.7.dp.toPx()))
            }
        }
        Column(Modifier.padding(horizontal = 19.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Total saldo bulan ini",
                    Modifier.weight(1f), fontSize = 16.sp)
                Icon(Icons.Outlined.KeyboardArrowRight, "Rincian saldo")
            }
            Spacer(Modifier.height(3.dp))
            Money(when {
                total == null -> "Rp—"
                total < 0 -> signed(total)
                else -> rupiah(total)
            }, 39, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(4.dp))
            Text(data.dates.caption(), color = green, fontSize = 14.sp)
            Text("Dihitung hingga " + data.through.format(dateFmt), fontSize = 13.sp)
            if (data.missing.isNotEmpty()) Text("${data.missing.size} rekening belum dihitung · Isi saldo awal →",
                color = Color(0xFFFFDEAA), fontSize = 13.sp)
            else if (total == null) Text("Tambahkan sumber dana untuk mulai", fontSize = 13.sp)
        }
    }
}

@Composable
fun RangeControl(mode: Int, period: Period, pick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (mode == 3) "Periode" else "Arus kas", Modifier.weight(1f), fontWeight = FontWeight.Medium)
        GlassButton(pick) {
            Text(if (mode == 3) period.from.format(dateFmt) + " – " + period.to.format(dateFmt) else periods[mode])
            Icon(Icons.Outlined.ArrowDropDown, null)
        }
    }
}

@Composable
fun CashFlow(entries: List<Entry>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(true, false).forEach { incoming ->
            val color = if (incoming) green else coral
            Column(Modifier.weight(1f).liquidFrost(passive = true).padding(14.dp)) {
                Text(if (incoming) "↙  Pemasukan" else "↗  Pengeluaran", fontSize = 14.sp, color = color)
                Spacer(Modifier.height(6.dp))
                Money(rupiah(entries.sumOf { if (incoming) it.incoming else it.outgoing }), 22, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
fun WalletRow(account: Account, balance: Long?, edit: () -> Unit) {
    Row(Modifier.fillMaxWidth().liquidFrost(20).clickable(interactionSource = null, indication = null, onClick = edit).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).frost(14, true), contentAlignment = Alignment.Center) {
            Text(account.name.take(1).uppercase(), color = green, fontWeight = FontWeight.Medium)
        }
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(account.name, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text(when {
                !account.active -> "Nonaktif"
                account.appId == null -> account.type + " · Manual"
                else -> "Terhubung"
            }, color = muted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        if (balance == null) Text("Isi saldo awal", color = green, fontSize = 14.sp)
        else Box(Modifier.weight(.88f), contentAlignment = Alignment.CenterEnd) {
            Money(if (balance < 0) signed(balance) else rupiah(balance), 18, green)
        }
        Icon(Icons.Outlined.KeyboardArrowRight, "Ubah sumber dana", tint = muted)
    }
}

@Composable
fun Movement(e: Entry, names: Map<Long,String>, showDate: Boolean, open: () -> Unit) {
    val color = when(e.kind) { Kind.IN -> green; Kind.OUT -> coral; Kind.MOVE -> Color(0xFFB7C7FF) }
    Row(Modifier.fillMaxWidth().liquidFrost(20).clickable(interactionSource = null, indication = null, onClick = open).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).background(color.copy(alpha = .13f), CircleShape), contentAlignment = Alignment.Center) {
            Text(when(e.kind) { Kind.IN -> "↙"; Kind.OUT -> "↗"; Kind.MOVE -> "⇄" }, color = color, fontSize = 21.sp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1.1f)) {
            Text(e.note.ifBlank { e.category.ifBlank { e.kind.label } }, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(names[e.source].orEmpty() + (e.target?.let { " → " + names[it] } ?: ""),
                color = muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text((if (showDate) e.local().format(dateFmt) else e.local().format(clockFmt)) +
                when { e.automatic == true -> " · Otomatis"; e.origin != null -> " · Notifikasi"; else -> " · Manual" }, color = muted, fontSize = 12.sp)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Money(when (e.kind) {
                Kind.IN -> signed(e.amount)
                Kind.OUT -> signed(-e.amount)
                Kind.MOVE -> rupiah(e.amount)
            }, 17, color)
            if (e.fee > 0) Money("Biaya " + rupiah(e.fee), 13, muted)
        }
    }
}

@Composable
fun Dock(tab: Int, backdrop: androidx.compose.ui.graphics.layer.GraphicsLayer?, switch: (Int) -> Unit) {
    val labels = listOf("Beranda", "Transaksi", "Pengaturan", "Laporan")
    val icons = listOf(Icons.Outlined.Home, Icons.Outlined.List, Icons.Outlined.Settings)
    Column(Modifier.padding(start = dockInset, end = dockInset, bottom = dockBottom, top = 10.dp)) {
        val order = listOf(0, 1, 3, 2)
        LensRow(order.indexOf(tab), 4, { switch(order[it]) }, dock = true, backdrop = backdrop) { preview, held ->
            order.forEach { i ->
                val title = labels[i]
                val color by animateColorAsState(if (order[preview] == i) green else Color(0xFFE2F1FA), tween(90), label = "tab")
                val zoom = animateFloatAsState(if (held && order[preview] == i) 1.13f else 1f,
                    spring(.57f, 620f), label = "tab lift")
                Column(Modifier.weight(1f).graphicsLayer {
                    scaleX = zoom.value
                    scaleY = zoom.value
                }.clip(corners)
                    .clickable(interactionSource = null, indication = null) { switch(i) }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (i == 3) Canvas(Modifier.size(24.dp)) {
                        listOf(.36f,.8f,.57f).forEachIndexed { index, h ->
                            val x = size.width * (.22f + index * .28f)
                            drawLine(color, Offset(x, size.height * .84f), Offset(x, size.height * (.84f - h)), 3.dp.toPx(), StrokeCap.Round)
                        }
                    } else Icon(icons[i], null, tint = color)
                    Text(title, color = color, fontSize = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
