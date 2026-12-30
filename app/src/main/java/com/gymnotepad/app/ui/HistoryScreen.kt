package com.gymnotepad.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gymnotepad.app.data.*
import com.gymnotepad.app.domain.EffortMark
import com.gymnotepad.app.domain.LoadMode
import com.gymnotepad.app.domain.formatWeight
import com.gymnotepad.app.ui.components.*
import com.gymnotepad.app.ui.theme.Win95 as W
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    history: List<CompletedWorkout>,
    progress: List<ExerciseProgress>,
    bodyWeight: List<BodyWeightMeasurement>,
    weightUnit: WeightUnit,
) {
    var charts by rememberSaveable { mutableStateOf(false) }
    BackHandler(charts) { charts = false }
    Column(Modifier.fillMaxSize().background(W.desktop).statusBarsPadding().padding(W.gap),
        verticalArrangement = Arrangement.spacedBy(W.gap)) {
        Win95Window(if (charts) "Прогресс" else "История") {
            Win95Button(if (charts) "← История тренировок" else "Графики прогресса",
                { charts = !charts }, Modifier.fillMaxWidth())
        }
        key(charts) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(W.gap)) {
                if (charts) {
                    if (bodyWeight.isNotEmpty()) item {
                        Win95Window("Вес тела") { WeightTrend(bodyWeight, weightUnit) }
                    }
                    if (progress.isEmpty()) item { EmptyHistory() }
                    items(progress, key = { it.exerciseKey }) { ProgressWindow(it, weightUnit) }
                } else {
                    if (history.isEmpty()) item { EmptyHistory() }
                    items(history, key = { it.id }) { workout ->
                        Win95Window("${workout.completedAt.formatDate()} · ${workout.name}") {
                            WorkoutTotals(workout)
                            workout.exercises.forEach { exercise ->
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ExerciseIcon(exercise.name, exercise.loadMode, 24.dp)
                                    Text(exercise.name, Modifier.weight(1f), style = W.bold, color = W.ink)
                                }
                                val sets = exercise.sets.filter { it.completed }
                                if (sets.isEmpty()) Text("Нет завершённых подходов", style = W.body, color = W.ink)
                                else Win95Table(listOf("№", "Нагрузка", "Повт.", "RIR"), sets.map { set ->
                                    listOf((set.order + 1).toString(), set.loadGrams.formatLoad(exercise.loadMode, weightUnit),
                                        set.reps?.toString() ?: "—", when (set.effort) {
                                            EffortMark.UNKNOWN -> "—"
                                            EffortMark.RIR_2_PLUS -> "2+"
                                            EffortMark.RIR_1 -> "1"
                                            EffortMark.FAILURE -> "Отказ"
                                        })
                                })
                                if (exercise.workoutNote.isNotBlank()) WorkoutComment(exercise.workoutNote)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyHistory() {
    Win95Window("Нет результатов") {
        Text("Завершите первую тренировку, чтобы увидеть результаты.", style = W.body, color = W.ink)
    }
}

@Composable
internal fun WorkoutComment(note: String) {
    Text(note, Modifier.fillMaxWidth().background(W.note).padding(W.gap), color = W.ink, style = W.body)
}

@Composable
internal fun WeightTrend(measurements: List<BodyWeightMeasurement>, unit: WeightUnit) {
    val latest = measurements.firstOrNull() ?: return
    Text(latest.weightGrams.formatWeight(unit), style = W.heading, color = W.title)
    measurements.getOrNull(1)?.let {
        val delta = latest.weightGrams - it.weightGrams
        val change = if (delta > 0) "+" else ""
        Text("К предыдущему измерению  $change${delta.formatWeight(unit)}", style = W.body, color = W.ink)
    }
    TrendChart(measurements.take(12).asReversed().map { it.measuredAt to it.weightGrams }) { it.formatWeight(unit) }
}

@Composable
private fun ProgressWindow(progress: ExerciseProgress, unit: WeightUnit) = with(progress) {
    var reps by rememberSaveable(exerciseKey) { mutableStateOf(false) }
    val hasLoad = trend.any { it.loadGrams != null }
    val load = currentLoadGrams.formatLoad(loadMode, unit)
    Win95Window(exerciseName) {
        Text("Рабочая нагрузка · $load", style = W.bold, color = W.ink)
        difficultyChangeGrams?.let { delta ->
            Text(when {
                delta > 0 -> "Сложность выросла на ${delta.formatWeight(unit)}"
                delta < 0 -> "Сложность снизилась на ${(-delta).formatWeight(unit)}"
                else -> "Нагрузка без изменений"
            }, style = W.body, color = W.ink)
        }
        val comparison = previousRepsAtSameLoad?.let {
            val delta = currentRepsAtLoad - it
            "$it → $currentRepsAtLoad (${if (delta > 0) "+" else ""}$delta)"
        } ?: currentRepsAtLoad.toString()
        Text("Повторения при той же нагрузке · $comparison", style = W.body, color = W.ink)
        if (hasLoad) Win95Button(if (reps) "Показать нагрузку" else "Показать повторения",
            { reps = !reps }, Modifier.fillMaxWidth())
        if (reps || !hasLoad) {
            Text("Сумма повторений · $load", style = W.bold, color = W.title)
            TrendChart(repetitionsAtCurrentLoad().map { it.completedAt to it.repsAtLoad.toLong() }) { "$it повт." }
        } else {
            Text(if (loadMode == LoadMode.ASSISTANCE) "Помощь · меньше означает прогресс" else "Рабочий вес",
                style = W.bold, color = W.title)
            TrendChart(trend.mapNotNull { p -> p.loadGrams?.let { p.completedAt to it } }.takeLast(8)) {
                it.formatWeight(unit)
            }
        }
    }
}

@Composable
private fun TrendChart(points: List<Pair<Long, Long>>, format: (Long) -> String) {
    if (points.isEmpty()) return
    val low = points.minOf { it.second }
    val high = points.maxOf { it.second }
    val description = points.joinToString { (date, value) -> "${date.formatDate()} · ${format(value)}" }
    Column(Modifier.fillMaxWidth().background(W.paper).bevel(true).padding(W.gap)) {
        Text(format(high), style = W.bold, color = W.title)
        Canvas(Modifier.fillMaxWidth().height(100.dp).semantics { contentDescription = description }) {
            val pad = 6.dp.toPx()
            val height = size.height - 2 * pad
            repeat(5) {
                val y = pad + height * it / 4
                drawLine(W.face, Offset(pad, y), Offset(size.width - pad, y))
            }
            val positions = points.mapIndexed { i, (_, value) ->
                val x = if (points.size == 1) size.width / 2 else pad + (size.width - 2 * pad) * i / points.lastIndex
                val y = if (high == low) size.height / 2 else pad + height * (high - value) / (high - low)
                Offset(x, y)
            }
            positions.zipWithNext { a, b -> drawLine(W.title, a, b, 2.dp.toPx()) }
            positions.forEach { drawCircle(W.desktop, 4.dp.toPx(), it) }
        }
        if (high != low) Text(format(low), style = W.body, color = W.ink)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(points.first().first.formatDate(), style = W.body, color = W.ink)
            if (points.size > 1) Text(points.last().first.formatDate(), style = W.body, color = W.ink)
        }
    }
}

private fun Long?.formatLoad(mode: LoadMode, unit: WeightUnit): String = when {
    mode == LoadMode.BODYWEIGHT -> "Вес тела"
    this == null -> "—"
    mode == LoadMode.ASSISTANCE -> "${formatWeight(unit)} помощи"
    mode == LoadMode.DUMBBELL_PER_HAND -> "${formatWeight(unit)} на руку"
    mode == LoadMode.BODYWEIGHT_ADDED -> "+${formatWeight(unit)}"
    else -> formatWeight(unit)
}

private fun Long.formatDate(): String = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(this))
