package id.artago.mobile

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.abs

// Store positions in digits. The currency prefix and thousands separators
// are presentation only, even when a key changes the grouping.
data class AmountEdit(val digits: String = "", val cursor: Int = digits.length, val replace: Boolean = false) {
    fun at(index: Int) = copy(cursor = index.coerceIn(0, digits.length), replace = false)

    fun press(key: String, allowZero: Boolean = false): AmountEdit {
        if (key == "reset") return AmountEdit()
        val deleting = key == "hapus"
        if (deleting && cursor == 0) return this
        if (!deleting && (key.isEmpty() || key.any { it !in '0'..'9' })) return this
        val overwrite = replace && !deleting
        val start = if (overwrite) 0 else if (deleting) cursor - 1 else cursor
        val end = if (overwrite) digits.length else cursor
        val insert = if (deleting) "" else key
        val raw = digits.replaceRange(start, end, insert)
        val value = raw.trimStart('0').ifEmpty { if (allowZero && raw.isNotEmpty()) "0" else "" }
        if (value.length > 12) return this
        return AmountEdit(value, (start + insert.length - (raw.length - value.length)).coerceIn(0, value.length))
    }
}

@Composable
fun AmountInput(edit: AmountEdit, max: Int, modifier: Modifier = Modifier, active: Boolean = true,
    color: Color = foreground, empty: String = "Rp0", change: (AmountEdit) -> Unit) {
    val caret = primaryAccent
    val text = edit.digits.toLongOrNull()?.let(::rupiah) ?: empty
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val update by rememberUpdatedState(change)
    val current by rememberUpdatedState(edit)
    fun position(index: Int) = text.take(index).count { it in '0'..'9' }
    val offset = if (edit.digits.isEmpty()) text.length else if (edit.cursor == 0) 2
        else text.indices.first { position(it + 1) == edit.cursor } + 1
    BasicText(text, modifier.liquid(nativeDrag = true, gap = 4.dp, trackCursor = true).padding(end = 4.dp)
        .semantics {
            if (active) textSelectionRange = TextRange(if (edit.replace) 2 else offset, offset)
            setSelection { _, end, _ ->
                update(edit.at(position(end.coerceIn(0, text.length))))
                true
            }
            onClick { update(edit.at(edit.digits.length)); true }
        }
        .pointerInput(text) {
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                fun place(point: Offset) {
                    val line = layout ?: return
                    update(current.at(position(line.getOffsetForPosition(Offset(point.x, line.size.height / 2f)))))
                }
                place(down.position)
                var moving = false
                while (true) {
                    val p = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (p.isConsumed) break
                    val delta = p.position - down.position
                    if (!moving && abs(delta.y) > viewConfiguration.touchSlop && abs(delta.y) > abs(delta.x)) break
                    if (abs(delta.x) > viewConfiguration.touchSlop) moving = true
                    if (moving) place(p.position)
                    if (moving || !p.pressed) p.consume()
                    if (!p.pressed) break
                }
            }
        }.bounceOnChange(text).drawBehind {
            val line = layout ?: return@drawBehind
            if (!active || line.layoutInput.text.text != text) return@drawBehind
            val x = line.getCursorRect(offset).left
            if (edit.replace) {
                val start = line.getCursorRect(2).left
                drawRect(caret.copy(alpha = .22f), Offset(start, 0f), Size(x - start, size.height))
            }
            drawLine(caret, Offset(x, size.height * .1f), Offset(x, size.height * .9f), 2.dp.toPx())
        }, maxLines = 1, onTextLayout = { layout = it },
        style = LocalTextStyle.current.copy(color = color, fontWeight = FontWeight.Medium,
            lineHeight = TextUnit.Unspecified, letterSpacing = (-.035).em),
        autoSize = TextAutoSize.StepBased(11.sp, max.sp, 1.sp))
}
