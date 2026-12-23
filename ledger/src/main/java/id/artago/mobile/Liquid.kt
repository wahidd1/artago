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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.testTag
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalDensity

// A stroke is centered on its path. Inset both the path and its radius by
// half the width so its outer contour matches the fill, even on capsules.
private fun DrawScope.innerRim(brush: Brush, corner: CornerRadius, width: Float,
    origin: Offset = Offset.Zero, bounds: Size = size, alpha: Float = 1f) {
    if (bounds.minDimension <= width) return
    val inset = width / 2f
    val radius = (minOf(corner.x, bounds.minDimension / 2f) - inset).coerceAtLeast(0f)
    drawRoundRect(brush, origin + Offset(inset, inset), Size(bounds.width - width, bounds.height - width),
        CornerRadius(radius), alpha = alpha, style = Stroke(width))
}

// The sheen is painted inside the rim, including while the control is at rest.
fun Modifier.polished(radius: Int): Modifier = drawWithCache {
    val r = CornerRadius(minOf(radius.dp.toPx(), size.minDimension / 2))
    val rim = Brush.linearGradient(listOf(Color(0xBCFFFFFF), Color(0x3ED8EAE8),
        Color(0x0BFFFFFF), Color(0x65B2C9C6), Color(0xA4FFFFFF)))
    val bevel = Brush.verticalGradient(0f to Color(0x29FFFFFF), .17f to Color(0x05FFFFFF),
        .67f to Color.Transparent, .92f to Color(0x10001F20), 1f to Color(0x25A3C6C1))
    val gloss = Brush.radialGradient(listOf(Color(0x35FFFFFF), Color.Transparent),
        Offset(size.width * .24f, -size.height * .15f), maxOf(1f, size.minDimension * .68f))
    val edge = 1.dp.toPx()
    val glint = Brush.horizontalGradient(0f to Color.Transparent, .1f to Color.Transparent,
        .24f to Color(0xD4F1FAF7), .39f to Color.Transparent, .76f to Color.Transparent,
        .91f to Color(0x66B6DBD7), 1f to Color.Transparent)
    onDrawWithContent {
        drawContent()
        drawRoundRect(bevel, cornerRadius = r)
        drawRoundRect(gloss, cornerRadius = r)
        innerRim(rim, r, edge)
        innerRim(glint, r, edge)
    }
}

// A soft, edgeless reflection drawn only in the touched surface's local coordinates.
// The falloff is continuous, including when the finger moves beyond the surface.
private fun DrawScope.contactLight(
    point: Offset, strength: Float, origin: Offset, bounds: Size, corner: CornerRadius
) {
    if (strength <= .01f || bounds.minDimension <= 0f) return
    val center = Offset(point.x.coerceIn(origin.x, origin.x + bounds.width),
        point.y.coerceIn(origin.y, origin.y + bounds.height))
    val radius = minOf(92.dp.toPx(), bounds.minDimension * 1.24f)
    val light = Brush.radialGradient(
        0f to Color(0x6CFAFFFC), .19f to Color(0x48E6F5F2),
        .48f to Color(0x20ADCBC6), .78f to Color(0x07C1D7D5), 1f to Color(0x00C1D7D5),
        center = center, radius = radius)
    drawRoundRect(light, origin, bounds, corner, alpha = strength.coerceIn(0f, 1f))
}

// Reserve the space taken by stretch before translating a surface. This keeps
// adjacent keypad rows and narrow chips separated even at peak spring overshoot.
private fun Density.shift(size: Size, p: Offset, scale: Offset, limit: Float, gap: Dp): Offset {
    fun axis(length: Float, factor: Float, amount: Float): Float {
        val room = (gap.toPx() - length * (factor - 1f).coerceAtLeast(0f) / 2f).coerceAtLeast(0f)
        val travel = minOf(10.dp.toPx(), length * .15f, gap.toPx() * .82f)
        return (amount * travel * limit).coerceIn(-room, room)
    }
    return Offset(axis(size.width, scale.x, p.x), axis(size.height, scale.y, p.y))
}

private fun Density.stretch(size: Size, p: Offset, depth: Float, limit: Float) = Offset(
    1f + minOf(.065f, 13.dp.toPx() / size.width.coerceAtLeast(1f)) * limit *
        (-.51f * depth.coerceIn(-.28f, 1.1f) + 1.52f * abs(p.x).coerceAtMost(1f) - .28f * abs(p.y)),
    1f + minOf(.085f, 10.dp.toPx() / size.height.coerceAtLeast(1f)) * limit *
        (-.48f * depth.coerceIn(-.28f, 1.1f) + 1.52f * abs(p.y).coerceAtMost(1f) - .27f * abs(p.x))
)

// Measure the gesture outside the transformed layer so the hit area stays fixed.
// A child action or a scroll takes priority over the surrounding card.
fun Modifier.liquid(enabled: Boolean = true, passive: Boolean = false, radius: Int = 18, nativeDrag: Boolean = false, gap: Dp = 10.dp, rim: Boolean = false, trackCursor: Boolean = false): Modifier =
    if (!enabled) this else composed {
        val reflection = if (LocalSmoke.current) .63f else 1f
        val depth = remember { Animatable(0f) }
        var displacement by remember { mutableStateOf(Offset.Zero) }
        var contact by remember { mutableStateOf(Offset(.5f, .5f)) }
        // Track closely under the finger, then let the surface settle with one soft rebound.
        val returning = displacement == Offset.Zero
        val pull = animateOffsetAsState(displacement, when {
            !returning -> spring(.82f, 1860f)
            passive -> spring(.62f, 380f)
            else -> spring(.48f, 560f)
        }, label = "pull")
        pointerInput(passive, nativeDrag, trackCursor) {
            coroutineScope {
                var animation: Job? = null
                awaitEachGesture {
                    val down = awaitFirstDown(passive, if (passive) PointerEventPass.Main else PointerEventPass.Initial)
                    val w = size.width.coerceAtLeast(1).toFloat()
                    val h = size.height.coerceAtLeast(1).toFloat()
                    fun local(p: Offset) = Offset(p.x / w, p.y / h)
                    contact = local(down.position)
                    animation?.cancel()
                    animation = launch {
                        depth.snapTo(maxOf(depth.value, .32f))
                        depth.animateTo(1f, spring(.74f, if (passive) 610f else 1040f))
                    }
                    var scrolling = false
                    var pulling = false
                    try {
                        while (true) {
                            val move = awaitPointerEvent(PointerEventPass.Initial).changes.find { it.id == down.id } ?: break
                            val distance = move.position - down.position
                            // Only a deliberate hold can take over a drag from a list.
                            // Preserve native gestures such as text selection and switching.
                            if (!nativeDrag && move.pressed &&
                                move.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis &&
                                distance.getDistance() > viewConfiguration.touchSlop) pulling = true
                            if (pulling) move.consume()
                            if (!move.pressed) break
                            val final = awaitPointerEvent(PointerEventPass.Final).changes.find { it.id == down.id } ?: break
                            if (!pulling && !trackCursor && final.isConsumed && move.position != move.previousPosition) {
                                scrolling = true
                                break
                            }
                            contact = local(move.position)
                            val delta = distance / 38.dp.toPx()
                            displacement = delta / kotlin.math.sqrt(1f + delta.getDistanceSquared())
                        }
                    } finally {
                        animation?.cancel()
                        displacement = Offset.Zero
                        animation = launch {
                            if (scrolling) depth.animateTo(0f, tween(90))
                            else {
                                // Give even a quick tap a visible rebound without delaying the action.
                                if (depth.value < .6f) depth.snapTo(.6f)
                                depth.animateTo(0f, if (passive) spring(.56f, 350f) else spring(.42f, 535f))
                            }
                        }
                    }
                }
            }
        }.graphicsLayer {
            val p = pull.value
            val d = depth.value
            val limit = if (passive) .6f else 1f
            val scale = stretch(size, p, d, limit)
            val shift = shift(size, p, scale, limit, gap)
            translationX = shift.x
            translationY = shift.y
            scaleX = scale.x
            scaleY = scale.y
        }.drawWithContent {
            drawContent()
            val d = depth.value.coerceIn(0f, 1f)
            if (d > .01f && size.minDimension > 0f) {
                // Invert the layer transform to keep the light under the finger.
                val p = pull.value
                val limit = if (passive) .6f else 1f
                val scale = stretch(size, p, depth.value, limit)
                val shift = shift(size, p, scale, limit, gap)
                val x = (center.x + ((contact.x - .5f) * size.width - shift.x) / scale.x).coerceIn(0f, size.width)
                val y = (center.y + ((contact.y - .5f) * size.height - shift.y) / scale.y).coerceIn(0f, size.height)
                val point = Offset(x, y)
                val corner = CornerRadius(minOf(radius.dp.toPx(), size.minDimension * .5f))
                contactLight(point, d * limit * reflection, Offset.Zero, size, corner)
                if (rim) {
                    val reflected = Brush.radialGradient(
                        listOf(Color(0xC8E2EEEB), Color(0x50BFDCD7), Color(0x00BFDCD7)),
                        point, minOf(84.dp.toPx(), size.minDimension * 1.4f))
                    innerRim(reflected, corner, 1.dp.toPx(), alpha = d * limit * reflection)
                }
            }
        }
    }

@Composable
fun Modifier.bounceOnChange(key: Any): Modifier {
    val progress = remember { Animatable(1f) }
    var initial by remember { mutableStateOf(true) }
    LaunchedEffect(key) {
        if (initial) initial = false else {
            progress.snapTo(.92f)
            progress.animateTo(1f, spring(.43f, 620f))
        }
    }
    return graphicsLayer { scaleX = progress.value; scaleY = progress.value }
}

@Composable
fun Modifier.arrive(route: Any, horizontal: Boolean = false): Modifier {
    val enter = remember(route) { Animatable(0f) }
    LaunchedEffect(enter) { enter.animateTo(1f, spring(.72f, 400f)) }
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
    shape: Shape = corners, contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    primary: Boolean = false, content: @Composable RowScope.() -> Unit) {
    val family = LocalTextStyle.current.fontFamily
    val light = LocalSmoke.current
    val fill = if (light && primary && enabled) listOf(ink, Color(0xFF164B4A))
        else if (light) listOf(Color(0x180A3737), Color(0x100A3737))
        else if (primary && enabled) listOf(Color(0xFFB7D2CC), Color(0xFFA4C1BC), Color(0xFF93B0AD))
        else listOf(Color(0x2FD9E6E2), Color(0x21C2D8D4), Color(0x20ACCEC8))
    Button(onClick, modifier.heightIn(min = 48.dp).liquid(enabled, radius = 16, rim = true).clip(shape).background(Brush.linearGradient(fill)),
        enabled, shape, colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent,
            contentColor = if (light && primary) Color.White else if (primary || light) ink else Color(0xFFEFF7F4), disabledContainerColor = Color.Transparent,
            disabledContentColor = muted.copy(alpha = .6f)), contentPadding = contentPadding) {
            ProvideTextStyle(LocalTextStyle.current.copy(fontFamily = family, letterSpacing = 0.sp)) {
                content()
            }
        }
}

@Composable
fun GlassIcon(onClick: () -> Unit, enabled: Boolean = true, content: @Composable () -> Unit) {
    val light = LocalSmoke.current
    // One circular drawing surface, including the press. No nested Material ripple.
    Box(Modifier.padding(end = 6.dp, top = 4.dp, bottom = 4.dp).size(48.dp)
        .liquid(enabled, radius = 24, gap = 5.dp)
        .drawWithCache {
            val fill = Brush.linearGradient(if (light) listOf(Color(0x1A164A46), Color(0x10175351)) else listOf(Color(0x35FFFFFF), Color(0x247AA4A2)))
            val edge = Brush.linearGradient(listOf(Color(0x55FFFFFF), Color(0x18B1C8C4), Color(0x39D7E8E4)))
            val stroke = Stroke(1.dp.toPx())
            onDrawBehind {
                drawCircle(fill)
                drawCircle(edge, radius = (size.minDimension - stroke.width) / 2, style = stroke)
            }
        }.clickable(interactionSource = null, indication = null, enabled = enabled,
            role = androidx.compose.ui.semantics.Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalContentColor provides if (enabled) foreground else muted) { content() }
    }
}

@Composable
fun GlassSwitch(checked: Boolean, change: (Boolean) -> Unit) {
    Switch(checked, change, Modifier.liquid(radius = 24, nativeDrag = true),
        thumbContent = { Spacer(Modifier.size(16.dp)) }, colors = SwitchDefaults.colors(
        checkedTrackColor = primaryAccent.copy(alpha = .32f), checkedThumbColor = primaryAccent,
        checkedBorderColor = primaryAccent.copy(alpha = .7f), uncheckedTrackColor = tint,
        uncheckedThumbColor = muted, uncheckedBorderColor = line))
}

@Composable
fun glassFields() = OutlinedTextFieldDefaults.colors(
    unfocusedContainerColor = tint, focusedContainerColor = primaryAccent.copy(alpha = .09f),
    unfocusedBorderColor = line, focusedBorderColor = primaryAccent, cursorColor = primaryAccent)

val dockInset = 16.dp
val dockBottom = 12.dp

@Composable
private fun GlassTrack(dock: Boolean, backdrop: GraphicsLayer?, modifier: Modifier) {
    val shape = RoundedCornerShape(50)
    val blur = with(LocalDensity.current) { 10.dp.toPx() }
    val effect = remember(blur, backdrop) {
        if (backdrop != null) BlurEffect(blur, blur, TileMode.Clamp) else null
    }
    Box(modifier.clip(shape)) {
        if (backdrop != null) {
            Canvas(Modifier.matchParentSize().graphicsLayer { renderEffect = effect }) {
                if (drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                    translate(-dockInset.roundToPx().toFloat(),
                        size.height + dockBottom.roundToPx() - backdrop.size.height) {
                        drawLayer(backdrop)
                    }
                }
            }
        }
        val tint = when {
            !dock -> Color(0x29072526)
            backdrop != null -> Color(0xDF05292A)
            else -> Color(0xFF082E2F)
        }
        Box(Modifier.matchParentSize().polished(64).background(tint)
            .background(Brush.linearGradient(listOf(Color(0x23416764), Color(0x08052722), Color(0x1AA5BBB8)))))
    }
}

// The lens can rise above the rail without clipping. Its center follows the
// pointer, while the trailing spring controls the stretch and release.
@Composable
fun LensRow(index: Int, count: Int, select: (Int) -> Unit, dock: Boolean = false,
            backdrop: GraphicsLayer? = null, content: @Composable RowScope.(Int, Boolean) -> Unit) {
    var drag by remember { mutableStateOf<Float?>(null) }
    var held by remember { mutableStateOf<Int?>(null) }
    var finger by remember { mutableStateOf(Offset.Zero) }
    var vertical by remember { mutableFloatStateOf(0f) }
    val destination = drag ?: held?.toFloat() ?: index.toFloat()
    val touching = held != null || drag != null
    val lift = animateFloatAsState(if (touching) 1f else 0f, spring(.56f, 670f), label = "lift")
    val offset = animateFloatAsState(vertical, spring(.59f, 960f), label = "tilt")
    val lead = animateFloatAsState(destination, spring(.68f, 1010f), label = "lens")
    val tail = animateFloatAsState(destination, spring(.71f, 390f), label = "edge")
    val choose by rememberUpdatedState(select)
    Box(Modifier.fillMaxWidth()) {
        GlassTrack(dock, backdrop, Modifier.matchParentSize())
        Box(Modifier.fillMaxWidth().padding(5.dp).testTag(if (dock) "dock" else "segments")
            .pointerInput(count) {
                awaitEachGesture {
                    val down = awaitFirstDown(false, PointerEventPass.Initial)
                    finger = down.position
                    held = (down.position.x * count / size.width).toInt().coerceIn(0, count - 1)
                    try {
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Final).changes.find { it.id == down.id } ?: break
                            if (!change.pressed) break
                            if (change.isConsumed && drag == null && change.position != change.previousPosition) break
                            finger = change.position
                            vertical = ((change.position.y - down.position.y) / size.height).coerceIn(-1f, 1f)
                        }
                    } finally { held = null; vertical = 0f }
                }
            }.pointerInput(count) {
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
                val front = lead.value.coerceIn(-.04f, count - .96f)
                val trail = (front - tail.value).coerceIn(-.26f, .26f)
                val stretch = abs(trail)
                val d = lift.value
                val width = cell * (1f + stretch + .12f * d)
                val height = size.height + d * (if (dock) 20.dp else 13.dp).toPx()
                val travel = 9.dp.toPx()
                val left = ((front + .5f - trail * .32f) * cell - width / 2f)
                    .coerceIn(-travel, maxOf(-travel, size.width - width + travel))
                val top = Offset(left, (size.height - height) / 2f + offset.value * 6.dp.toPx())
                val bounds = Size(width, height)
                val radius = CornerRadius(bounds.minDimension / 2f)
                val base = if (dock) Color(0xE4CBDAD7) else Color(0xE0C2D5D1)
                drawRoundRect(Brush.linearGradient(listOf(Color(0xDDDAE7E3), base, Color(0xDCACC3BF)),
                    top, top + Offset(width, height)), top, bounds, radius)
                drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = .23f + .16f * d),
                    Color.Transparent, Color(0x30B4D8D4)), top.y, top.y + height), top, bounds, radius)
                contactLight(finger, d, top, bounds, radius)
                innerRim(Brush.linearGradient(listOf(Color(0xCEFFFFFF), Color(0x26C4DED9),
                    Color(0xAAF1F8F5)), top, top + Offset(width, height)), radius,
                    (1f + .55f * d).dp.toPx(), top, bounds)
            }
            val preview by remember(lead, count) {
                derivedStateOf { (lead.value + .5f).toInt().coerceIn(0, count - 1) }
            }
            Row(Modifier.fillMaxWidth()) { content(preview, touching) }
        }
    }
}
