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
import kotlinx.coroutines.delay
import kotlin.math.abs

// Observe touches without consuming them. Scroll, ripple, long press and accessibility
// stay with the underlying Compose control.
fun Modifier.liquid(enabled: Boolean = true): Modifier = if (!enabled) this else composed {
    var point by remember { mutableStateOf(Offset.Zero) }
    var touching by remember { mutableStateOf(false) }
    var pulse by remember { mutableIntStateOf(0) }
    var held by remember { mutableStateOf(false) }
    LaunchedEffect(pulse) {
        if (pulse > 0) {
            held = true
            delay(72)
            held = false
        }
    }
    val depth = animateFloatAsState(if (touching || held) 1f else 0f,
        spring(dampingRatio = .64f, stiffness = 680f), label = "press")
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(false, PointerEventPass.Initial)
            point = down.position
            touching = true
            pulse++
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val move = event.changes.find { it.id == down.id } ?: break
                    if (!move.pressed || (move.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                    point = move.position
                }
            } finally { touching = false }
        }
    }.graphicsLayer {
        val d = depth.value
        scaleX = 1f - d * .026f
        scaleY = 1f - d * .052f
        translationX = (point.x - size.width / 2) * d * .026f
        translationY = (point.y - size.height / 2) * d * .05f
    }.drawWithContent {
        drawContent()
        val d = depth.value.coerceIn(0f, 1f)
        if (d > 0f && size.minDimension > 0) {
            drawRoundRect(Brush.radialGradient(listOf(Color.White.copy(alpha = .25f * d), Color.Transparent),
                point, maxOf(size.width * .55f, 68.dp.toPx())), cornerRadius = CornerRadius(18.dp.toPx()))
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
    val fill = if (primary && enabled) listOf(Color(0xFFA8FFE6), green, Color(0xFF69D7E3))
        else listOf(Color(0x24DDFFFF), Color(0x0BE6FFFF), Color(0x182DC4CE))
    Button(onClick, modifier.liquid(enabled).clip(shape).background(Brush.linearGradient(fill))
        .border(1.dp, Brush.linearGradient(listOf(Color(0x77DAFFFF), line, Color(0x4165C8D3))), shape),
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
            content: @Composable RowScope.() -> Unit) {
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
                val extra = abs(lead.value - tail.value).coerceAtMost(.48f) * cell
                val width = cell + extra
                val left = (((lead.value + tail.value) * cell - extra) / 2f).coerceIn(0f, size.width - width)
                val top = Offset(left, 0f)
                val bounds = Size(width, size.height)
                val radius = CornerRadius(size.height * .46f)
                val colors = if (dock) listOf(Color(0x5082FFDC), Color(0x2441D9D4), Color(0x4975B9FD))
                    else listOf(Color(0xFFC3FFEA), green, Color(0xFF66D4DE))
                drawRoundRect(Brush.linearGradient(colors, top, top + Offset(width, size.height)), top, bounds, radius)
                val shine = (lead.value - tail.value).coerceIn(-.5f, .5f)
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
