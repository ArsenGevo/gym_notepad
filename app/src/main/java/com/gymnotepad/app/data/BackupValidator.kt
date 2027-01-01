package com.gymnotepad.app.data

import com.gymnotepad.app.domain.EffortMark
import com.gymnotepad.app.domain.LoadMode
import com.gymnotepad.app.domain.LoadProgressionType

private val BACKUP_COLUMN_NAME = Regex("[A-Za-z][A-Za-z0-9]*")
private const val SESSION_STATUS_COMPLETED = "COMPLETED"
private val SESSION_STATUSES = setOf("ACTIVE", SESSION_STATUS_COMPLETED)

internal fun validateBackupRows(tables: Map<String, List<Map<String, Any?>>>) {
    tables.forEach { (table, rows) -> rows.forEachIndexed { index, row -> validateRow(table, index, row) } }
}

private fun validateRow(table: String, index: Int, row: Map<String, Any?>) {
    val place = "в строке $index таблицы $table"
    row.keys.forEach { column ->
        require(BACKUP_COLUMN_NAME.matches(column)) { "Недопустимое имя столбца «$column» $place" }
    }
    when (table) {
        "session_exercises" -> requireKnown(LoadMode.entries.map { it.name }, "loadMode", table, row, index)
        "exercises" -> {
            requireKnown(LoadMode.entries.map { it.name }, "loadMode", table, row, index)
            requireKnown(LoadProgressionType.entries.map { it.name }, "progressionType", table, row, index)
        }
        "workout_sets" -> requireKnown(EffortMark.entries.map { it.name }, "effort", table, row, index)
        "workout_sessions" -> validateSession(row, index)
    }
}

private fun validateSession(row: Map<String, Any?>, index: Int) {
    val status = requireText("status", "workout_sessions", row, index)
    require(status in SESSION_STATUSES) {
        "Недопустимое значение «$status» в поле status строки $index таблицы workout_sessions"
    }
    if (status == SESSION_STATUS_COMPLETED) {
        val completedAt = row["completedAt"]
        require(completedAt is Int || completedAt is Long) {
            "У завершённой тренировки строки $index таблицы workout_sessions поле completedAt должно быть числом"
        }
    }
}

private fun requireText(field: String, table: String, row: Map<String, Any?>, index: Int): String {
    val value = row[field]
    require(value is String) { "Поле $field строки $index таблицы $table должно быть строкой" }
    return value
}

private fun requireKnown(values: List<String>, field: String, table: String, row: Map<String, Any?>, index: Int) {
    val value = requireText(field, table, row, index)
    require(value in values) {
        "Недопустимое значение «$value» в поле $field строки $index таблицы $table"
    }
}
