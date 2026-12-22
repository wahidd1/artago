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
import kotlin.math.abs
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalDensity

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

// Move the control as one elastic surface. The hit area stays in place and a
// parent scroll can take ownership without activating the control.
fun Modifier.liquid(enabled: Boolean = true): Modifier = if (!enabled) this else composed {
    var pressed by remember { mutableStateOf(false) }
    var displacement by remember { mutableStateOf(Offset.Zero) }
    val depth = animateFloatAsState(if (pressed) 1f else 0f, spring(.52f, 720f), label = "press")
    val pull = animateOffsetAsState(displacement, spring(.56f, 940f), label = "pull")
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(false, PointerEventPass.Initial)
            pressed = true
            try {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Final).changes.find { it.id == down.id } ?: break
                    if (!change.pressed || (change.isConsumed && change.position != change.previousPosition)) break
                    val delta = (change.position - down.position) / 44.dp.toPx()
                    displacement = delta / maxOf(1f, delta.getDistance())
                }
            } finally {
                pressed = false
                displacement = Offset.Zero
            }
        }
    }.graphicsLayer {
        val p = pull.value
        val d = depth.value
        translationX = p.x * 5.dp.toPx()
        translationY = p.y * 5.dp.toPx()
        scaleX = 1f - d * .025f + abs(p.x) * .04f - abs(p.y) * .012f
        scaleY = 1f - d * .045f + abs(p.y) * .087f - abs(p.x) * .015f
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
        IconButton(onClick, Modifier.size(40.dp).liquid(enabled).frost(24), enabled, content = content)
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

val dockInset = 14.dp
val dockBottom = 10.dp

@Composable
private fun GlassTrack(dock: Boolean, backdrop: GraphicsLayer?, modifier: Modifier) {
    val shape = RoundedCornerShape(50)
    val blur = with(LocalDensity.current) { 7.dp.toPx() }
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
            !dock -> Color(0x29132938)
            backdrop != null -> Color(0x8C081F30)
            else -> Color(0xC0081F30)
        }
        Box(Modifier.matchParentSize().polished(64).background(tint)
            .background(Brush.linearGradient(listOf(Color(0x2349A5B7), Color(0x08132736), Color(0x1A9EA7CD)))))
    }
}

// The lens can rise above the rail without clipping. Its center follows the
// pointer, while the trailing spring controls the stretch and release.
@Composable
fun LensRow(index: Int, count: Int, select: (Int) -> Unit, dock: Boolean = false,
            backdrop: GraphicsLayer? = null, content: @Composable RowScope.(Int, Boolean) -> Unit) {
    var drag by remember { mutableStateOf<Float?>(null) }
    var held by remember { mutableStateOf<Int?>(null) }
    var vertical by remember { mutableFloatStateOf(0f) }
    val destination = drag ?: held?.toFloat() ?: index.toFloat()
    val touching = held != null || drag != null
    val lift = animateFloatAsState(if (touching) 1f else 0f, spring(.55f, 660f), label = "lift")
    val offset = animateFloatAsState(vertical, spring(.6f, 800f), label = "tilt")
    val lead = animateFloatAsState(destination, spring(.72f, 850f), label = "lens")
    val tail = animateFloatAsState(destination, spring(.78f, 350f), label = "edge")
    val choose by rememberUpdatedState(select)
    Box(Modifier.fillMaxWidth()) {
        GlassTrack(dock, backdrop, Modifier.matchParentSize())
        Box(Modifier.fillMaxWidth().padding(5.dp).testTag(if (dock) "dock" else "segments")
            .pointerInput(count) {
                awaitEachGesture {
                    val down = awaitFirstDown(false, PointerEventPass.Initial)
                    held = (down.position.x * count / size.width).toInt().coerceIn(0, count - 1)
                    try {
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Final).changes.find { it.id == down.id } ?: break
                            if (!change.pressed) break
                            if (change.isConsumed && drag == null && change.position != change.previousPosition) break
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
                val front = drag ?: lead.value.coerceIn(-.04f, count - .96f)
                val stretch = abs(front - tail.value).coerceAtMost(.26f)
                val d = lift.value
                val width = cell * (1f + stretch + .12f * d)
                val height = size.height + d * (if (dock) 20.dp else 13.dp).toPx()
                val left = (front + .5f) * cell - width / 2f
                val top = Offset(left, (size.height - height) / 2f + offset.value * 4.dp.toPx())
                val bounds = Size(width, height)
                val radius = CornerRadius(height / 2f)
                val base = if (dock) Color(0x4845CAB6) else Color(0x95286675)
                drawRoundRect(Brush.linearGradient(listOf(Color(0x6355C8BB), base, Color(0x574B90C1)),
                    top, top + Offset(width, height)), top, bounds, radius)
                drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = .23f + .16f * d),
                    Color.Transparent, Color(0x3073C4FB)), top.y, top.y + height), top, bounds, radius)
                drawRoundRect(Brush.linearGradient(listOf(Color(0xCEFFFFFF), Color(0x2656E3EE),
                    Color(0xAAE5FFFA)), top, top + Offset(width, height)), top, bounds, radius,
                    style = Stroke((1f + .55f * d).dp.toPx()))
            }
            val preview = (destination + .5f).toInt().coerceIn(0, count - 1)
            Row(Modifier.fillMaxWidth()) { content(preview, touching) }
        }
    }
}
