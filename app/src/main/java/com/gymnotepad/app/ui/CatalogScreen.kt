package com.gymnotepad.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
internal fun CatalogWindow(title: String, onClose: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(W.desktop).statusBarsPadding().padding(W.gap)) {
        val scroll = Modifier.verticalScroll(rememberScrollState())
        if (onClose == null) Win95Window(title, scroll, content = content)
        else Win95Window(title, onClose = onClose, contentModifier = scroll, content = content)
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
    var browsing by rememberSaveable { mutableStateOf(false) }
    var preset by rememberSaveable { mutableStateOf<String?>(null) }
    val current = if (editing == "") library.find { it.name == preset }?.draft()
        else exercises.find { it.id == editing }
    if (editing != null) {
        BackHandler { editing = null }
        if (editing == "" || current != null) {
            ExerciseEditor(current, exercises, { editing = null }, { item ->
                if (item.id.isEmpty()) {
                    onCreate(item.name, item.loadMode, item.progressionType, item.availableLoadsGrams,
                        item.barWeightGrams, item.notes, item.referenceUrl)
                    archive = false
                    browsing = false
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
    if (browsing) {
        BackHandler { browsing = false }
        LibraryScreen(exercises, { browsing = false }) {
            preset = it
            editing = ""
        }
        return
    }
    val visible = exercises.filter { it.archived == archive && it.name.contains(query.trim(), true) }
    CatalogWindow("Упражнения") {
        Row(horizontalArrangement = Arrangement.spacedBy(W.gap)) {
            Win95Button("Создать…", { preset = null; editing = "" }, Modifier.weight(1f))
            Win95Button(if (archive) "Активные" else "Архив", { archive = !archive }, Modifier.weight(1f))
        }
        if (!archive) Win95Button("Из библиотеки · ${library.size}", { browsing = true }, Modifier.fillMaxWidth())
        Win95Field("Поиск по названию", query, { query = it }, Modifier.fillMaxWidth())
        Text(if (archive) "Архив · ${visible.size}" else "Активные · ${visible.size}", style = W.bold, color = W.ink)
        ExerciseList(visible) { editing = it }
    }
}

@Composable
internal fun ExerciseList(items: List<ExerciseDefinition>, choose: (String) -> Unit) {
    if (items.isEmpty()) Text("Нет подходящих упражнений", style = W.body, color = W.ink)
    else ExerciseGrid(items, { it.name }, { it.loadMode }, { it.loadMode.displayName() }) { choose(it.id) }
}

@Composable
private fun LibraryScreen(exercises: List<ExerciseDefinition>, close: () -> Unit, choose: (String) -> Unit) {
    var group by rememberSaveable { mutableStateOf("Все") }
    var query by rememberSaveable { mutableStateOf("") }
    val known = exercises.associateBy { it.name.trim().lowercase() }
    val matches = library.filter { (group == "Все" || it.group == group) && it.name.contains(query.trim(), true) }
    CatalogWindow("Библиотека упражнений") {
        Win95Button("Назад к моим упражнениям", close, Modifier.fillMaxWidth())
        Win95Field("Поиск по названию", query, { query = it }, Modifier.fillMaxWidth())
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (label in listOf("Все") + library.map { it.group }.distinct()) {
                Win95Button(if (group == label) "✓ $label" else label, { group = label })
            }
        }
        if (matches.isEmpty()) Text("Нет подходящих упражнений", style = W.body, color = W.ink)
        ExerciseGrid(matches, { it.name }, { it.mode }, {
            when (known[it.name.lowercase()]?.archived) {
                true -> "В архиве"
                false -> "✓ Добавлено"
                null -> "+ ${it.group}"
            }
        }, { it.name.lowercase() !in known }) { choose(it.name) }
    }
}

@Composable
private fun <T> ExerciseGrid(
    items: List<T>, name: (T) -> String, mode: (T) -> LoadMode, caption: (T) -> String,
    enabled: (T) -> Boolean = { true }, choose: (T) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = (maxWidth.value / (142 * LocalDensity.current.fontScale)).toInt().coerceIn(1, 4)
        Column(verticalArrangement = Arrangement.spacedBy(W.gap)) {
            for (row in items.chunked(columns)) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(W.gap)) {
                    for (item in row) {
                        val active = enabled(item)
                        Column(
                            Modifier.weight(1f).fillMaxHeight().bevel()
                                .background(if (active) W.paper else W.light)
                                .clickable(enabled = active) { choose(item) }.padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            ExerciseIcon(name(item), mode(item), 52.dp)
                            Text(name(item), style = W.bold, color = W.ink, textAlign = TextAlign.Center)
                            Spacer(Modifier.weight(1f))
                            Text(caption(item), style = W.body, color = if (active) W.title else W.success,
                                textAlign = TextAlign.Center)
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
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
    CatalogWindow(if (item?.id.isNullOrEmpty()) "Новое упражнение" else "Свойства упражнения") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(W.gap)) {
            ExerciseIcon(name, mode)
            Win95Field("Название", name, { name = it }, Modifier.weight(1f))
        }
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
        if (item != null && item.id.isNotEmpty()) Win95Button(if (item.archived) "Восстановить" else "В архив…",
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
