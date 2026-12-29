package com.gymnotepad.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import com.gymnotepad.app.ui.theme.Win95 as W

internal fun Modifier.bevel(inset: Boolean = false, focus: Boolean = false) = drawBehind {
    val px = 1.dp.roundToPx().toFloat()
    fun frame(d: Float, high: Color, low: Color) {
        val width = size.width - 2 * d
        val height = size.height - 2 * d
        drawRect(high, Offset(d, d), Size(width, px))
        drawRect(high, Offset(d, d), Size(px, height))
        drawRect(low, Offset(d, d + height - px), Size(width, px))
        drawRect(low, Offset(d + width - px, d), Size(px, height))
    }
    if (inset) {
        frame(0f, W.shadow, W.paper)
        frame(px, W.ink, W.light)
    } else {
        frame(0f, W.paper, W.ink)
        frame(px, W.light, W.shadow)
    }
    if (focus) {
        val d = px * 4
        drawRect(W.ink, Offset(d, d), Size(size.width - 2*d, size.height - 2*d),
            style = Stroke(px, pathEffect = PathEffect.dashPathEffect(floatArrayOf(px*2, px*2))))
    }
}.padding(2.dp)

@Composable
fun Win95Button(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    description: String = label,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    Box(
        modifier.sizeIn(minWidth = W.touch, minHeight = W.touch)
            .background(W.face)
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .bevel(pressed, focused).padding(W.gap),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, Modifier.offset { IntOffset(0, if (pressed) 1.dp.roundToPx() else 0) }
            .clearAndSetSemantics { contentDescription = description },
            color = if (enabled) W.ink else Color.DarkGray, style = W.bold, textAlign = TextAlign.Center)
    }
}

@Composable
fun Win95Field(
    label: String, value: String, onChange: (String) -> Unit,
    modifier: Modifier = Modifier, keyboard: KeyboardType = KeyboardType.Text, singleLine: Boolean = true,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = W.body, color = W.ink)
        BasicTextField(
            value, onChange,
            modifier = Modifier.fillMaxWidth().heightIn(min = W.touch)
                .background(W.paper).bevel(true, focused).padding(10.dp)
                .semantics { contentDescription = label },
            textStyle = W.bold.copy(color = W.ink), singleLine = singleLine, minLines = if (singleLine) 1 else 3,
            keyboardOptions = KeyboardOptions(keyboardType = keyboard), interactionSource = source,
        )
    }
}

@Composable
fun Win95NumberPicker(
    label: String, value: String, onChange: (String) -> Unit,
    decrease: (() -> Unit)?, increase: (() -> Unit)?, modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Decimal,
) {
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Win95Button("−", decrease ?: {}, enabled = decrease != null, description = "Уменьшить — $label")
        Win95Field(label, value, onChange, Modifier.weight(1f), keyboard)
        Win95Button("+", increase ?: {}, enabled = increase != null, description = "Увеличить — $label")
    }
}

@Composable
fun Win95CheckBox(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = W.touch)
        .toggleable(checked, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(W.gap)) {
        Box(Modifier.size(26.dp).background(W.paper).bevel(true), contentAlignment = Alignment.Center) {
            if (checked) androidx.compose.foundation.Canvas(Modifier.size(18.dp)) {
                drawLine(W.ink, Offset(0f, size.height*.5f), Offset(size.width*.4f, size.height*.9f), 3.dp.toPx())
                drawLine(W.ink, Offset(size.width*.4f, size.height*.9f), Offset(size.width, size.height*.1f), 3.dp.toPx())
            }
        }
        Text(label, color = W.ink, style = W.body)
    }
}

@Composable
fun Win95ProgressBar(completed: Int, total: Int, modifier: Modifier = Modifier) {
    val fraction = if (total > 0) completed.coerceIn(0, total).toFloat() / total else 0f
    androidx.compose.foundation.Canvas(modifier.fillMaxWidth().height(20.dp)
        .semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f) }
        .background(W.face).bevel(true).padding(2.dp)) {
        val step = 14.dp.toPx()
        val end = size.width * fraction
        var x = 0f
        while (x < end) {
            drawRect(W.title, Offset(x, 0f), Size(minOf(step - 2.dp.toPx(), end - x), size.height))
            x += step
        }
    }
}
