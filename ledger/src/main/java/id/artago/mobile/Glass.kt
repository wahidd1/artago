@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

val paper = Color(0xFF203F40)
val ink = Color(0xFF082829)
private val pearl = Color(0xFFDFEFEB)
private val salmon = Color(0xFFFFBDA6)
private val mist = Color(0xFFDFEBE9)
val primaryAccent @Composable get() = MaterialTheme.colorScheme.primary
val coral @Composable get() = MaterialTheme.colorScheme.error
val muted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val line @Composable get() = MaterialTheme.colorScheme.outlineVariant
val tint @Composable get() = MaterialTheme.colorScheme.surfaceVariant
val foreground @Composable get() = MaterialTheme.colorScheme.onSurface
val onAccent @Composable get() = MaterialTheme.colorScheme.onPrimary
val LocalSmoke = staticCompositionLocalOf { false }
private val lightPalette = lightColorScheme(
    primary = Color(0xFF0B3838), onPrimary = Color.White, error = Color(0xFF6B2015),
    surface = Color(0xFFAAC1BF), onSurface = ink, onSurfaceVariant = Color(0xFF203C3B),
    surfaceVariant = Color(0x10082D2F), outlineVariant = Color(0x24103B39),
    outline = Color(0xFF477070), surfaceContainerHigh = Color(0xFFAAC1BF),
    primaryContainer = Color(0xFFBDD3CF), onPrimaryContainer = ink,
    secondaryContainer = Color(0xFF91AFAD), onSecondaryContainer = ink)

@Composable
fun Smoke(content: @Composable () -> Unit) {
    val style = LocalTextStyle.current
    MaterialTheme(colorScheme = lightPalette) {
        CompositionLocalProvider(LocalSmoke provides true, LocalContentColor provides ink,
            LocalRippleConfiguration provides null, LocalTextStyle provides style, content = content)
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, padding: Dp = 16.dp, gap: Dp = 12.dp,
          content: @Composable ColumnScope.() -> Unit) {
    Smoke {
        Column(modifier.fillMaxWidth().matteGlass()
            .padding(padding), verticalArrangement = Arrangement.spacedBy(gap), content = content)
    }
}

// Keep the sheet legible even when the device disables cross-window blur.
internal fun Modifier.overlayGlass(shape: Shape): Modifier = clip(shape)
    .background(Brush.linearGradient(listOf(Color(0xD6C2D5D1), Color(0xD799B5B3), Color(0xE2ABC5C0))))
    .border(1.dp, Brush.linearGradient(listOf(Color(0xAAEFFAF8), Color(0x22FFFFFF),
        Color(0x68C6E4DF))), shape)

// Blur Artago's own layer. Some launchers disable WindowManager cross-window blur
// even when the device supports hardware RenderEffects. Count nested sheets.
private val LocalOverlayCount = staticCompositionLocalOf<MutableIntState?> { null }

@Composable
private fun Backdrop(content: @Composable () -> Unit) {
    val overlays = remember { mutableIntStateOf(0) }
    val radius = animateFloatAsState(
        if (overlays.intValue > 0 && android.os.Build.VERSION.SDK_INT >= 31) 10f else 0f,
        tween(180), label = "sheet backdrop")
    CompositionLocalProvider(LocalOverlayCount provides overlays) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            val pixels = radius.value.dp.toPx()
            renderEffect = if (pixels >= 1f) BlurEffect(pixels, pixels, TileMode.Clamp) else null
        }) { content() }
    }
}

@Composable
internal fun OverlayBlur() {
    val count = LocalOverlayCount.current ?: return
    DisposableEffect(count) {
        count.intValue++
        onDispose { count.intValue-- }
    }
}

@Composable
fun ArtagoDialog(onDismissRequest: () -> Unit, title: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit, text: (@Composable () -> Unit)? = null,
    dismissButton: (@Composable () -> Unit)? = null) {
    Smoke {
        val family = LocalTextStyle.current.fontFamily
        AlertDialog(onDismissRequest = onDismissRequest, shape = RoundedCornerShape(26.dp),
            modifier = Modifier.overlayGlass(RoundedCornerShape(26.dp)),
            containerColor = Color.Transparent, tonalElevation = 0.dp,
            title = { OverlayBlur(); ProvideTextStyle(LocalTextStyle.current.copy(fontFamily = family,
                fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.Medium), title) },
            text = text?.let { body -> { ProvideTextStyle(LocalTextStyle.current.copy(
                fontFamily = family, fontSize = 15.sp, lineHeight = 21.sp), body) } },
            confirmButton = confirmButton, dismissButton = dismissButton)
    }
}

val corners = RoundedCornerShape(16.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassTheme(font: FontFamily, content: @Composable () -> Unit) {
    val base = Typography()
    val types = remember(font) {
        base.copy(
            bodySmall = base.bodySmall.copy(fontFamily = font),
            bodyMedium = base.bodyMedium.copy(fontFamily = font),
            bodyLarge = base.bodyLarge.copy(fontFamily = font),
            labelSmall = base.labelSmall.copy(fontFamily = font),
            labelMedium = base.labelMedium.copy(fontFamily = font),
            labelLarge = base.labelLarge.copy(fontFamily = font),
            titleSmall = base.titleSmall.copy(fontFamily = font),
            titleMedium = base.titleMedium.copy(fontFamily = font),
            titleLarge = base.titleLarge.copy(fontFamily = font),
            headlineSmall = base.headlineSmall.copy(fontFamily = font)
        )
    }
    MaterialTheme(typography = types, colorScheme = darkColorScheme(primary = pearl, onPrimary = ink, background = ink,
        onBackground = Color.White, surface = paper, onSurface = Color.White, onSurfaceVariant = mist,
        surfaceVariant = Color(0x1BB9D6D1), outlineVariant = Color(0x25B7D2CC),
        surfaceContainer = paper, surfaceContainerHigh = Color(0xFF365555),
        primaryContainer = Color(0xFF446B69), outline = Color(0x66ABCECA), error = salmon)) {
        // A stationary sheet of tinted glass. Keep the reading area dark,
        // with daylight at the ends rather than a moving wash behind controls.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
            0f to Color(0xFF718786), .13f to Color(0xFF3D6060),
            .38f to Color(0xFF183F40), .67f to Color(0xFF1D4141),
            .91f to Color(0xFF425F5E), 1f to Color(0xFF889C99)))) {
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                0f to Color(0x14082525), .67f to Color.Transparent, 1f to Color(0x16E2EDEB))))
            CompositionLocalProvider(LocalContentColor provides Color.White, LocalRippleConfiguration provides null) {
                ProvideTextStyle(LocalTextStyle.current.copy(fontFamily = font, fontSize = 16.sp,
                    lineHeight = TextUnit.Unspecified, fontFeatureSettings = "tnum")) { Backdrop(content) }
            }
        }
    }
}

@Composable
fun Modifier.frost(radius: Int = 22, strong: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius.dp)
    if (LocalSmoke.current) return clip(shape).background(if (strong) Color(0xFFC1D4D0) else tint)
    val colors = if (strong) listOf(Color(0x544F7676), Color(0x595E8380))
        else listOf(Color(0x39D4E5E1), Color(0x20B5D0CB))
    return clip(shape).background(Brush.linearGradient(colors))
}

// Keep the press overlay, clip, and fixed rim on the same radius.
@Composable
fun Modifier.liquidFrost(radius: Int = 22, strong: Boolean = false, passive: Boolean = false,
    enabled: Boolean = true, gap: Dp = 10.dp): Modifier =
    liquid(enabled, passive, radius, gap = gap, rim = true).frost(radius, strong)

@Composable
fun Glass(modifier: Modifier = Modifier.liquid(passive = true, radius = 22, rim = true), body: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().frost().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = body)
}

@Composable
fun Money(label: String, max: Int, color: Color = foreground, modifier: Modifier = Modifier) {
    BasicText(label, modifier.bounceOnChange(label), maxLines = 1, style = LocalTextStyle.current.copy(
        color = color, fontWeight = FontWeight.Medium, lineHeight = TextUnit.Unspecified,
        letterSpacing = if (max >= 24) (-.025).em else 0.sp), autoSize = TextAutoSize.StepBased(11.sp, max.sp, 1.sp))
}

@Composable
fun Brand(today: java.time.LocalDate) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.artago_logo), null, Modifier.size(36.dp))
        Column(Modifier.padding(start = 12.dp)) {
            Text("Artago", fontSize = 20.sp, fontWeight = FontWeight.Medium)
            Text(today.format(dateFmt), color = muted, fontSize = 12.sp)
        }
    }
}

@Composable
fun PageHeading(title: String) {
    Text(title, Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 20.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontSize = 20.sp, fontWeight = FontWeight.Medium)
}

@Composable
fun Section(title: String) {
    Text(title, fontSize = 18.sp, fontWeight = FontWeight.Medium)
}

@Composable
fun SearchTransactions(query: String, autofocus: Boolean, update: (String) -> Unit) {
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    Row(Modifier.fillMaxWidth().liquid(radius = 28, nativeDrag = true)
        .background(smoke, CircleShape).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).background(ink, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Search, null, tint = pearl, modifier = Modifier.size(20.dp))
        }
        androidx.compose.foundation.text.BasicTextField(query, update, singleLine = true,
            modifier = Modifier.weight(1f).focusRequester(focus).padding(horizontal = 12.dp).heightIn(min = 40.dp),
            textStyle = LocalTextStyle.current.copy(color = ink, fontSize = 15.sp), cursorBrush = SolidColor(ink),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text("Cari transaksi", fontSize = 15.sp, color = secondaryInk)
                    field()
                }
            })
        if (query.isNotEmpty()) Icon(Icons.Outlined.Close, "Hapus pencarian", tint = ink,
            modifier = Modifier.liquid().clickable { update("") }.padding(10.dp))
    }
    LaunchedEffect(autofocus) { if (autofocus) focus.requestFocus() }
}

@Composable
fun OverviewHeader(today: java.time.LocalDate, search: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Brand(today)
        Spacer(Modifier.weight(1f))
        GlassIcon(search) { Icon(Icons.Outlined.Search, "Cari transaksi") }
    }
}

@Composable
private fun BalanceVisibility(hidden: Boolean, toggle: () -> Unit) {
    val description = if (hidden) "Tampilkan saldo" else "Sembunyikan saldo"
    val color = primaryAccent
    Box(Modifier.size(48.dp).liquid(radius = 24)
        .clickable(interactionSource = null, indication = null,
            role = androidx.compose.ui.semantics.Role.Button, onClick = toggle),
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(23.dp), contentDescription = description) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round)
            val outline = Path().apply {
                moveTo(.05f * w, center.y)
                cubicTo(.27f * w, .1f * h, .73f * w, .1f * h, .95f * w, center.y)
                cubicTo(.73f * w, .9f * h, .27f * w, .9f * h, .05f * w, center.y)
                close()
            }
            drawPath(outline, color, style = stroke)
            if (hidden) drawLine(color, Offset(.12f * w, .12f * h), Offset(.88f * w, .88f * h),
                stroke.width, StrokeCap.Round)
            else drawCircle(color, .13f * w, style = stroke)
        }
    }
}

@Composable
fun BalanceCard(total: Long?, missing: Boolean, hidden: Boolean, toggle: () -> Unit, details: () -> Unit) {
    Column(Modifier.fillMaxWidth().liquid(radius = 24, passive = true)
        .clickable(interactionSource = null, indication = null, onClick = details)
        .padding(horizontal = 4.dp).padding(bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Total saldo", color = muted, fontSize = 16.sp)
            BalanceVisibility(hidden, toggle)
            Spacer(Modifier.weight(1f))
            if (missing) Icon(Icons.Outlined.Info, "Ada rekening belum dihitung",
                tint = Color(0xFFFFDEAA), modifier = Modifier.size(20.dp))
            Icon(Icons.Outlined.KeyboardArrowRight, "Rincian saldo")
        }
        Money(when {
            hidden -> "••••••"
            total == null -> "Rp—"
            total < 0 -> signed(total)
            else -> rupiah(total)
        }, 46, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun AddAction(label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().liquid(radius = 28, rim = true).matteGlass(28)
        .clickable(interactionSource = null, indication = null,
            role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
        .heightIn(min = 56.dp).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Add, null, tint = pearl,
            modifier = Modifier.size(40.dp).background(ink, CircleShape).padding(9.dp))
        Text(label, Modifier.weight(1f).padding(horizontal = 12.dp), color = ink,
            fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Icon(Icons.Outlined.KeyboardArrowRight, null, tint = secondaryInk,
            modifier = Modifier.padding(end = 8.dp).size(20.dp))
    }
}

@Composable
fun RangeControl(mode: Int, period: Period, pick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (mode == 3) "Periode" else "Arus kas", Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Medium)
        Row(Modifier.liquid(radius = 20).clickable(interactionSource = null, indication = null, onClick = pick)
            .heightIn(min = 48.dp).padding(start = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(if (mode == 3) period.from.format(dateFmt) + " – " + period.to.format(dateFmt) else periods[mode], color = muted, fontSize = 14.sp)
            Icon(Icons.Outlined.KeyboardArrowDown, null, tint = muted, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun CashFlow(entries: List<Entry>) {
    val income = entries.sumOf { it.incoming }
    val spending = entries.sumOf { it.outgoing }
    val total = income + spending
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(true, false).forEach { incoming ->
            val amount = if (incoming) income else spending
            val share = if (total > 0) amount.toFloat() / total else 0f
            val arc = animateFloatAsState(share, spring(.8f, 240f), label = "cash share")
            Panel(Modifier.weight(1f).liquid(passive = true, radius = 24), padding = 16.dp, gap = 4.dp) {
                Text(if (incoming) "Pemasukan" else "Pengeluaran", color = muted, fontSize = 14.sp)
                Money(rupiah(amount), 24, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    val shareLabel = kotlin.math.round(share * 100).toInt().toString() + "%"
                    Text(shareLabel, Modifier.background(ink.copy(alpha = .83f), CircleShape).padding(horizontal = 8.dp, vertical = 4.dp),
                        color = pearl, fontSize = 12.sp)
                    Spacer(Modifier.weight(1f))
                    val accent = if (incoming) Color(0xFF1E5855) else Color(0xFFC55C1C)
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize().padding(2.dp)) {
                            val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                            drawCircle(ink.copy(alpha = .14f), style = stroke)
                            drawArc(accent, -90f, arc.value * 360, false, style = stroke)
                        }
                        FinanceIcon(movementIcon(if (incoming) Kind.IN else Kind.OUT), Color.White,
                            Modifier.size(36.dp).background(accent, CircleShape).padding(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun WalletRow(account: Account, balance: Long?, edit: () -> Unit) {
    Panel(Modifier.liquid(radius = 24), padding = 0.dp) {
    Row(Modifier.fillMaxWidth().clickable(interactionSource = null, indication = null, onClick = edit).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).background(ink.copy(alpha = .09f), CircleShape), contentAlignment = Alignment.Center) {
            FinanceIcon(sourceIcon(account.type), primaryAccent, Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(account.name, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text(when {
                !account.active -> "Nonaktif"
                account.appId == null -> account.type + " · Manual"
                else -> "Terhubung"
            }, color = muted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        if (balance == null) Text("Isi saldo awal", color = primaryAccent, fontSize = 14.sp)
        else Box(Modifier.weight(.88f), contentAlignment = Alignment.CenterEnd) {
            Money(if (balance < 0) signed(balance) else rupiah(balance), 18, primaryAccent)
        }
        Icon(Icons.Outlined.KeyboardArrowRight, "Ubah sumber dana", tint = muted)
    }
    }
}

private val sheetInk = Color(0xFF0A2829)
private val ledgerSurface = Brush.horizontalGradient(listOf(Color(0xEBBDCFCB),
    Color(0xE4AFC2C0), Color(0xE5B4C7C5)))
private val secondaryInk = Color(0xFF263F3F)
internal val smoke = Brush.linearGradient(
    0f to Color(0xE5C9D5D3), .46f to Color(0xD7AEC1BF), 1f to Color(0xDDBACAC7))
private val edgeLight = Brush.linearGradient(listOf(Color(0x70F3F8F6),
    Color(0x0AF3F8F6), Color(0x34F3F8F6)))

internal fun Modifier.matteGlass(radius: Int = 24): Modifier {
    val shape = RoundedCornerShape(radius.dp)
    return clip(shape).background(smoke).border(1.dp, edgeLight, shape)
}

@Composable
fun RecentPanel(entries: List<Entry>, names: Map<Long, String>,
                all: () -> Unit, open: (Entry) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Transaksi terbaru", Modifier.weight(1f), color = foreground, fontSize = 18.sp, fontWeight = FontWeight.Medium)
            Row(Modifier.liquid().clickable(interactionSource = null, indication = null, onClick = all)
                .heightIn(min = 48.dp).padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Lihat semua", color = muted, fontSize = 14.sp)
                Icon(Icons.Outlined.KeyboardArrowRight, null, tint = muted, modifier = Modifier.size(20.dp))
            }
        }
        if (entries.isEmpty()) Text("Belum ada transaksi di periode ini.",
            Modifier.padding(vertical = 18.dp), color = muted)
        entries.forEachIndexed { index, e ->
            Movement(e, names, recent = true, divider = index > 0, first = index == 0, last = index == entries.lastIndex) { open(e) }
        }
    }
}

@Composable
fun Movement(e: Entry, names: Map<Long,String>, recent: Boolean, divider: Boolean,
             first: Boolean = false, last: Boolean = false, open: () -> Unit) {
    val color = ink
    val top = if (first) 24.dp else 0.dp
    val bottom = if (last) 24.dp else 0.dp
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(top, top, bottom, bottom))
        .background(ledgerSurface)) {
        if (divider) HorizontalDivider(Modifier.padding(start = 68.dp, end = 16.dp),
            color = ink.copy(alpha = .12f))
        Row(Modifier.fillMaxWidth().liquid(radius = 18, gap = 5.dp)
            .clickable(interactionSource = null, indication = null, onClick = open)
            .heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            val title = e.note.ifBlank { e.category.ifBlank { e.kind.label } }
            Box(Modifier.size(40.dp).background(Color(0x5691AAA7), CircleShape)
                .border(1.dp, Color(0x42FCFFFE), CircleShape), contentAlignment = Alignment.Center) {
                FinanceIcon(movementIcon(e.kind, e.category, e.adjustment == true), color, Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1.25f).padding(end = 8.dp)) {
                Text(title, color = sheetInk, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(names[e.source].orEmpty() + (e.target?.let { " → " + names[it] } ?: ""),
                    color = secondaryInk, fontSize = 12.sp, maxLines = if (recent) 1 else 2, overflow = TextOverflow.Ellipsis)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Money(when (e.kind) {
                    Kind.IN -> signed(e.amount)
                    Kind.OUT -> signed(-e.amount)
                    Kind.MOVE -> rupiah(e.amount)
                }, 16, color)
                if (recent) {
                    BasicText(e.local().format(dateFmt), maxLines = 1, softWrap = false,
                        style = LocalTextStyle.current.copy(color = secondaryInk),
                        autoSize = TextAutoSize.StepBased(11.sp, 12.sp, 1.sp))
                } else {
                    val origin = when {
                        e.automatic == true -> "Otomatis"
                        e.origin != null -> "Notifikasi"
                        else -> "Manual"
                    }
                    Text(e.local().format(clockFmt) + " · " + origin, color = secondaryInk, fontSize = 12.sp)
                    if (e.fee > 0) Money("Biaya " + rupiah(e.fee), 13, secondaryInk)
                }
            }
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
                val color by animateColorAsState(if (order[preview] == i) ink else Color(0xFFC6DAD6), tween(90), label = "tab")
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
