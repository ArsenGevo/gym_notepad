package com.gymnotepad.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import com.gymnotepad.app.ui.components.*
import com.gymnotepad.app.ui.theme.Win95 as W
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymnotepad.app.domain.isWorkoutStale

@Composable
fun GymNotepadApp(viewModel: WorkoutViewModel) {
    var page by rememberSaveable { mutableStateOf(AppRoute.Home.route) }
    // Keep unsaved input and the timer deadline per workout when switching windows.
    val sessions = rememberSaveableStateHolder()
    var savedSession by rememberSaveable { mutableStateOf<String?>(null) }
    fun navigate(route: AppRoute) { page = route.route }
    BackHandler(page != AppRoute.Home.route) { navigate(AppRoute.Home) }
    val activeWorkout = viewModel.activeWorkout.collectAsStateWithLifecycle().value
    val templates = viewModel.templates.collectAsStateWithLifecycle().value
    val exercises = viewModel.exercises.collectAsStateWithLifecycle().value
    val history = viewModel.history.collectAsStateWithLifecycle().value
    val progress = viewModel.progress.collectAsStateWithLifecycle().value
    val recommendations = viewModel.recommendations.collectAsStateWithLifecycle().value
    val bodyWeight = viewModel.bodyWeight.collectAsStateWithLifecycle().value
    val lastCompletedSessionId = viewModel.lastCompletedSessionId.collectAsStateWithLifecycle().value
    val settings = viewModel.settings.collectAsStateWithLifecycle().value
    val backupMessage = viewModel.backupMessage.collectAsStateWithLifecycle().value
    var summaryId by rememberSaveable { mutableStateOf<String?>(null) }
    var dismissedStaleSessionId by rememberSaveable { mutableStateOf<String?>(null) }
    val staleWorkout = activeWorkout?.takeIf {
        isWorkoutStale(it.lastActivityAt, System.currentTimeMillis()) && dismissedStaleSessionId != it.id
    }

    fun openActiveWorkout() {
        navigate(AppRoute.ActiveWorkout)
    }

    fun showSummary(sessionId: String, atLastSet: Boolean) {
        viewModel.completeWorkout(sessionId, atLastSet) {
            summaryId = sessionId
            navigate(AppRoute.WorkoutSummary)
        }
    }

    staleWorkout?.let { workout ->
        StaleWorkoutDialog(workout.id,
            dismiss = { dismissedStaleSessionId = workout.id },
            resume = { dismissedStaleSessionId = workout.id; openActiveWorkout() },
            finish = { showSummary(workout.id, it) },
            cancel = { viewModel.cancelWorkout(workout.id) { navigate(AppRoute.Home) } },
        )
    }

    LaunchedEffect(activeWorkout?.id) {
        activeWorkout?.id?.let { id ->
            savedSession?.takeIf { it != id }?.let { sessions.removeState(it) }
            savedSession = id
        }
    }

    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
        Box(Modifier.weight(1f)) {
            when (page) {
                AppRoute.Home.route -> Desktop95(activeWorkout, history.firstOrNull(), settings.wallpaper, ::navigate)
                AppRoute.Weight.route -> WeightScreen(
                    bodyWeight = bodyWeight,
                    onSaveBodyWeight = viewModel::saveBodyWeight,
                    onDeleteBodyWeight = viewModel::deleteBodyWeight,
                    weightUnit = settings.weightUnit,
                )
                AppRoute.StartWorkout.route -> StartWorkoutScreen(
                    templates = templates,
                    onBack = { navigate(AppRoute.Home) },
                    onStartTemplate = { viewModel.startTemplate(it, ::openActiveWorkout) },
                    onStartPrevious = { viewModel.startPrevious(::openActiveWorkout) },
                    onStartEmpty = { viewModel.startEmpty(::openActiveWorkout) },
                )
                AppRoute.ActiveWorkout.route -> if (activeWorkout == null) {
                    Desktop95(null, history.firstOrNull(), settings.wallpaper, ::navigate)
                } else {
                    val workout = activeWorkout
                    sessions.SaveableStateProvider(workout.id) {
                        ActiveWorkoutScreen(
                            workout = workout,
                            exercises = exercises,
                            weightUnit = settings.weightUnit,
                            defaultRestSeconds = settings.restSeconds,
                            defaultAutoStartRestTimer = settings.autoStartRestTimer,
                            onSaveSet = viewModel::saveSet,
                            onAddExercise = viewModel::addExerciseToActiveWorkout,
                            onReplaceExercise = viewModel::replaceActiveExercise,
                            onRemoveExercise = viewModel::removeExerciseFromActiveWorkout,
                            onMoveExercise = viewModel::moveActiveExercise,
                            onAddSet = viewModel::addSetToActiveExercise,
                            onRemoveLastSet = viewModel::removeLastSetFromActiveExercise,
                            onUpdateWorkoutNote = viewModel::updateWorkoutNote,
                            onFinish = { showSummary(it, false) },
                        )
                    }
                }
                AppRoute.WorkoutSummary.route -> {
                    val summaryWorkout = history.firstOrNull { it.id == (summaryId ?: lastCompletedSessionId) }
                    WorkoutSummaryScreen(
                        workout = summaryWorkout,
                        recommendations = if (summaryWorkout != null && history.firstOrNull()?.id == summaryWorkout.id) recommendations else emptyList(),
                        weightUnit = settings.weightUnit,
                        onDone = { navigate(AppRoute.Home) },
                    )
                }
                AppRoute.History.route -> HistoryScreen(
                    history = history,
                    progress = progress,
                    bodyWeight = bodyWeight,
                    weightUnit = settings.weightUnit,
                )
                AppRoute.Catalog.route -> CatalogScreen(
                    exercises, viewModel::createExercise, viewModel::editExercise, viewModel::setArchived,
                )
                AppRoute.Templates.route -> TemplatesScreen(
                    templates = templates,
                    exercises = exercises,
                    onCreateTemplate = viewModel::createTemplate,
                    onRestore = { viewModel.setArchived(it, false) },
                    onReplace = viewModel::replaceTemplateExercise,
                    onCatalog = { navigate(AppRoute.Catalog) },
                    onAddExercise = viewModel::addExerciseToTemplate,
                    onUpdatePrescription = viewModel::updateTemplateExercise,
                )
                AppRoute.Settings.route -> SettingsScreen(
                    settings = settings,
                    onWeightUnitChange = viewModel::setWeightUnit,
                    onWallpaperChange = viewModel::setWallpaper,
                    onRestSecondsChange = viewModel::setRestSeconds,
                    onAutoStartChange = viewModel::setAutoStartRestTimer,
                    backupMessage = backupMessage,
                    onExportBackup = viewModel::exportBackup,
                    onImportBackup = viewModel::importBackup,
                    onMessageShown = viewModel::clearBackupMessage,
                )
            }
        }
        Taskbar95(page, activeWorkout, ::navigate)
    }
}


@Composable
internal fun StaleWorkoutDialog(
    sessionId: String, dismiss: () -> Unit, resume: () -> Unit, finish: (Boolean) -> Unit, cancel: () -> Unit,
) {
    var deleting by rememberSaveable(sessionId) { mutableStateOf(false) }
    if (deleting) {
        Win95Dialog("Отменить тренировку?", "Тренировка и все её подходы будут удалены.",
            "Удалить тренировку", cancel, { deleting = false }, cancelLabel = "Назад")
    } else {
        Win95Modal("Тренировка ещё активна", dismiss) {
            Text("Последняя активность была более 6 часов назад.", style = W.body, color = W.ink)
            Win95Button("Продолжить тренировку", resume, Modifier.fillMaxWidth())
            Win95Button("Завершить после последнего подхода", { finish(true) }, Modifier.fillMaxWidth())
            Win95Button("Завершить сейчас", { finish(false) }, Modifier.fillMaxWidth())
            Win95Button("Отменить тренировку…", { deleting = true }, Modifier.fillMaxWidth())
            Win95Button("Напомнить позже", dismiss, Modifier.fillMaxWidth())
        }
    }
}
