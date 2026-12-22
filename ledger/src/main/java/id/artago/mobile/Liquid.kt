package id.artago.mobile

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.drawscope.clipPath
import android.os.Build
import kotlin.math.abs

// The sheen is painted inside the rim, including while the control is at rest.
fun Modifier.polished(radius: Int): Modifier = drawWithCache {
    val r = CornerRadius(minOf(radius.dp.toPx(), size.minDimension / 2))
    val rim = Brush.linearGradient(listOf(Color(0xBCFFFFFF), Color(0x3ECAF8FF),
        Color(0x0BFFFFFF), Color(0x6593D8F8), Color(0xA4FFFFFF)))
    val bevel = Brush.verticalGradient(0f to Color(0x29FFFFFF), .17f to Color(0x05FFFFFF),
        .67f to Color.Transparent, .92f to Color(0x10051B34), 1f to Color(0x252DDCDC))
    val gloss = Brush.radialGradient(listOf(Color(0x35FFFFFF), Color.Transparent),
        Offset(size.width * .24f, -size.height * .15f), maxOf(1f, size.minDimension * .68f))
    val edge = Stroke(1.8.dp.toPx())
    onDrawWithContent {
        drawContent()
        drawRoundRect(bevel, cornerRadius = r)
        drawRoundRect(gloss, cornerRadius = r)
        drawRoundRect(rim, cornerRadius = r, style = edge)
    }
}

internal fun contact(point: Offset, size: Size) = Offset(
    point.x.coerceIn(0f, size.width), point.y.coerceIn(0f, size.height))

// Read movement before scroll handlers without taking over clicks, long presses or scrolling.
// Only the active layer observes per-frame state. A released touch settles back to rest.
fun Modifier.liquid(enabled: Boolean = true, radius: Int = 18, stretch: Boolean = true): Modifier =
    if (!enabled) this else composed {
        val hardware = LocalView.current.isHardwareAccelerated
        val pressure = remember { Animatable(0f) }
        val wave = remember { Animatable(1f) }
        var pull by remember { mutableStateOf(Offset.Zero) }
        var point by remember { mutableStateOf(Offset.Zero) }
        pointerInput(Unit) {
            coroutineScope {
                var press: Job? = null
                var trail: Job? = null
                var ripple: Job? = null
                awaitEachGesture {
                    val down = awaitFirstDown(false, PointerEventPass.Initial)
                    val bounds = Size(size.width.toFloat(), size.height.toFloat())
                    point = contact(down.position, bounds)
                    press?.cancel()
                    ripple?.cancel()
                    trail?.cancel()
                    press = launch {
                        pressure.snapTo(maxOf(.38f, pressure.value))
                        pressure.animateTo(1f, spring(.78f, 840f))
                    }
                    ripple = launch {
                        wave.snapTo(0f)
                        wave.animateTo(1f, tween(470, easing = LinearOutSlowInEasing))
                    }
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val move = event.changes.find { it.id == down.id } ?: break
                            if (!move.pressed) break
                            point = contact(move.position, bounds)
                            val delta = (move.position - down.position) / 52.dp.toPx()
                            val aim = delta / maxOf(1f, delta.getDistance())
                            // Keep high refresh rate input on the pointer path, without starting
                            // a spring for every motion event.
                            pull += (aim - pull) * .68f
                        }
                    } finally {
                        press?.cancel()
                        trail?.cancel()
                        press = launch {
                            if (pressure.value < .45f) pressure.snapTo(.45f)
                            pressure.animateTo(0f, spring(.8f, 220f))
                        }
                        val released = pull
                        trail = launch {
                            animate(1f, 0f, animationSpec = spring(.56f, 320f)) { value, _ ->
                                pull = released * value
                            }
                        }
                    }
                }
            }
        }.graphicsLayer {
            val d = pressure.value.coerceIn(0f, 1f)
            val p = pull
            if (stretch) {
                translationX = p.x * 6.dp.toPx()
                translationY = p.y * 6.dp.toPx()
                scaleX = 1f - .018f * d + abs(p.x) * .034f - abs(p.y) * .012f
                scaleY = 1f - .035f * d + abs(p.y) * .082f - abs(p.x) * .014f
            }
        }.clipToBounds().graphicsLayer {
            if (Build.VERSION.SDK_INT >= 33 && hardware) {
                val d = pressure.value.coerceIn(0f, 1f)
                val p = pull
                renderEffect = if (d > .01f && size.minDimension > 1f)
                    Refraction.effect(size.width, size.height, point, p, 72.dp.toPx(), d, wave.value)
                else null
            }
        }.drawWithCache {
            val r = CornerRadius(minOf(radius.dp.toPx(), size.minDimension * .5f))
            val path = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), r)) }
            val edge = Stroke(4.dp.toPx())
            val reach = minOf(96.dp.toPx(), size.minDimension * 1.7f)
            onDrawWithContent {
                drawContent()
                val d = pressure.value.coerceIn(0f, 1f)
                if (d > .01f && reach > 0f) clipPath(path) {
                    val focus = point
                    val wake = focus - pull * (reach * .32f)
                    val shine = Brush.radialGradient(listOf(Color.White.copy(alpha = d * .98f),
                        Color(0xFF9DFFED).copy(alpha = d * .54f), Color.Transparent), focus, reach)
                    drawRoundRect(shine, cornerRadius = r, style = edge)
                    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .34f * d),
                        Color(0xFF57FFEE).copy(alpha = .15f * d), Color.Transparent), wake, reach * .86f),
                        reach * .86f, wake)
                    // A curved band stays visible after the first ripple. The trailing
                    // edge lags behind the fingertip as the lens changes direction.
                    val bead = minOf(reach * .59f, 44.dp.toPx())
                    val center = focus - pull * (bead * .22f)
                    val caustic = Brush.radialGradient(
                        0f to Color.Transparent,
                        .54f to Color.Transparent,
                        .78f to Color(0xFF003E69).copy(alpha = .14f * d),
                        .88f to Color(0xFFCDFFFF).copy(alpha = .34f * d),
                        .925f to Color.White.copy(alpha = .7f * d),
                        1f to Color.Transparent, center = center, radius = bead)
                    drawCircle(caustic, bead, center)
                    val t = wave.value
                    if (t < 1f) drawCircle(Color.White.copy(alpha = .44f * (1f - t) * d),
                        reach * t, focus, style = Stroke(1.5.dp.toPx()))
                }
            }
        }
    }

@Composable
fun Modifier.arrive(route: Any, horizontal: Boolean = false): Modifier {
    val enter = remember(route) { Animatable(0f) }
    LaunchedEffect(enter) { enter.animateTo(1f, spring(.87f, 380f)) }
    return graphicsLayer {
        val remaining = 1f - enter.value
        alpha = (1f - remaining * .55f).coerceIn(0f, 1f)
        translationY = remaining * (if (horizontal) 9.dp else 32.dp).toPx()
        scaleX = 1f - remaining * .023f
        scaleY = scaleX
    }
}

@Composable
fun GlassButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shape: Shape = corners, contentPadding: PaddingValues = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
    primary: Boolean = false, content: @Composable RowScope.() -> Unit) {
    val fill = if (primary && enabled) listOf(Color(0xF7BEFFF2), Color(0xD179F8D3), Color(0xD96BE0F1))
        else listOf(Color(0x24DDFFFF), Color(0x0BE6FFFF), Color(0x182DC4CE))
    Button(onClick, modifier.liquid(enabled).clip(shape).polished(18).background(Brush.linearGradient(fill)),
        enabled, shape, colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent,
            contentColor = if (primary) ink else green, disabledContainerColor = Color.Transparent,
            disabledContentColor = muted.copy(alpha = .6f)), contentPadding = contentPadding, content = content)
}

@Composable
fun GlassIcon(onClick: () -> Unit, enabled: Boolean = true, content: @Composable () -> Unit) {
    Box(Modifier.padding(end = 10.dp, top = 4.dp, bottom = 4.dp).size(48.dp), contentAlignment = Alignment.Center) {
        IconButton(onClick, Modifier.size(40.dp).liquid(enabled, 24).frost(24), enabled, content = content)
    }
}

@Composable
fun GlassSwitch(checked: Boolean, change: (Boolean) -> Unit) {
    Switch(checked, change, Modifier.liquid(), colors = SwitchDefaults.colors(
        checkedTrackColor = green.copy(alpha = .32f), checkedThumbColor = green,
        checkedBorderColor = green.copy(alpha = .7f), uncheckedTrackColor = tint,
        uncheckedThumbColor = muted, uncheckedBorderColor = line))
}

@Composable
fun glassFields() = OutlinedTextFieldDefaults.colors(
    unfocusedContainerColor = tint, focusedContainerColor = green.copy(alpha = .09f),
    unfocusedBorderColor = line, focusedBorderColor = green, cursorColor = green)

// Two spring speeds stretch the leading edge during motion, then settle together.
@Composable
fun LensRow(index: Int, count: Int, select: (Int) -> Unit, dock: Boolean = false,
            content: @Composable RowScope.() -> Unit) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val destination = drag ?: index.toFloat()
    val lead = animateFloatAsState(destination, spring(.74f, 640f), label = "lens")
    val tail = animateFloatAsState(destination, spring(.84f, 310f), label = "edge")
    val choose by rememberUpdatedState(select)
    Box(Modifier.fillMaxWidth().liquid(radius = if (dock) 32 else 24, stretch = false).frost(if (dock) 32 else 24).padding(5.dp)) {
        Box(Modifier.fillMaxWidth().testTag(if (dock) "dock" else "segments").pointerInput(count) {
            fun at(x: Float) = (x * count / size.width - .5f).coerceIn(0f, count - 1f)
            detectHorizontalDragGestures(
                onDragStart = { drag = at(it.x) },
                onDragCancel = { drag = null },
                onDragEnd = {
                    val position = drag
                    drag = null
                    if (position != null) choose((position + .5f).toInt())
                }
            ) { change, _ -> drag = at(change.position.x) }
        }) {
            Canvas(Modifier.matchParentSize()) {
                val cell = size.width / count
                val front = drag ?: lead.value
                val extra = abs(front - tail.value).coerceAtMost(.48f) * cell
                val width = cell + extra
                val left = (((front + tail.value) * cell - extra) / 2f).coerceIn(0f, size.width - width)
                val top = Offset(left, 0f)
                val bounds = Size(width, size.height)
                val radius = CornerRadius(size.height * .46f)
                val colors = if (dock) listOf(Color(0x5082FFDC), Color(0x2441D9D4), Color(0x4975B9FD))
                    else listOf(Color(0xFFC3FFEA), green, Color(0xFF66D4DE))
                drawRoundRect(Brush.linearGradient(colors, top, top + Offset(width, size.height)), top, bounds, radius)
                val shine = (front - tail.value).coerceIn(-.5f, .5f)
                drawRoundRect(Brush.radialGradient(listOf(Color.White.copy(alpha = .15f + abs(shine) * .46f),
                    Color.Transparent), Offset(left + width * (.5f + shine * .6f), 0f), width * .56f),
                    top, bounds, radius)
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xB2FFFFFF), Color.Transparent, line)),
                    top, bounds, radius, style = Stroke(1.dp.toPx()))
            }
            Row(Modifier.fillMaxWidth(), content = content)
        }
    }
}
