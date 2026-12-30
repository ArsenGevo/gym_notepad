package com.gymnotepad.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.gymnotepad.app.ui.theme.Win95 as W

@Composable
fun Win95Window(
    title: String,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
    contentModifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth().background(W.face).bevel().padding(2.dp)) {
        Row(Modifier.fillMaxWidth().background(W.title), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f).padding(W.gap).semantics { heading() },
                color = W.paper, style = W.heading)
            if (onClose != null) {
                Win95Button("×", onClose, Modifier.padding(3.dp), description = "Закрыть окно «$title»")
            }
        }
        Column(contentModifier.fillMaxWidth().padding(W.gap), verticalArrangement = Arrangement.spacedBy(W.gap),
            content = content)
    }
}

@Composable
fun Win95Modal(title: String, dismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = dismiss) {
        Win95Window(title, Modifier.verticalScroll(rememberScrollState()), content = content)
    }
}

@Composable
fun Win95Dialog(
    title: String, message: String, action: String, confirm: () -> Unit, dismiss: () -> Unit,
    cancelLabel: String? = "Отмена",
) {
    Win95Modal(title, dismiss) {
        Text(message, color = W.ink, style = W.body)
        Win95Button(action, confirm, Modifier.fillMaxWidth())
        if (cancelLabel != null) Win95Button(cancelLabel, dismiss, Modifier.fillMaxWidth())
    }
}

@Composable
fun Win95Table(headers: List<String>, rows: List<List<String>>, selected: Int? = null, onSelect: ((Int) -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().background(W.paper).bevel(true)) {
        Row {
            headers.forEach {
                Text(it, Modifier.weight(1f).background(W.face).bevel().padding(4.dp).semantics { heading() },
                    style = W.bold, color = W.ink)
            }
        }
        rows.forEachIndexed { index, cells ->
            val active = index == selected
            Row(Modifier.fillMaxWidth().heightIn(min = W.touch)
                .background(if (active) W.title else W.paper)
                .then(if (onSelect == null) Modifier else Modifier.selectable(active) { onSelect(index) }), verticalAlignment = Alignment.CenterVertically) {
                headers.indices.forEach { col ->
                    Text(cells.getOrNull(col).orEmpty(), Modifier.weight(1f).padding(5.dp),
                        style = W.body, color = if (active) W.paper else W.ink)
                }
            }
        }
    }
}

@Composable
fun Win95ResumeBar(done: Int, total: Int, resume: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(W.face).bevel().padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Win95Button(if (total == 0) "Продолжить тренировку" else "Продолжить тренировку · $done из $total",
            resume, Modifier.fillMaxWidth())
        if (total > 0) Win95ProgressBar(done, total)
    }
}

@Preview(widthDp = 360, showBackground = true)
@Preview(widthDp = 360, fontScale = 1.5f, showBackground = true)
@Composable
private fun ControlsPreview() {
    var selected by remember { mutableIntStateOf(1) }
    var checked by remember { mutableStateOf(false) }
    var weight by remember { mutableStateOf("32") }
    var dialog by remember { mutableStateOf(false) }
    Column(Modifier.background(W.desktop).padding(W.gap), verticalArrangement = Arrangement.spacedBy(W.gap)) {
        Win95Window("Жим гантелей на наклонной") {
            Win95Table(listOf("№", "кг", "Повт.", "Ранее"),
                listOf(listOf("1", "32", "10", "32 × 10"), listOf("2", "32", "—", "32 × 9")),
                selected) { selected = it }
            Win95NumberPicker("Вес гантели, кг", weight, { weight = it },
                { weight = ((weight.toIntOrNull() ?: 0) - 2).coerceAtLeast(0).toString() },
                { weight = ((weight.toIntOrNull() ?: 0) + 2).toString() })
            Win95CheckBox("Отказ", checked) { checked = it }
            Win95Button("Сохранить подход", { dialog = true }, Modifier.fillMaxWidth())
            Win95Button("Недоступно", {}, enabled = false)
        }
        Win95ResumeBar(4, 12) {}
    }
    if (dialog) Win95Dialog("Тренировка", "Сохранить подход?", "Да", { dialog = false }, { dialog = false })
}
