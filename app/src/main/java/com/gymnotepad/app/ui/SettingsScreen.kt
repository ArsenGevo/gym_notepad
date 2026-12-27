package com.gymnotepad.app.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import com.gymnotepad.app.data.UserSettings
import com.gymnotepad.app.data.WeightUnit
import com.gymnotepad.app.data.Wallpaper
import com.gymnotepad.app.domain.adjustRestDuration
import com.gymnotepad.app.domain.formatRestDuration
import com.gymnotepad.app.ui.components.*
import com.gymnotepad.app.ui.theme.Win95 as W
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    settings: UserSettings,
    onWeightUnitChange: (WeightUnit) -> Unit,
    onWallpaperChange: (Wallpaper) -> Unit,
    onRestSecondsChange: (Int) -> Unit,
    onAutoStartChange: (Boolean) -> Unit,
    backupMessage: String?,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onMessageShown: () -> Unit,
) {
    var pending by rememberSaveable { mutableStateOf<Uri?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        it?.let(onExportBackup)
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pending = it }
    pending?.let { uri ->
        val resolver = LocalContext.current.contentResolver
        val name by produceState(uri.lastPathSegment ?: "JSON", uri) {
            val displayName = withContext(Dispatchers.IO) {
                runCatching {
                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                        if (it.moveToFirst()) it.getString(0) else null
                    }
                }.getOrNull()
            }
            if (!displayName.isNullOrBlank()) value = displayName
        }
        RestoreDialog(name, { pending = null; onImportBackup(uri) }, { pending = null })
    }
    backupMessage?.let {
        Win95Dialog("Резервная копия", it, "Готово", onMessageShown, onMessageShown, cancelLabel = null)
    }
    CatalogWindow("Настройки") {
        Win95Window("Единицы веса") {
            Column(Modifier.selectableGroup()) {
                WeightUnit.entries.forEach { unit ->
                    val selected = settings.weightUnit == unit
                    Row(Modifier.fillMaxWidth().heightIn(min = W.touch)
                        .selectable(selected, role = Role.RadioButton) { onWeightUnitChange(unit) }
                        .background(if (selected) W.title else W.paper).padding(W.gap),
                        verticalAlignment = Alignment.CenterVertically) {
                        val color = if (selected) W.paper else W.ink
                        Text(if (unit == WeightUnit.KILOGRAMS) "Килограммы (кг)" else "Фунты (lb)",
                            Modifier.weight(1f), color = color, style = W.bold)
                        if (selected) Text("✓", color = color, style = W.bold)
                    }
                }
            }
            Text("Записанные значения сохраняются в граммах.", color = W.ink, style = W.body)
        }
        Win95Window("Таймер отдыха") {
            Text("По умолчанию · ${formatRestDuration(settings.restSeconds)}", color = W.title, style = W.heading)
            Row(horizontalArrangement = Arrangement.spacedBy(W.gap)) {
                listOf(-30, 30).forEach { delta ->
                    val next = adjustRestDuration(settings.restSeconds, delta)
                    Win95Button(if (delta > 0) "+30 с" else "−30 с", { onRestSecondsChange(next) },
                        Modifier.weight(1f), enabled = next != settings.restSeconds)
                }
            }
            Win95CheckBox("Автостарт после подхода", settings.autoStartRestTimer, onAutoStartChange)
        }
        Win95Window("Резервная копия") {
            Text("В JSON входят тренировки, шаблоны, каталог, измерения веса и настройки.",
                color = W.ink, style = W.body)
            Win95Button("Экспортировать…", { export.launch("gym-notepad-backup.json") }, Modifier.fillMaxWidth())
            Win95Button("Восстановить из файла…", { restore.launch(arrayOf("application/json")) }, Modifier.fillMaxWidth())
        }
        WallpaperPicker(settings.wallpaper, onWallpaperChange)
    }
}

@Composable
internal fun RestoreDialog(name: String, confirm: () -> Unit, dismiss: () -> Unit) {
    Win95Dialog("Восстановить данные?",
        "Файл «$name» заменит все тренировки, включая активную, шаблоны, каталог, измерения веса и настройки. Это действие нельзя отменить.",
        "Заменить данные", confirm, dismiss)
}
