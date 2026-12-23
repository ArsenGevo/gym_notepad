package com.gymnotepad.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.gymnotepad.app.domain.isWorkoutStale

@Composable
fun GymNotepadApp(viewModel: WorkoutViewModel) {
    val navController = rememberNavController()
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
    var dismissedStaleSessionId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmCancellation by rememberSaveable { mutableStateOf(false) }
    val staleWorkout = activeWorkout?.takeIf {
        isWorkoutStale(it.lastActivityAt, System.currentTimeMillis()) && dismissedStaleSessionId != it.id
    }

    fun openActiveWorkout() {
        navController.navigate(AppRoute.ActiveWorkout.route) { launchSingleTop = true }
    }

    fun showSummary(sessionId: String, atLastSet: Boolean) {
        viewModel.completeWorkout(sessionId, atLastSet) {
            navController.navigate(AppRoute.WorkoutSummary.route) {
                popUpTo(AppRoute.ActiveWorkout.route) { inclusive = true }
            }
        }
    }

    if (staleWorkout != null && !confirmCancellation) {
        AlertDialog(
            onDismissRequest = { dismissedStaleSessionId = staleWorkout.id },
            title = { Text("Тренировка ещё активна") },
            text = {
                Column {
                    Text("Последняя активность была более 6 часов назад. Выберите, что сделать с тренировкой.")
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            dismissedStaleSessionId = staleWorkout.id
                            openActiveWorkout()
                        },
                    ) { Text("Продолжить тренировку") }
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showSummary(staleWorkout.id, true) },
                    ) { Text("Завершить после последнего подхода") }
                    TextButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showSummary(staleWorkout.id, false) },
                    ) { Text("Завершить сейчас") }
                    TextButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { confirmCancellation = true },
                    ) { Text("Отменить тренировку") }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { dismissedStaleSessionId = staleWorkout.id }) { Text("Напомнить позже") }
            },
        )
    }

    if (confirmCancellation && activeWorkout != null) {
        AlertDialog(
            onDismissRequest = { confirmCancellation = false },
            title = { Text("Отменить тренировку?") },
            text = { Text("Тренировка и записанные в ней подходы будут удалены.") },
            confirmButton = {
                Button(onClick = {
                    viewModel.cancelWorkout(activeWorkout.id) {
                        confirmCancellation = false
                        navController.navigate(AppRoute.Home.route) {
                            popUpTo(AppRoute.Home.route) { inclusive = true }
                        }
                    }
                }) { Text("Удалить тренировку") }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirmCancellation = false }) { Text("Назад") }
            },
        )
    }

    NavHost(
        navController = navController,
        startDestination = AppRoute.Home.route,
    ) {
        composable(AppRoute.Home.route) {
            HomeScreen(
                activeWorkout = activeWorkout,
                lastWorkout = history.firstOrNull(),
                bodyWeight = bodyWeight,
                onSaveBodyWeight = viewModel::saveBodyWeight,
                onDeleteBodyWeight = viewModel::deleteBodyWeight,
                weightUnit = settings.weightUnit,
                onStartWorkout = { navController.navigate(AppRoute.StartWorkout.route) },
                onContinueWorkout = ::openActiveWorkout,
                onNavigate = { route -> navController.navigate(route.route) },
            )
        }
        composable(AppRoute.StartWorkout.route) {
            StartWorkoutScreen(
                templates = templates,
                onBack = { navController.popBackStack() },
                onStartTemplate = { templateId ->
                    viewModel.startTemplate(templateId) { navController.navigate(AppRoute.ActiveWorkout.route) }
                },
                onStartPrevious = {
                    viewModel.startPrevious { navController.navigate(AppRoute.ActiveWorkout.route) }
                },
                onStartEmpty = {
                    viewModel.startEmpty { navController.navigate(AppRoute.ActiveWorkout.route) }
                },
            )
        }
        composable(AppRoute.ActiveWorkout.route) {
            ActiveWorkoutScreen(
                workout = activeWorkout,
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
                onFinish = { sessionId ->
                    viewModel.completeWorkout(sessionId) {
                        navController.navigate(AppRoute.WorkoutSummary.route) {
                            popUpTo(AppRoute.ActiveWorkout.route) { inclusive = true }
                        }
                    }
                },
            )
        }
        composable(AppRoute.WorkoutSummary.route) {
            val summaryWorkout = history.firstOrNull { it.id == lastCompletedSessionId }
            WorkoutSummaryScreen(
                workout = summaryWorkout,
                recommendations = if (history.firstOrNull()?.id == lastCompletedSessionId) recommendations else emptyList(),
                weightUnit = settings.weightUnit,
                onDone = {
                    navController.navigate(AppRoute.Home.route) {
                        popUpTo(AppRoute.Home.route) { inclusive = true }
                    }
                },
            )
        }
        composable(AppRoute.History.route) {
            HistoryScreen(
                activeWorkout = activeWorkout,
                history = history,
                progress = progress,
                bodyWeight = bodyWeight,
                weightUnit = settings.weightUnit,
                onNavigate = { navController.navigate(it.route) },
                onContinueWorkout = ::openActiveWorkout,
            )
        }
        composable(AppRoute.Templates.route) {
            TemplatesScreen(
                activeWorkout = activeWorkout,
                templates = templates,
                exercises = exercises,
                onCreateTemplate = viewModel::createTemplate,
                onCreateExercise = viewModel::createExercise,
                onUpdateLoadConfiguration = viewModel::updateExerciseLoadConfiguration,
                onUpdateExerciseNotes = viewModel::updateExerciseNotes,
                onAddExercise = viewModel::addExerciseToTemplate,
                onUpdatePrescription = viewModel::updateTemplateExercise,
                onNavigate = { navController.navigate(it.route) },
                onContinueWorkout = ::openActiveWorkout,
            )
        }
        composable(AppRoute.Settings.route) {
            SettingsScreen(
                activeWorkout = activeWorkout,
                settings = settings,
                onWeightUnitChange = viewModel::setWeightUnit,
                onRestSecondsChange = viewModel::setRestSeconds,
                onAutoStartChange = viewModel::setAutoStartRestTimer,
                backupMessage = backupMessage,
                onExportBackup = viewModel::exportBackup,
                onImportBackup = viewModel::importBackup,
                onMessageShown = viewModel::clearBackupMessage,
                onNavigate = { navController.navigate(it.route) },
                onContinueWorkout = ::openActiveWorkout,
            )
        }
    }
}

