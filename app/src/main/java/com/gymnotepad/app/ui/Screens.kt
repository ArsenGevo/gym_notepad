package com.gymnotepad.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.style.TextOverflow
import com.gymnotepad.app.ui.components.*
import com.gymnotepad.app.ui.theme.Win95 as W
import com.gymnotepad.app.domain.LoadPlanner
import com.gymnotepad.app.domain.LoadProgressionType
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gymnotepad.app.domain.EffortMark
import com.gymnotepad.app.domain.LoadMode
import com.gymnotepad.app.domain.adjustRestDuration
import com.gymnotepad.app.domain.formatRestDuration
import com.gymnotepad.app.domain.remainingRestSeconds
import com.gymnotepad.app.data.ActiveWorkout
import com.gymnotepad.app.data.BodyWeightMeasurement
import com.gymnotepad.app.data.ExerciseDefinition
import com.gymnotepad.app.data.WorkoutSet
import com.gymnotepad.app.data.WorkoutTemplate
import com.gymnotepad.app.data.WeightUnit
import com.gymnotepad.app.domain.symbol
import com.gymnotepad.app.domain.toWeightGrams
import com.gymnotepad.app.domain.toWeightText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun WeightScreen(
    bodyWeight: List<BodyWeightMeasurement>,
    onSaveBodyWeight: (Long) -> Unit,
    onDeleteBodyWeight: (String) -> Unit,
    weightUnit: WeightUnit,
) {
    var showWeightDialog by rememberSaveable { mutableStateOf(false) }
    var weightInput by rememberSaveable { mutableStateOf("") }
    var weightToDelete by rememberSaveable { mutableStateOf<String?>(null) }
    val parsedWeight = weightInput.toWeightGrams(weightUnit)
    val latestWeight = bodyWeight.firstOrNull()

    BackHandler(showWeightDialog) { showWeightDialog = false }
    CatalogWindow("Вес тела") {
        if (showWeightDialog) {
            Win95Field("Вес, ${weightUnit.symbol}", weightInput, { weightInput = it },
                Modifier.fillMaxWidth(), KeyboardType.Decimal)
            Text("Допустимый диапазон · 20–500 кг", style = W.body, color = W.ink)
            Row(horizontalArrangement = Arrangement.spacedBy(W.gap)) {
                Win95Button("Сохранить", {
                    parsedWeight?.let(onSaveBodyWeight)
                    showWeightDialog = false
                }, Modifier.weight(1f), enabled = parsedWeight in 20_000L..500_000L)
                Win95Button("Отмена", { showWeightDialog = false }, Modifier.weight(1f))
            }
        } else {
            Win95Button("Новое измерение", {
                weightInput = latestWeight?.weightGrams?.toWeightText(weightUnit).orEmpty()
                showWeightDialog = true
            }, Modifier.fillMaxWidth())
        }
        if (latestWeight == null) Text("Добавьте первое измерение", style = W.body, color = W.ink)
        else {
            WeightTrend(bodyWeight, weightUnit)
            Win95Table(listOf("Дата", "Вес, ${weightUnit.symbol}"), bodyWeight.take(12).map {
                listOf(it.measuredAt.toMeasurementDate(), it.weightGrams.toWeightText(weightUnit))
            })
            Win95Button("Удалить последнее…", { weightToDelete = latestWeight.id }, Modifier.fillMaxWidth())
        }
    }
    bodyWeight.find { it.id == weightToDelete }?.let { record ->
        Win95Dialog("Удалить измерение?",
            "${record.measuredAt.toMeasurementDate()} · ${record.weightGrams.toWeightText(weightUnit)} ${weightUnit.symbol}",
            "Удалить", { onDeleteBodyWeight(record.id); weightToDelete = null }, { weightToDelete = null })
    }
}

@Composable
fun StartWorkoutScreen(
    templates: List<WorkoutTemplate>,
    onBack: () -> Unit,
    onStartTemplate: (String) -> Unit,
    onStartPrevious: () -> Unit,
    onStartEmpty: () -> Unit,
) {
    CatalogWindow("Начать тренировку", onClose = onBack) {
        Win95Window("Из шаблона") {
            if (templates.isEmpty()) Text("Шаблоны загружаются…", style = W.body, color = W.ink)
            templates.forEach { template ->
                Win95Button("${template.name} · ${template.exercises.size} упр.",
                    { onStartTemplate(template.id) }, Modifier.fillMaxWidth())
                if (template.exercises.any { it.archived }) {
                    Text("Есть архивные упражнения. Для замены откройте «Шаблоны».",
                        Modifier.background(W.note).padding(W.gap), color = W.ink, style = W.body)
                }
            }
        }
        Win95Button("Повторить прошлую", onStartPrevious, Modifier.fillMaxWidth())
        Text("Скопировать упражнения и целевые подходы.", style = W.body, color = W.ink)
        Win95Button("Пустая тренировка", onStartEmpty, Modifier.fillMaxWidth())
        Text("Добавить упражнения непосредственно в зале.", style = W.body, color = W.ink)
    }
}

@Composable
fun ActiveWorkoutScreen(
    workout: ActiveWorkout?,
    exercises: List<ExerciseDefinition>,
    weightUnit: WeightUnit,
    defaultRestSeconds: Int,
    defaultAutoStartRestTimer: Boolean,
    onSaveSet: (String, Long?, Int?, EffortMark) -> Unit,
    onAddExercise: (String, String) -> Unit,
    onReplaceExercise: (String, String) -> Unit,
    onRemoveExercise: (String) -> Unit,
    onMoveExercise: (String, Int) -> Unit,
    onAddSet: (String) -> Unit,
    onRemoveLastSet: (String) -> Unit,
    onUpdateWorkoutNote: (String, String) -> Unit,
    onFinish: (String) -> Unit,
) {
    var showExercisePicker by rememberSaveable { mutableStateOf(false) }
    var exerciseToReplace by rememberSaveable { mutableStateOf<String?>(null) }
    var exerciseToRemove by rememberSaveable { mutableStateOf<String?>(null) }
    var showFinishWarning by rememberSaveable { mutableStateOf(false) }
    var restDurationSeconds by rememberSaveable { mutableIntStateOf(defaultRestSeconds) }
    var restSecondsRemaining by rememberSaveable { mutableIntStateOf(defaultRestSeconds) }
    var restTimerEndMillis by rememberSaveable { mutableLongStateOf(0L) }
    var restTimerRunning by rememberSaveable { mutableStateOf(false) }
    var restTimerAutoStart by rememberSaveable { mutableStateOf(defaultAutoStartRestTimer) }
    val incompleteSetCount = workout?.exercises?.sumOf { exercise ->
        exercise.sets.count { !it.completed }
    } ?: 0
    val startRestTimer: (Int) -> Unit = { seconds ->
        restSecondsRemaining = seconds
        restTimerEndMillis = System.currentTimeMillis() + seconds * 1_000L
        restTimerRunning = true
    }

    LaunchedEffect(restTimerRunning, restTimerEndMillis) {
        while (restTimerRunning) {
            val remaining = remainingRestSeconds(restTimerEndMillis, System.currentTimeMillis())
            restSecondsRemaining = remaining
            if (remaining == 0) {
                restTimerRunning = false
            } else {
                delay(250L)
            }
        }
    }

    if (workout == null) return
    if (showExercisePicker || exerciseToReplace != null) {
        val replacing = exerciseToReplace
        fun closePicker() {
            showExercisePicker = false
            exerciseToReplace = null
        }
        Win95Modal(if (replacing == null) "Добавить упражнение" else "Заменить упражнение", ::closePicker) {
            var query by rememberSaveable { mutableStateOf("") }
            Win95Button("Отмена", ::closePicker, Modifier.fillMaxWidth())
            if (replacing != null) {
                Text("Выполненные подходы останутся у нового упражнения. Остальные будут заполнены заново.",
                    Modifier.background(W.note).padding(W.gap), color = W.ink, style = W.body)
            }
            Win95Field("Поиск по названию", query, { query = it }, Modifier.fillMaxWidth())
            ExerciseList(exercises.filter { !it.archived && it.name.contains(query.trim(), true) }) { id ->
                if (replacing == null) onAddExercise(workout.id, id) else onReplaceExercise(replacing, id)
                closePicker()
            }
        }
    }

    exerciseToRemove?.let { id ->
        Win95Dialog("Удалить упражнение?", "Упражнение, его подходы и комментарий будут удалены из тренировки.",
            "Удалить", { exerciseToRemove = null; onRemoveExercise(id) }, { exerciseToRemove = null })
    }
    if (showFinishWarning) {
        Win95Dialog("Завершить тренировку?",
            if (workout.exercises.isEmpty()) "В тренировке пока нет упражнений."
            else "Осталось незаполненных подходов — $incompleteSetCount.",
            "Завершить всё равно", { showFinishWarning = false; onFinish(workout.id) },
            { showFinishWarning = false }, cancelLabel = "Продолжить тренировку")
    }

    val all = workout.exercises.flatMap { it.sets }
    val nextSet = all.firstOrNull { !it.completed }?.id
    var selectedSet by rememberSaveable { mutableStateOf<String?>(null) }
    var tools by rememberSaveable { mutableStateOf<String?>(null) }
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(all.map { it.id }) {
        if (all.none { it.id == selectedSet }) selectedSet = null
    }
    var removingSet by rememberSaveable { mutableStateOf<String?>(null) }
    removingSet?.let { id ->
        Win95Dialog("Удалить последний подход?", "Последний подход и его данные будут удалены.", "Удалить", {
            onRemoveLastSet(id)
            removingSet = null
        }, { removingSet = null })
    }
    var timer by rememberSaveable { mutableStateOf(false) }
    if (timer) {
        Dialog(onDismissRequest = { timer = false }) {
            Win95Window("Таймер отдыха", Modifier.verticalScroll(rememberScrollState())) {
                Text(formatRestDuration(restSecondsRemaining), color = W.title, style = W.heading)
                Win95ProgressBar(restSecondsRemaining, restDurationSeconds)
                Row {
                    listOf(-30, 30).forEach { delta ->
                        Win95Button(if (delta > 0) "+30 с" else "−30 с", {
                            restDurationSeconds = adjustRestDuration(restDurationSeconds, delta)
                            restSecondsRemaining = restDurationSeconds
                            restTimerRunning = false
                        }, Modifier.weight(1f))
                    }
                }
                Row {
                    Win95Button(if (restTimerRunning) "Пауза" else "Старт", {
                        if (restTimerRunning) {
                            restSecondsRemaining = remainingRestSeconds(restTimerEndMillis, System.currentTimeMillis())
                            restTimerRunning = false
                        } else startRestTimer(restSecondsRemaining.takeIf { it > 0 } ?: restDurationSeconds)
                    }, Modifier.weight(1f))
                    Win95Button("Сброс", {
                        restTimerRunning = false
                        restSecondsRemaining = restDurationSeconds
                    }, Modifier.weight(1f))
                }
                Win95CheckBox("Автостарт после подхода", restTimerAutoStart) { restTimerAutoStart = it }
                Win95Button("Свернуть", { timer = false }, Modifier.fillMaxWidth())
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(W.desktop).statusBarsPadding().padding(5.dp)) {
        val compact = maxHeight < 280.dp
        Column(Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!compact) Row(Modifier.fillMaxWidth().background(W.title).padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(workout.name, Modifier.weight(1f).padding(4.dp), color = W.paper, style = W.heading,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Win95Button("Завершить", {
                    if (workout.exercises.isEmpty() || incompleteSetCount > 0) showFinishWarning = true
                    else onFinish(workout.id)
                })
            }
            Row(Modifier.fillMaxWidth().background(W.face).bevel().padding(3.dp),
                verticalAlignment = Alignment.CenterVertically) {
                val completed = all.size - incompleteSetCount
                Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text("$completed из ${all.size} подходов", style = W.bold, color = W.ink)
                    Win95ProgressBar(completed, all.size)
                }
                Win95Button("Отдых " + formatRestDuration(restSecondsRemaining), { timer = true })
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                workout.exercises.forEachIndexed { index, exercise ->
                    key(exercise.id, exercise.definitionId) {
                        val rows = exercise.sets
                        val set = rows.find { it.id == selectedSet }
                        val done = rows.count { it.completed }
                        val expanded = tools == exercise.id
                        Column(Modifier.fillMaxWidth().background(W.face).bevel().padding(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Row(Modifier.weight(1f).heightIn(min = W.touch),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    ExerciseIcon(exercise.name, exercise.loadMode, 42.dp)
                                    Text(exercise.name, Modifier.weight(1f).padding(horizontal = 4.dp),
                                        style = W.bold, color = W.ink)
                                    val complete = done == rows.size && done > 0
                                    Text((if (complete) "✓ " else "") + "$done/${rows.size}",
                                        style = W.bold, color = if (complete) W.success else W.ink)
                                }
                                Win95Button(if (expanded) "×" else "…",
                                    { tools = if (expanded) null else exercise.id },
                                    description = "Управление упражнением")
                            }
                            if (expanded) {
                                Row {
                                    Win95Button("↑", { onMoveExercise(exercise.id, -1) }, enabled = index > 0, description = "Выше")
                                    Win95Button("↓", { onMoveExercise(exercise.id, 1) },
                                        enabled = index < workout.exercises.lastIndex, description = "Ниже")
                                    Win95Button("Заменить", { exerciseToReplace = exercise.id }, Modifier.weight(1f))
                                    Win95Button("Удалить", { exerciseToRemove = exercise.id }, Modifier.weight(1f))
                                }
                                Row {
                                    Win95Button("+ Подход", { onAddSet(exercise.id) }, Modifier.weight(1f))
                                    Win95Button("− Последний", {
                                        removingSet = exercise.id
                                    }, Modifier.weight(1f),
                                        enabled = exercise.sets.size > 1)
                                }
                                Text("Цель: ${exercise.repMin}–${exercise.repMax} · ${exercise.loadMode.loadHint()}",
                                    style = W.body, color = W.ink)
                                if (exercise.instructions.isNotBlank()) {
                                    Text(exercise.instructions, Modifier.fillMaxWidth().background(W.note).padding(6.dp),
                                        style = W.body, color = W.ink)
                                }
                                if (exercise.referenceUrl.startsWith("https://", true) || exercise.referenceUrl.startsWith("http://", true)) {
                                    val handler = LocalUriHandler.current
                                    Win95Button("Открыть пример", { runCatching { handler.openUri(exercise.referenceUrl) } })
                                }
                            }
                            val drafts = rows.map { row ->
                                key(row.id) {
                                    rememberSaveable(saver = SetDraft.saver) { SetDraft() }
                                }
                            }
                            val bodyOnly = exercise.loadMode == LoadMode.BODYWEIGHT
                            Column(Modifier.fillMaxWidth().background(W.paper).bevel(true)) {
                                JournalLine("№", if (bodyOnly) null else weightUnit.symbol, "Повт.", "Ранее",
                                    header = true)
                                rows.forEachIndexed { n, row ->
                                    val draft = drafts[n]
                                    val pending = draft.weight != null || draft.repetitions != null || draft.mark != null
                                    val marker = when {
                                        pending -> "✎"
                                        row.completed -> "✓"
                                        row.id == nextSet -> "▶"
                                        else -> ""
                                    }
                                    val number = row.order + 1
                                    val previous = setResult(row.previousLoadGrams?.toWeightText(weightUnit),
                                        row.previousReps?.toString(), bodyOnly)
                                    val weight = if (bodyOnly) null else
                                        row.loadGrams?.takeIf { row.completed }?.toWeightText(weightUnit) ?: "—"
                                    JournalLine(
                                        "$number $marker".trimEnd(), weight,
                                        row.reps?.takeIf { row.completed }?.toString() ?: "—", previous,
                                        completed = row.completed, next = row.id == nextSet,
                                        modifier = Modifier.semantics {
                                            contentDescription = "${exercise.name}, подход №$number" +
                                                if (pending) ", черновик" else ""
                                        }.clickable(role = Role.Button) { selectedSet = row.id },
                                    )
                                }
                            }
                            if (set != null) {
                                val n = rows.indexOf(set)
                                val initial = if (set.completed) set.loadGrams else set.loadGrams
                                    ?: rows.subList(0, n).lastOrNull { it.completed }?.loadGrams
                                    ?: set.previousLoadGrams
                                Win95Modal(exercise.name, { selectedSet = null }) {
                                    SetEditor95(set, drafts[n], initial, exercise.loadMode,
                                        exercises.find { it.id == exercise.definitionId }, weightUnit) { load, reps, effort ->
                                        onSaveSet(set.id, load, reps, effort)
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        drafts[n].clear()
                                        if (!set.completed && restTimerAutoStart) startRestTimer(restDurationSeconds)
                                        selectedSet = null
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Win95Button("Свернуть", { selectedSet = null }, Modifier.weight(1f))
                                        Win95Button("Отмена", {
                                            drafts[n].clear()
                                            selectedSet = null
                                        }, Modifier.weight(1f))
                                    }
                                }
                            }
                            if (expanded) {
                                var noteOpen by rememberSaveable { mutableStateOf(false) }
                                Win95Button(if (exercise.workoutNote.isBlank()) "Комментарий…" else "Комментарий ✓",
                                    { noteOpen = !noteOpen }, Modifier.fillMaxWidth())
                                if (noteOpen) {
                                    Win95Modal("Комментарий", { noteOpen = false }) {
                                        WorkoutNoteEditor(exercise.id, exercise.workoutNote) { id, note ->
                                            onUpdateWorkoutNote(id, note)
                                            noteOpen = false
                                        }
                                        Win95Button("Отмена", { noteOpen = false }, Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        }
                    }
                }
                Win95Button("+ Добавить упражнение", { showExercisePicker = true }, Modifier.fillMaxWidth())
            }
        }
    }
}

private class SetDraft {
    var weight by mutableStateOf<String?>(null)
    var unit by mutableStateOf<WeightUnit?>(null)
    var repetitions by mutableStateOf<String?>(null)
    var mark by mutableStateOf<EffortMark?>(null)

    fun clear() {
        weight = null
        repetitions = null
        mark = null
        unit = null
    }

    fun weightText(target: WeightUnit): String? {
        val text = weight ?: return null
        val from = unit ?: return text
        return if (target == from) text else text.toWeightGrams(from)?.toWeightText(target).orEmpty()
    }

    companion object {
        val saver = listSaver<SetDraft, Any?>(
            save = { listOf(it.weight, it.unit, it.repetitions, it.mark) },
            restore = { values -> SetDraft().apply {
                weight = values[0] as String?
                unit = values[1] as WeightUnit?
                repetitions = values[2] as String?
                mark = values[3] as EffortMark?
            } },
        )
    }
}

private fun setResult(weight: String?, reps: String?, bodyOnly: Boolean): String {
    val count = reps?.ifBlank { null }
    if (bodyOnly) return count?.let { "$it повт." } ?: "—"
    if (weight.isNullOrBlank() && count == null) return "—"
    return "${weight?.ifBlank { null } ?: "—"} × ${count ?: "—"}"
}

@Composable
private fun JournalLine(
    number: String, weight: String?, reps: String, previous: String,
    modifier: Modifier = Modifier, header: Boolean = false, completed: Boolean = false, next: Boolean = false,
) {
    val background = when {
        header -> W.face
        next -> Color(0xFFE4EEFF)
        else -> W.paper
    }
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min).background(background),
        verticalAlignment = Alignment.CenterVertically) {
        @Composable
        fun Cell(text: String, width: Float, color: Color = W.ink, bold: Boolean = false) {
            Box(Modifier.weight(width).fillMaxHeight().heightIn(min = if (header) 30.dp else W.touch)
                .then(if (header) Modifier.bevel() else Modifier.border(0.5.dp, W.light))
                .padding(3.dp), contentAlignment = Alignment.Center) {
                Text(text, style = if (header || bold) W.bold else W.body, color = color, textAlign = TextAlign.Center)
            }
        }
        Cell(number, .75f, if (completed) W.success else if (next) W.title else W.ink, true)
        if (weight != null) Cell(weight, 1f, bold = completed)
        Cell(reps, 1f, bold = completed)
        Cell(previous, 1.5f, if (header) W.ink else Color(0xFF505050))
    }
}

@Composable
private fun SetEditor95(
    set: WorkoutSet,
    draft: SetDraft,
    initial: Long?,
    mode: LoadMode,
    definition: ExerciseDefinition?,
    unit: WeightUnit,
    save: (Long?, Int, EffortMark) -> Unit,
) {
    val bodyOnly = mode == LoadMode.BODYWEIGHT
    val weight = draft.weightText(unit) ?: initial?.toWeightText(unit).orEmpty()
    val grams = if (draft.weight == null) initial else draft.weight?.toWeightGrams(draft.unit ?: unit)
    val reps = draft.repetitions ?: (set.reps ?: set.previousReps)?.toString().orEmpty()
    val effort = draft.mark ?: set.effort
    val count = reps.toIntOrNull() ?: 0
    fun changeWeight(value: String) {
        draft.unit = unit
        draft.weight = value
    }
    val planner = remember { LoadPlanner() }
    val focus = LocalFocusManager.current
    fun step(up: Boolean): (() -> Unit)? {
        val type = definition?.progressionType ?: if (mode == LoadMode.DUMBBELL_PER_HAND)
            LoadProgressionType.DUMBBELL_2_KG else return null
        val next = planner.adjacentLoad(type, grams, up, definition?.availableLoadsGrams.orEmpty(),
            definition?.barWeightGrams) ?: return null
        return {
            changeWeight(next.toWeightText(unit))
        }
    }
    Column(Modifier.fillMaxWidth().background(W.light).bevel(true).padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            Text("Подход №${set.order + 1}", Modifier.weight(1f), color = W.ink, style = W.bold)
            val previous = setResult(set.previousLoadGrams?.toWeightText(unit), set.previousReps?.toString(), bodyOnly)
            Text("Ранее · $previous", color = W.ink, style = W.body)
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!bodyOnly) {
                Win95NumberPicker(mode.loadLabel(unit), weight, { input ->
                    if (input.length <= 9 && input.matches(Regex("[0-9]*[.,]?[0-9]*"))) changeWeight(input)
                }, step(false), step(true), Modifier.widthIn(min = 180.dp).weight(1f))
            }
            Win95NumberPicker("Повторения", reps, { draft.repetitions = it.filter(Char::isDigit).take(4) },
                if (count > 0) ({ draft.repetitions = (count - 1).toString() }) else null,
                if (count < 9999) ({ draft.repetitions = (count + 1).toString() }) else null,
                Modifier.widthIn(min = 152.dp).weight(1f), keyboard = KeyboardType.Number)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Запас", color = W.ink, style = W.body, modifier = Modifier.padding(end = 4.dp))
            listOf("2+" to EffortMark.RIR_2_PLUS, "1" to EffortMark.RIR_1, "Отказ" to EffortMark.FAILURE)
                .forEach { (text, mark) ->
                    Win95Button((if (mark == effort) "● " else "") + text, {
                        draft.mark = if (effort == mark) EffortMark.UNKNOWN else mark
                    }, Modifier.weight(if (mark == EffortMark.FAILURE) 1.5f else 1f))
                }
        }
        val action = if (set.completed) "Обновить" else "Сохранить"
        Win95Button("$action подход №${set.order+1}", {
            focus.clearFocus()
            save(if (bodyOnly) null else grams, count, effort)
        }, Modifier.fillMaxWidth(), enabled = count > 0 && (bodyOnly || grams != null))
    }
}

@Composable
private fun WorkoutNoteEditor(
    exerciseId: String,
    savedNote: String,
    onSave: (String, String) -> Unit,
) {
    var note by rememberSaveable(exerciseId, savedNote) { mutableStateOf(savedNote) }
    Win95Field("Комментарий к тренировке", note, { note = it }, Modifier.fillMaxWidth(), singleLine = false)
    Win95Button("Сохранить комментарий", { onSave(exerciseId, note) }, Modifier.fillMaxWidth(),
        enabled = note.trim() != savedNote)
}

private fun Long.toMeasurementDate(): String =
    SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(this))

private fun LoadMode.loadLabel(unit: WeightUnit): String = when (this) {
    LoadMode.ASSISTANCE -> "Помощь, ${unit.symbol}"
    LoadMode.DUMBBELL_PER_HAND -> "Одна гантель, ${unit.symbol}"
    LoadMode.BODYWEIGHT_ADDED -> "доп. ${unit.symbol}"
    else -> "Вес, ${unit.symbol}"
}

private fun LoadMode.loadHint(): String = when (this) {
    LoadMode.DUMBBELL_PER_HAND -> "Указывается вес одной гантели"
    LoadMode.ASSISTANCE -> "Меньше помощи — выше сложность"
    LoadMode.BODYWEIGHT -> "Нагрузка — собственный вес"
    LoadMode.BODYWEIGHT_ADDED -> "Указывается только дополнительный вес"
    LoadMode.MACHINE -> "Указывается значение тренажёра"
    LoadMode.EXTERNAL_TOTAL -> "Указывается общий внешний вес"
}

