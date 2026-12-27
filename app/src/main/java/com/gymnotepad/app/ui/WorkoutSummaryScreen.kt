package com.gymnotepad.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.gymnotepad.app.ui.components.*
import com.gymnotepad.app.ui.theme.Win95 as W
import com.gymnotepad.app.data.CompletedWorkout
import com.gymnotepad.app.data.ExerciseRecommendation
import com.gymnotepad.app.data.WeightUnit
import com.gymnotepad.app.domain.formatWeight
import com.gymnotepad.app.domain.RecommendationAction
import com.gymnotepad.app.domain.WorkoutOutcome

@Composable
fun WorkoutSummaryScreen(
    workout: CompletedWorkout?,
    recommendations: List<ExerciseRecommendation>,
    weightUnit: WeightUnit,
    onDone: () -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize().background(W.desktop).statusBarsPadding(),
        contentPadding = PaddingValues(W.gap),
        verticalArrangement = Arrangement.spacedBy(W.gap),
    ) {
        item {
            Win95Window("Итоги тренировки") {
                if (workout == null) Text("Сохраняем результаты…", color = W.ink, style = W.body)
                else {
                    Text(workout.name, style = W.heading, color = W.title)
                    WorkoutTotals(workout)
                    workout.exercises.filter { it.workoutNote.isNotBlank() }.forEach {
                        WorkoutComment("${it.name} · ${it.workoutNote}")
                    }
                }
            }
        }
        if (workout != null) {
            item {
                Text("На следующую тренировку", Modifier.padding(W.gap), color = W.paper, style = W.heading)
                if (recommendations.isEmpty()) Text("Недостаточно данных для рекомендаций",
                    Modifier.padding(W.gap), color = W.paper, style = W.body)
            }
            items(recommendations) { RecommendationCard(it, weightUnit) }
        }
        item { Win95Button("На рабочий стол", onDone, Modifier.fillMaxWidth()) }
    }
}

@Composable
internal fun WorkoutTotals(workout: CompletedWorkout) {
    val total = workout.exercises.sumOf { it.sets.size }
    val done = workout.exercises.sumOf { exercise -> exercise.sets.count { it.completed } }
    Text("${formatDuration(workout.completedAt - workout.startedAt)} · Упражнений ${workout.exercises.size}",
        color = W.ink, style = W.bold)
    Text("Подходы · $done из $total", color = W.ink, style = W.body)
    if (total > 0) Win95ProgressBar(done, total)
}

@Composable
private fun RecommendationCard(item: ExerciseRecommendation, weightUnit: WeightUnit) {
    val recommendation = item.recommendation
    Win95Window(item.exerciseName) {
        Text(recommendation.action.displayName(), style = W.bold, color = W.title)
        Text("Результат · ${recommendation.outcome.displayName()}", style = W.body, color = W.ink)
        Text(recommendation.reason, style = W.body, color = W.ink)
        if (recommendation.action == RecommendationAction.INCREASE_LOAD) {
            recommendation.suggestedLoadGrams?.let {
                Text("Следующая нагрузка · ${it.formatWeight(weightUnit)}", style = W.bold, color = W.ink)
            }
            if (item.platesPerSideGrams.isNotEmpty()) {
                val plates = item.platesPerSideGrams.groupingBy { it }.eachCount().entries.joinToString(" + ") {
                    (plate, count) -> "$count × ${plate.formatWeight(WeightUnit.KILOGRAMS)}"
                }
                Text("Блины на одну сторону · $plates", style = W.body, color = W.ink)
            }
        }
        if (recommendation.successStreak > 0) {
            Text("Успешных тренировок подряд · ${recommendation.successStreak}", style = W.body, color = W.ink)
        }
    }
}

private fun RecommendationAction.displayName(): String = when (this) {
    RecommendationAction.INCREASE_LOAD -> "Увеличить нагрузку"
    RecommendationAction.KEEP_LOAD_ADD_REPS -> "Сохранить вес и добавить повторения"
    RecommendationAction.KEEP_LOAD_REPEAT -> "Повторить текущую нагрузку"
    RecommendationAction.CONSIDER_REDUCTION -> "Рассмотреть снижение нагрузки"
    RecommendationAction.MANUAL_REVIEW -> "Выбрать следующий доступный вес"
    RecommendationAction.NONE -> "Продолжить собирать данные"
}

private fun WorkoutOutcome.displayName(): String = when (this) {
    WorkoutOutcome.SUCCESS -> "цель выполнена"
    WorkoutOutcome.BORDERLINE -> "цель выполнена на пределе"
    WorkoutOutcome.PROGRESSING -> "есть прогресс"
    WorkoutOutcome.MISSED -> "цель не достигнута"
    WorkoutOutcome.BLOCKED -> "нужна ручная проверка"
    WorkoutOutcome.INSUFFICIENT_DATA -> "недостаточно данных"
}

private fun formatDuration(milliseconds: Long): String {
    val totalMinutes = (milliseconds.coerceAtLeast(0) / 60_000)
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) "$hours ч $minutes мин" else "$minutes мин"
}

