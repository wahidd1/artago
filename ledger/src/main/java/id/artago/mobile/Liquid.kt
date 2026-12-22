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

// Only scale the pressed control. No pixel is shaded based on the pointer position.
fun Modifier.liquid(enabled: Boolean = true): Modifier = if (!enabled) this else composed {
    var pressed by remember { mutableStateOf(false) }
    val scale = animateFloatAsState(if (pressed) .973f else 1f, spring(.83f, 680f), label = "press")
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(false, PointerEventPass.Initial)
            pressed = true
            try {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Final).changes.find { it.id == down.id } ?: break
                    if (!change.pressed || change.isOutOfBounds(size, extendedTouchPadding) ||
                        (change.isConsumed && change.position != change.previousPosition)) break
                }
            } finally { pressed = false }
        }
    }.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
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

// Two spring speeds stretch the leading edge during motion, then settle together.
@Composable
fun LensRow(index: Int, count: Int, select: (Int) -> Unit, dock: Boolean = false,
            content: @Composable RowScope.(Int) -> Unit) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val destination = drag ?: index.toFloat()
    val lead = animateFloatAsState(destination, spring(.74f, 640f), label = "lens")
    val tail = animateFloatAsState(destination, spring(.84f, 310f), label = "edge")
    val choose by rememberUpdatedState(select)
    Box(Modifier.fillMaxWidth().frost(if (dock) 32 else 24).padding(5.dp)) {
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
                val extra = abs(front - tail.value).coerceAtMost(.18f) * cell
                val width = cell + extra
                val left = (front * cell - extra / 2f).coerceIn(0f, size.width - width)
                val top = Offset(left, 0f)
                val bounds = Size(width, size.height)
                val radius = CornerRadius(size.height * .46f)
                val colors = listOf(Color(0xDC226668), Color(0xD214455A), Color(0xDD2A5674))
                drawRoundRect(Brush.linearGradient(colors, top, top + Offset(width, size.height)), top, bounds, radius)
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xB2FFFFFF), Color.Transparent, line)),
                    top, bounds, radius, style = Stroke(1.dp.toPx()))
            }
            val preview = (destination + .5f).toInt().coerceIn(0, count - 1)
            Row(Modifier.fillMaxWidth()) { content(preview) }
        }
    }
}
