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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

val paper = Color(0xFF152F4C)
val ink = Color(0xFF102844)
private val iceBlue = Color(0xFFE1EDFF)
private val salmon = Color(0xFFFFBFB6)
private val mist = Color(0xFFB5CBE1)
val primaryAccent @Composable get() = MaterialTheme.colorScheme.primary
val coral @Composable get() = MaterialTheme.colorScheme.error
val muted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val line @Composable get() = MaterialTheme.colorScheme.outlineVariant
val tint @Composable get() = MaterialTheme.colorScheme.surfaceVariant
val foreground @Composable get() = MaterialTheme.colorScheme.onSurface
val onAccent @Composable get() = MaterialTheme.colorScheme.onPrimary
val LocalPorcelain = staticCompositionLocalOf { false }
private val lightPalette = lightColorScheme(
    primary = Color(0xFF224B79), onPrimary = Color.White, error = Color(0xFFA63245),
    surface = Color(0xFFEAF1FB), onSurface = ink, onSurfaceVariant = Color(0xFF455D77),
    surfaceVariant = Color(0x100E3869), outlineVariant = Color(0x24103256),
    outline = Color(0xFF607998), surfaceContainerHigh = Color(0xFFEAF1FB),
    primaryContainer = Color(0xFFC8DDF7), onPrimaryContainer = ink,
    secondaryContainer = Color(0xFFCADDF5), onSecondaryContainer = ink)

@Composable
fun Porcelain(content: @Composable () -> Unit) {
    val style = LocalTextStyle.current
    MaterialTheme(colorScheme = lightPalette) {
        CompositionLocalProvider(LocalPorcelain provides true, LocalContentColor provides ink,
            LocalRippleConfiguration provides null, LocalTextStyle provides style, content = content)
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, padding: Dp = 16.dp, gap: Dp = 12.dp,
          content: @Composable ColumnScope.() -> Unit) {
    Porcelain {
        Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(porcelain)
            .padding(padding), verticalArrangement = Arrangement.spacedBy(gap), content = content)
    }
}

@Composable
fun ArtagoDialog(onDismissRequest: () -> Unit, title: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit, text: (@Composable () -> Unit)? = null,
    dismissButton: (@Composable () -> Unit)? = null) {
    Porcelain {
        val family = LocalTextStyle.current.fontFamily
        AlertDialog(onDismissRequest = onDismissRequest, shape = RoundedCornerShape(26.dp),
            containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp,
            title = { ProvideTextStyle(LocalTextStyle.current.copy(fontFamily = family,
                fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.Medium), title) },
            text = text?.let { body -> { ProvideTextStyle(LocalTextStyle.current.copy(
                fontFamily = family, fontSize = 15.sp, lineHeight = 21.sp), body) } },
            confirmButton = confirmButton, dismissButton = dismissButton)
    }
}

val corners = RoundedCornerShape(18.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassTheme(font: FontFamily, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = iceBlue, onPrimary = ink, background = ink,
        onBackground = Color.White, surface = paper, onSurface = Color.White, onSurfaceVariant = mist,
        surfaceVariant = Color(0x1BD1E6FF), outlineVariant = Color(0x25D6E9FF),
        surfaceContainer = paper, surfaceContainerHigh = Color(0xFF1E3D60),
        primaryContainer = Color(0xFF31577A), outline = Color(0x6695AFD2), error = salmon)) {
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(
            listOf(Color(0xFF091F3B), Color(0xFF173958), Color(0xFF102945))))) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.radialGradient(listOf(Color(0xAA41799F), Color.Transparent),
                    Offset(size.width * 1.13f, size.height * .16f), size.width * 1.12f))
                drawRect(Brush.radialGradient(listOf(Color(0x834879AA), Color.Transparent),
                    Offset(size.width, size.height * 1.12f), size.width))
            }
            CompositionLocalProvider(LocalContentColor provides Color.White, LocalRippleConfiguration provides null) {
                ProvideTextStyle(LocalTextStyle.current.copy(fontFamily = font, fontSize = 16.sp,
                    lineHeight = TextUnit.Unspecified, fontFeatureSettings = "tnum"), content)
            }
        }
    }
}

@Composable
fun Modifier.frost(radius: Int = 22, strong: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius.dp)
    if (LocalPorcelain.current) return clip(shape).background(if (strong) Color(0xFFC4D9F3) else tint)
    val colors = if (strong) listOf(Color(0x523977AE), Color(0x644978A3))
        else listOf(Color(0x24BEDDFE), Color(0x16B2D4FF))
    return clip(shape).background(Brush.linearGradient(colors))
}

// Keep the press overlay, clip, and fixed rim on the same radius.
@Composable
fun Modifier.liquidFrost(radius: Int = 22, strong: Boolean = false, passive: Boolean = false,
    enabled: Boolean = true, gap: Dp = 10.dp): Modifier =
    liquid(enabled, passive, radius, gap = gap, rim = true).frost(radius, strong)

@Composable
fun Glass(modifier: Modifier = Modifier.liquid(passive = true, radius = 22, rim = true), body: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().frost().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp), content = body)
}

@Composable
fun Money(label: String, max: Int, color: Color = foreground, modifier: Modifier = Modifier) {
    BasicText(visibleAmount(label), modifier.bounceOnChange(visibleAmount(label)), maxLines = 1, style = LocalTextStyle.current.copy(
        color = color, fontWeight = FontWeight.Medium, lineHeight = TextUnit.Unspecified,
        letterSpacing = (-0.035).em), autoSize = TextAutoSize.StepBased(11.sp, max.sp, 1.sp))
}

@Composable
fun Brand() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.artago_logo), null, Modifier.size(36.dp))
        Text("Artago", Modifier.padding(start = 8.dp), fontSize = 23.sp, letterSpacing = (-.5).sp, fontWeight = FontWeight.Medium)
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
    Column(Modifier.fillMaxWidth().liquid(radius = 24)
        .clickable(interactionSource = null, indication = null, onClick = details)
        .padding(horizontal = 4.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Total saldo bulan ini",
                Modifier.weight(1f), color = muted, fontSize = 16.sp)
            if (data.missing.isNotEmpty()) Icon(Icons.Outlined.Info, "Ada rekening belum dihitung",
                tint = Color(0xFFFFDEAA), modifier = Modifier.size(17.dp))
            Icon(Icons.Outlined.KeyboardArrowRight, "Rincian saldo")
        }
        Spacer(Modifier.height(3.dp))
        Money(when {
            total == null -> "Rp—"
            total < 0 -> signed(total)
            else -> rupiah(total)
        }, 44, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun RangeControl(mode: Int, period: Period, pick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (mode == 3) "Periode" else "Arus kas", Modifier.weight(1f), fontSize = 19.sp, fontWeight = FontWeight.Medium)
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
            val color = if (incoming) primaryAccent else Color(0xFFE6DCFF)
            Column(Modifier.weight(1f).liquidFrost(passive = true).padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (incoming) "↙" else "↗", color = color, fontSize = 18.sp)
                    Spacer(Modifier.width(6.dp))
                    Text(if (incoming) "Pemasukan" else "Pengeluaran", fontSize = 14.sp, color = muted)
                }
                Spacer(Modifier.height(6.dp))
                Money(rupiah(entries.sumOf { if (incoming) it.incoming else it.outgoing }), 22, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
fun WalletRow(account: Account, balance: Long?, edit: () -> Unit) {
    Panel(Modifier.liquid(radius = 24), padding = 0.dp) {
    Row(Modifier.fillMaxWidth().clickable(interactionSource = null, indication = null, onClick = edit).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).frost(14, true), contentAlignment = Alignment.Center) {
            Text(account.name.take(1).uppercase(), color = primaryAccent, fontWeight = FontWeight.Medium)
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

private val sheetInk = Color(0xFF102842)
private val secondaryInk = Color(0xFF50647B)
val porcelain = Brush.horizontalGradient(listOf(Color(0xFFD6E5F7), Color(0xFFF0F4FB), Color(0xFFDDEAF9)))

@Composable
fun RecentPanel(entries: List<Entry>, names: Map<Long, String>, today: java.time.LocalDate,
                all: () -> Unit, open: (Entry) -> Unit) {
    Column(Modifier.fillMaxWidth().liquid(passive = true, radius = 29)
        .clip(RoundedCornerShape(29.dp)).background(porcelain).padding(vertical = 8.dp)) {
        Row(Modifier.padding(start = 18.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Transaksi terbaru", Modifier.weight(1f), color = sheetInk, fontSize = 19.sp, fontWeight = FontWeight.Medium)
            Row(Modifier.liquid().clickable(interactionSource = null, indication = null, onClick = all)
                .padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Lihat semua", color = Color(0xFF294D78), fontSize = 14.sp)
                Icon(Icons.Outlined.KeyboardArrowRight, null, tint = secondaryInk, modifier = Modifier.size(18.dp))
            }
        }
        if (entries.isEmpty()) Text("Belum ada transaksi di periode ini.",
            Modifier.padding(18.dp), color = secondaryInk)
        entries.forEachIndexed { index, e ->
            Movement(e, names, e.local().toLocalDate() != today, divider = index > 0) { open(e) }
        }
    }
}

@Composable
fun Movement(e: Entry, names: Map<Long,String>, showDate: Boolean, divider: Boolean,
             first: Boolean = false, last: Boolean = false, open: () -> Unit) {
    val color = when(e.kind) { Kind.IN -> Color(0xFF224B79); Kind.OUT -> Color(0xFF514B78); Kind.MOVE -> Color(0xFF35578D) }
    val top = if (first) 24.dp else 0.dp
    val bottom = if (last) 24.dp else 0.dp
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(top, top, bottom, bottom)).background(porcelain)) {
        if (divider) HorizontalDivider(Modifier.padding(start = 70.dp, end = 18.dp), color = Color(0x180E3151))
        Row(Modifier.fillMaxWidth().liquid(radius = 18, gap = 5.dp)
            .clickable(interactionSource = null, indication = null, onClick = open)
            .padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            val title = e.note.ifBlank { e.category.ifBlank { e.kind.label } }
            Box(Modifier.size(42.dp).background(when (e.kind) {
                Kind.IN -> Color(0xFFC8DDF7)
                Kind.OUT -> Color(0xFFE3DDF7)
                Kind.MOVE -> Color(0xFFC8D8F5)
            }, CircleShape), contentAlignment = Alignment.Center) {
                when {
                    e.kind == Kind.MOVE -> Text("⇄", color = color, fontSize = 22.sp)
                    e.category == "Belanja" -> Icon(Icons.Outlined.ShoppingCart, null, tint = color, modifier = Modifier.size(20.dp))
                    e.category == "Transportasi" -> Icon(Icons.Outlined.LocationOn, null, tint = color, modifier = Modifier.size(21.dp))
                    else -> Text(title.substring(0, title.offsetByCodePoints(0, 1)).uppercase(indonesia), color = color, fontWeight = FontWeight.Medium, fontSize = 19.sp)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1.25f)) {
                Text(title, color = sheetInk, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(names[e.source].orEmpty() + (e.target?.let { " → " + names[it] } ?: ""),
                    color = secondaryInk, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Money(when (e.kind) {
                    Kind.IN -> signed(e.amount)
                    Kind.OUT -> signed(-e.amount)
                    Kind.MOVE -> rupiah(e.amount)
                }, 17, color)
                Text((if (showDate) e.local().format(dateFmt) else e.local().format(clockFmt)) +
                    when { e.automatic == true -> " · Otomatis"; e.origin != null -> " · Notifikasi"; else -> " · Manual" },
                    color = secondaryInk, fontSize = 12.sp)
                if (e.fee > 0) Money("Biaya " + rupiah(e.fee), 13, secondaryInk)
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
                val color by animateColorAsState(if (order[preview] == i) Color.White else Color(0xFFC5D6EC), tween(90), label = "tab")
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
