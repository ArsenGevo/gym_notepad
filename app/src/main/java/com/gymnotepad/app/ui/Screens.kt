package com.gymnotepad.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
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
    CatalogWindow("Начать тренировку") {
        Win95Button("Назад", onBack, Modifier.fillMaxWidth())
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

    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSet by rememberSaveable { mutableStateOf<String?>(null) }
    var listOpen by rememberSaveable { mutableStateOf(false) }
    var tools by rememberSaveable { mutableStateOf(false) }
    var removingSet by rememberSaveable { mutableStateOf<String?>(null) }
    removingSet?.let { id ->
        Win95Dialog("Удалить последний подход?", "Последний подход и его данные будут удалены.", "Удалить", {
            onRemoveLastSet(id)
            removingSet = null
        }, { removingSet = null })
    }
    var timer by rememberSaveable { mutableStateOf(false) }
    val drafts = rememberSaveableStateHolder()
    val exercise = workout.exercises.find { it.id == selectedId }
        ?: workout.exercises.firstOrNull { e -> e.sets.any { !it.completed } }
        ?: workout.exercises.firstOrNull()
    val index = workout.exercises.indexOf(exercise)
    val haptic = LocalHapticFeedback.current
    val all = workout.exercises.flatMap { it.sets }
    val set = exercise?.sets?.let { rows ->
        rows.find { it.id == selectedSet } ?: rows.find { !it.completed } ?: rows.lastOrNull()
    }
    if (listOpen) {
        Dialog(onDismissRequest = { listOpen = false }) {
            Win95Window("Упражнения", Modifier.verticalScroll(rememberScrollState())) {
                workout.exercises.forEachIndexed { i, item ->
                    Win95Button("${i+1}. ${item.name} · ${item.sets.count { it.completed }}/${item.sets.size}", {
                        selectedId = item.id
                        selectedSet = null
                        listOpen = false
                    }, Modifier.fillMaxWidth())
                }
                Win95Button("+ Упражнение", {
                    listOpen = false
                    showExercisePicker = true
                }, Modifier.fillMaxWidth())
            }
        }
    }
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
    BoxWithConstraints(Modifier.fillMaxSize().background(W.face).statusBarsPadding().padding(5.dp)) {
        val editorLimit = (maxHeight * 0.60f).coerceAtMost(320.dp)
        Column(Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth().background(W.title).padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(workout.name, Modifier.weight(1f).padding(4.dp), color = W.paper, style = W.heading,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Win95Button("Завершить", {
                    if (workout.exercises.isEmpty() || incompleteSetCount > 0) showFinishWarning = true
                    else onFinish(workout.id)
                })
            }
            Row {
                Win95Button("Упражнения", { listOpen = true }, Modifier.weight(1f))
                Win95Button("Отдых " + formatRestDuration(restSecondsRemaining), { timer = true }, Modifier.weight(1f))
            }
            if (restTimerRunning) Win95ProgressBar(restSecondsRemaining, restDurationSeconds)
            if (exercise == null) {
                Win95Button("+ Добавить упражнение", { showExercisePicker = true }, Modifier.fillMaxWidth())
                return@Column
            }
            key(exercise.id, exercise.definitionId) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${index+1}. ${exercise.name}", Modifier.weight(1f), style = W.heading, color = W.ink)
                        Win95Button("…", { tools = !tools }, description = "Управление упражнением")
                    }
                    if (tools) {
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
                        Win95Button("+ Упражнение", { showExercisePicker = true }, Modifier.fillMaxWidth())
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
                    val bodyOnly = exercise.loadMode == LoadMode.BODYWEIGHT
                    Win95Table(
                        listOf("№", "Ранее") + (if (bodyOnly) emptyList() else listOf(weightUnit.symbol)) + "Повт.",
                        exercise.sets.map { row ->
                            val previous = listOfNotNull(row.previousLoadGrams?.toWeightText(weightUnit),
                                row.previousReps?.toString()).joinToString(" × ").ifEmpty { "—" }
                            listOf("${row.order+1}" + if (row.completed) " ✓" else "", previous) +
                                (if (bodyOnly) emptyList() else listOf(row.loadGrams?.toWeightText(weightUnit) ?: "—")) +
                                (row.reps?.toString() ?: "—")
                        }, exercise.sets.indexOf(set),
                    ) { selectedSet = exercise.sets[it].id }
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
            if (set != null) {
                drafts.SaveableStateProvider("${set.id}:${exercise.definitionId}") {
                    SetEditor95(set, exercise.loadMode, exercises.find { it.id == exercise.definitionId }, weightUnit, editorLimit) { load, reps, effort ->
                        onSaveSet(set.id, load, reps, effort)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (!set.completed) {
                            if (restTimerAutoStart) startRestTimer(restDurationSeconds)
                            val next = all.drop(all.indexOf(set)+1).firstOrNull { !it.completed }
                                ?: all.firstOrNull { !it.completed && it.id != set.id }
                            selectedId = workout.exercises.find { it.sets.any { row -> row.id == next?.id } }?.id ?: exercise.id
                            selectedSet = next?.id ?: set.id
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetEditor95(
    set: WorkoutSet,
    mode: LoadMode,
    definition: ExerciseDefinition?,
    unit: WeightUnit,
    editorLimit: Dp,
    save: (Long?, Int, EffortMark) -> Unit,
) {
    var grams by rememberSaveable { mutableStateOf(set.loadGrams) }
    var weight by rememberSaveable(unit) { mutableStateOf(grams?.toWeightText(unit).orEmpty()) }
    var enteredUnit by rememberSaveable { mutableStateOf(unit) }
    LaunchedEffect(unit) {
        if (enteredUnit != unit) {
            weight = grams?.toWeightText(unit).orEmpty()
            enteredUnit = unit
        }
    }
    var reps by rememberSaveable { mutableStateOf(set.reps?.toString().orEmpty()) }
    var effort by rememberSaveable { mutableStateOf(set.effort) }
    val count = reps.toIntOrNull() ?: 0
    val bodyOnly = mode == LoadMode.BODYWEIGHT
    val planner = remember { LoadPlanner() }
    val focus = LocalFocusManager.current
    fun step(up: Boolean): (() -> Unit)? {
        val type = definition?.progressionType ?: if (mode == LoadMode.DUMBBELL_PER_HAND)
            LoadProgressionType.DUMBBELL_2_KG else return null
        val next = planner.adjacentLoad(type, grams, up, definition?.availableLoadsGrams.orEmpty(),
            definition?.barWeightGrams) ?: return null
        return {
            grams = next
            weight = next.toWeightText(unit)
        }
    }
    Column(Modifier.fillMaxWidth().heightIn(max = editorLimit).verticalScroll(rememberScrollState()).padding(3.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!bodyOnly) {
            Win95NumberPicker("Вес · ${mode.loadLabel(unit)}", weight, { input ->
                if (input.length <= 9 && input.matches(Regex("[0-9]*[.,]?[0-9]*"))) {
                    weight = input
                    grams = input.toWeightGrams(unit)
                }
            }, step(false), step(true))
        }
        Win95NumberPicker("Повторения", reps, { reps = it.filter(Char::isDigit).take(4) },
            if (count > 0) ({ reps = (count - 1).toString() }) else null,
            if (count < 9999) ({ reps = (count + 1).toString() }) else null,
            keyboard = KeyboardType.Number)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Запас", color = W.ink, style = W.body, modifier = Modifier.padding(end = 4.dp))
            listOf("2+" to EffortMark.RIR_2_PLUS, "1" to EffortMark.RIR_1, "Отказ" to EffortMark.FAILURE)
                .forEach { (text, mark) ->
                    Win95Button((if (mark == effort) "● " else "") + text, {
                        effort = if (effort == mark) EffortMark.UNKNOWN else mark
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
    LoadMode.ASSISTANCE -> "помощь, ${unit.symbol}"
    LoadMode.BODYWEIGHT_ADDED -> "доп. ${unit.symbol}"
    else -> unit.symbol
}

private fun LoadMode.loadHint(): String = when (this) {
    LoadMode.DUMBBELL_PER_HAND -> "Указывается вес одной гантели"
    LoadMode.ASSISTANCE -> "Меньше помощи — выше сложность"
    LoadMode.BODYWEIGHT -> "Нагрузка — собственный вес"
    LoadMode.BODYWEIGHT_ADDED -> "Указывается только дополнительный вес"
    LoadMode.MACHINE -> "Указывается значение тренажёра"
    LoadMode.EXTERNAL_TOTAL -> "Указывается общий внешний вес"
}

