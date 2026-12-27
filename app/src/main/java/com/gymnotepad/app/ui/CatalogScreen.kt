package com.gymnotepad.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.gymnotepad.app.data.ExerciseDefinition
import com.gymnotepad.app.domain.LoadMode
import com.gymnotepad.app.domain.LoadProgressionType
import com.gymnotepad.app.ui.components.*
import com.gymnotepad.app.ui.theme.Win95 as W
import java.math.BigDecimal

@Composable
internal fun CatalogWindow(title: String, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(W.desktop).statusBarsPadding().padding(W.gap)) {
        Win95Window(title, Modifier.verticalScroll(rememberScrollState()), content)
    }
}

@Composable
fun CatalogScreen(
    exercises: List<ExerciseDefinition>,
    onCreate: (String, LoadMode, LoadProgressionType, List<Long>, Long?, String, String) -> Unit,
    onEdit: (ExerciseDefinition) -> Unit,
    onArchive: (String, Boolean) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var archive by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val current = exercises.find { it.id == editing }
    if (editing != null) {
        BackHandler { editing = null }
        if (editing == "" || current != null) {
            ExerciseEditor(current, exercises, { editing = null }, { item ->
                if (item.id.isEmpty()) {
                    onCreate(item.name, item.loadMode, item.progressionType, item.availableLoadsGrams,
                        item.barWeightGrams, item.notes, item.referenceUrl)
                    archive = false
                } else onEdit(item)
                editing = null
                query = ""
            }, {
                current?.let { onArchive(it.id, !it.archived) }
                editing = null
            })
        }
        return
    }
    val visible = exercises.filter { it.archived == archive && it.name.contains(query.trim(), true) }
    CatalogWindow("Упражнения") {
        Row(horizontalArrangement = Arrangement.spacedBy(W.gap)) {
            Win95Button("Создать…", { editing = "" }, Modifier.weight(1f))
            Win95Button(if (archive) "Активные" else "Архив", { archive = !archive }, Modifier.weight(1f))
        }
        Win95Field("Поиск по названию", query, { query = it }, Modifier.fillMaxWidth())
        Text(if (archive) "Архив · ${visible.size}" else "Активные · ${visible.size}", style = W.bold, color = W.ink)
        ExerciseList(visible) { editing = it }
    }
}

@Composable
internal fun ExerciseList(items: List<ExerciseDefinition>, choose: (String) -> Unit) {
    if (items.isEmpty()) Text("Нет подходящих упражнений", style = W.body, color = W.ink)
    else Win95Table(listOf("Упражнение", "Нагрузка"),
        items.map { listOf(it.name, it.loadMode.displayName()) }, null) { choose(items[it].id) }
}

@Composable
private fun ExerciseEditor(
    item: ExerciseDefinition?,
    exercises: List<ExerciseDefinition>,
    close: () -> Unit,
    save: (ExerciseDefinition) -> Unit,
    toggleArchive: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(item?.name.orEmpty()) }
    var mode by rememberSaveable { mutableStateOf(item?.loadMode ?: LoadMode.EXTERNAL_TOTAL) }
    var progression by rememberSaveable { mutableStateOf(item?.progressionType ?: LoadProgressionType.BARBELL_PLATES) }
    var loads by rememberSaveable { mutableStateOf(item?.availableLoadsGrams?.joinToString("; ") { it.kgText() }.orEmpty()) }
    var bar by rememberSaveable { mutableStateOf(item?.barWeightGrams?.kgText() ?: "20") }
    var notes by rememberSaveable { mutableStateOf(item?.notes.orEmpty()) }
    var url by rememberSaveable { mutableStateOf(item?.referenceUrl.orEmpty()) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    val copy = item?.used == true && mode != item.loadMode
    val id = if (copy) "" else item?.id.orEmpty()
    val custom = progression == LoadProgressionType.CUSTOM_VALUES
    val barbell = progression == LoadProgressionType.BARBELL_PLATES
    val weights = if (custom && loads.isNotBlank()) loads.trim().split(Regex("[;\\s]+")) else emptyList()
    val error = when {
        name.isBlank() -> "Введите название"
        exercises.any { it.id != id && it.name.equals(name.trim(), true) } -> "Название уже занято. Проверьте также архив."
        weights.any { (it.toGrams() ?: -1) < 0 } -> "Проверьте веса. Пример записи в кг — 5; 7,5; 10"
        barbell && (bar.toGrams() ?: 0) <= 0 -> "Укажите положительный вес грифа"
        url.isNotBlank() && !url.trim().isWebUrl() -> "Ссылка должна начинаться с https:// или http://"
        else -> null
    }
    CatalogWindow(if (item == null) "Новое упражнение" else "Свойства упражнения") {
        Win95Field("Название", name, { name = it }, Modifier.fillMaxWidth())
        Choice("Тип нагрузки", LoadMode.entries, mode, { it.displayName() }) { mode = it }
        if (copy) Text("Есть записи тренировок. Для другого типа укажите новое название. Исходное упражнение сохранится.",
            Modifier.background(W.note).padding(W.gap), color = W.ink, style = W.body)
        Choice("Схема нагрузки", LoadProgressionType.entries, progression, { it.displayName() }) { progression = it }
        if (custom) Win95Field("Веса в кг через ; (например 5; 7,5; 10)", loads, { loads = it }, Modifier.fillMaxWidth())
        if (barbell) Win95Field("Вес грифа, кг", bar, { bar = it }, Modifier.fillMaxWidth())
        Win95Field("Памятка", notes, { notes = it }, Modifier.fillMaxWidth())
        Win95Field("Ссылка на технику", url, { url = it }, Modifier.fillMaxWidth())
        if (error != null) Text(error, style = W.body, color = W.ink)
        Win95Button(if (copy) "Создать отдельное упражнение" else "Сохранить", {
            save(ExerciseDefinition(id, name.trim(), mode, progression,
                weights.mapNotNull { it.toGrams() }.distinct().sorted(), if (barbell) bar.toGrams() else null,
                notes.trim(), url.trim()))
        }, Modifier.fillMaxWidth(), enabled = error == null)
        if (item != null) Win95Button(if (item.archived) "Восстановить" else "В архив…",
            { if (item.archived) toggleArchive() else confirm = true }, Modifier.fillMaxWidth())
        Win95Button("Отмена", close, Modifier.fillMaxWidth())
    }
    if (confirm) Win95Dialog("В архив?", "«${item?.name}» исчезнет из нового выбора. История, тренировка и шаблоны сохранятся.",
        "В архив", toggleArchive, { confirm = false })
}

@Composable
private fun <T> Choice(label: String, values: List<T>, selected: T, title: (T) -> String, choose: (T) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Win95Button("$label · ${title(selected)} ▾", { expanded = !expanded }, Modifier.fillMaxWidth())
    if (expanded) Win95Table(listOf(label), values.map { listOf(title(it)) }, values.indexOf(selected)) {
        choose(values[it])
        expanded = false
    }
}

private fun String.isWebUrl(): Boolean =
    startsWith("https://", ignoreCase = true) || startsWith("http://", ignoreCase = true)

private fun LoadMode.displayName(): String = when (this) {
    LoadMode.EXTERNAL_TOTAL -> "Общий вес"
    LoadMode.DUMBBELL_PER_HAND -> "Одна гантель"
    LoadMode.MACHINE -> "Тренажёр"
    LoadMode.BODYWEIGHT -> "Вес тела"
    LoadMode.BODYWEIGHT_ADDED -> "Вес тела +"
    LoadMode.ASSISTANCE -> "Помощь"
}

private fun LoadProgressionType.displayName(): String = when (this) {
    LoadProgressionType.DUMBBELL_2_KG -> "Гантели +2 кг"
    LoadProgressionType.CUSTOM_VALUES -> "Список весов"
    LoadProgressionType.BARBELL_PLATES -> "Штанга и блины"
    LoadProgressionType.PLATE_LOADED -> "Тренажёр под блины"
    LoadProgressionType.NONE -> "Без автоприбавки"
}

private fun String.toGrams(): Long? = runCatching {
    replace(',', '.').toBigDecimalOrNull()?.multiply(BigDecimal(1_000))?.longValueExact()
}.getOrNull()

private fun Long.kgText(): String = BigDecimal.valueOf(this, 3).stripTrailingZeros().toPlainString()
