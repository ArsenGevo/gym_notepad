package com.gymnotepad.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.gymnotepad.app.data.ExerciseDefinition
import com.gymnotepad.app.data.TemplateExercise
import com.gymnotepad.app.data.WorkoutTemplate
import com.gymnotepad.app.ui.components.*
import com.gymnotepad.app.ui.theme.Win95 as W

@Composable
fun TemplatesScreen(
    templates: List<WorkoutTemplate>,
    exercises: List<ExerciseDefinition>,
    onCreateTemplate: (String) -> Unit,
    onRestore: (String) -> Unit,
    onReplace: (String, String) -> Unit,
    onCatalog: () -> Unit,
    onAddExercise: (String, String) -> Unit,
    onUpdatePrescription: (String, Int, Int, Int) -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var picker by rememberSaveable { mutableStateOf<String?>(null) }
    val template = templates.find { it.id == selected }
    BackHandler(selected != null) { if (picker != null) picker = null else selected = null }
    if (template == null) {
        CatalogWindow("Шаблоны") {
            if (templates.isNotEmpty()) Win95Table(listOf("Название", "Упражнения"), templates.map { t ->
                listOf(t.name, t.exercises.size.toString() + if (t.exercises.any { it.archived }) " · есть архивные" else "")
            }, null) { selected = templates[it].id }
            Win95Field("Новый шаблон", name, { name = it }, Modifier.fillMaxWidth())
            Win95Button("Создать шаблон", { onCreateTemplate(name.trim()); name = "" }, Modifier.fillMaxWidth(),
                enabled = name.isNotBlank() && templates.none { it.name.equals(name.trim(), true) })
            Win95Button("Каталог упражнений", onCatalog, Modifier.fillMaxWidth())
        }
    } else if (picker != null) {
        var query by rememberSaveable { mutableStateOf("") }
        val row = template.exercises.find { it.id == picker }
        CatalogWindow(row?.let { "Заменить · ${it.exerciseName}" } ?: "Добавить упражнение") {
            Win95Button("Отмена", { picker = null })
            Win95Field("Поиск", query, { query = it }, Modifier.fillMaxWidth())
            ExerciseList(exercises.filter { item ->
                !item.archived && item.name.contains(query.trim(), true) && template.exercises.none { it.exerciseId == item.id }
            }) { id ->
                if (row == null) onAddExercise(template.id, id) else onReplace(row.id, id)
                picker = null
            }
            Win95Button("Каталог упражнений", onCatalog, Modifier.fillMaxWidth())
        }
    } else {
        CatalogWindow(template.name) {
            Win95Button("← Шаблоны", { selected = null })
            Win95Button("Добавить упражнение…", { picker = "" }, Modifier.fillMaxWidth())
            template.exercises.forEach { row ->
                Win95Window(row.exerciseName) {
                    if (row.archived) {
                        Text("В архиве · остаётся в шаблоне", style = W.bold, color = W.ink)
                        Win95Button("Восстановить", { onRestore(row.exerciseId) }, Modifier.fillMaxWidth())
                    }
                    Prescription(row, onUpdatePrescription)
                    Win95Button("Заменить…", { picker = row.id }, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun Prescription(row: TemplateExercise, update: (String, Int, Int, Int) -> Unit) {
    Counter("Подходы", row.workSetCount) { update(row.id, it, row.repMin, row.repMax) }
    Counter("Повторы от", row.repMin) { update(row.id, row.workSetCount, it, maxOf(it, row.repMax)) }
    Counter("Повторы до", row.repMax) { update(row.id, row.workSetCount, minOf(it, row.repMin), it) }
}

@Composable
private fun Counter(label: String, value: Int, change: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(W.gap)) {
        Text(label, Modifier.weight(1f), color = W.ink, style = W.body)
        Win95Button("−", { change(value - 1) }, enabled = value > 1, description = "Уменьшить — $label")
        Text(value.toString(), color = W.ink, style = W.bold)
        Win95Button("+", { change(value + 1) }, description = "Увеличить — $label")
    }
}
