package com.gymnotepad.app.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.gymnotepad.app.data.ExerciseDefinition
import com.gymnotepad.app.domain.LoadMode
import com.gymnotepad.app.domain.LoadProgressionType
import com.gymnotepad.app.data.TemplateExercise
import com.gymnotepad.app.data.WorkoutTemplate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class CatalogScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun libraryFiltersAndCreatesOnlyAfterSaving() {
        val saved = mutableStateOf<List<ExerciseDefinition>>(emptyList())
        compose.setContent {
            CatalogScreen(saved.value, { name, mode, progression, loads, bar, notes, url ->
                saved.value = listOf(ExerciseDefinition("added", name, mode, progression, loads, bar, notes, url))
            }, { error("Unexpected edit") }, { _, _ -> error("Unexpected archive") })
        }
        fun button(label: String) = compose.onNodeWithContentDescription(label).performScrollTo().performClick()
        button("Из библиотеки · 24")
        button("Грудь")
        compose.onNodeWithText("Подтягивания").assertDoesNotExist()
        compose.onNodeWithText("Жим штанги лёжа").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(0, saved.value.size) }
        button("Сохранить")
        compose.runOnIdle {
            val added = saved.value.single()
            assertEquals(LoadMode.EXTERNAL_TOTAL, added.loadMode)
            assertEquals(20_000L, added.barWeightGrams)
        }
        button("Из библиотеки · 24")
        compose.onNodeWithText("Жим штанги лёжа").assertIsNotEnabled()
    }

    @Test
    fun searchRenameArchiveAndRestore() {
        val exercise = mutableStateOf(ExerciseDefinition(
            "test", "Тяга", LoadMode.MACHINE, LoadProgressionType.CUSTOM_VALUES, listOf(5000L), null,
        ))
        compose.setContent {
            CatalogScreen(listOf(exercise.value), { _, _, _, _, _, _, _ -> error("Unexpected creation") },
                { exercise.value = it }, { _, archived -> exercise.value = exercise.value.copy(archived = archived) })
        }
        fun button(label: String) = compose.onNodeWithContentDescription(label).performScrollTo().performClick()
        val search = compose.onNodeWithContentDescription("Поиск по названию")
        search.performTextInput("жим")
        compose.onNodeWithText("Тяга").assertDoesNotExist()
        search.performTextReplacement("ТЯГ")
        compose.onNodeWithText("Тяга").performClick()
        compose.onNodeWithContentDescription("Название").performTextReplacement("Тяга блока")
        button("Сохранить")
        compose.onNodeWithText("Тяга блока").performClick()
        button("В архив…")
        compose.onNodeWithContentDescription("В архив").performClick()
        compose.onNodeWithText("Тяга блока").assertDoesNotExist()
        button("Архив")
        compose.onNodeWithText("Тяга блока").performClick()
        button("Восстановить")
        button("Активные")
        compose.onNodeWithText("Тяга блока").assertExists()
    }

    @Test
    fun templateOffersRestoreAndOnlyActiveReplacements() {
        val old = ExerciseDefinition("a", "Тяга", LoadMode.MACHINE,
            LoadProgressionType.CUSTOM_VALUES, emptyList(), null, archived = true)
        val row = TemplateExercise("row", old.id, old.name, old.loadMode, 4, 6, 9, archived = true)
        var replacement: Pair<String, String>? = null
        compose.setContent {
            TemplatesScreen(
                listOf(WorkoutTemplate("t", "Спина", listOf(row))),
                listOf(old, old.copy(id = "b", name = "Блок", archived = false),
                    old.copy(id = "c", name = "Старый блок")),
                {}, {}, { id, exercise -> replacement = id to exercise }, {}, { _, _ -> }, { _, _, _, _ -> },
            )
        }
        compose.onNodeWithText("Спина").performClick()
        compose.onNodeWithContentDescription("Восстановить").assertExists()
        compose.onNodeWithContentDescription("Заменить…").performScrollTo().performClick()
        compose.onNodeWithText("Старый блок").assertDoesNotExist()
        compose.onNodeWithText("Блок").performClick()
        compose.runOnIdle { assertEquals("row" to "b", replacement) }
    }
}
