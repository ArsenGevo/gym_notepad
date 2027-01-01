package com.gymnotepad.app.data

import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gymnotepad.app.data.local.GymDatabase
import com.gymnotepad.app.domain.EffortMark
import com.gymnotepad.app.domain.LoadMode
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class RoomWorkoutRepositoryTest {
    private lateinit var database: GymDatabase
    private lateinit var repository: RoomWorkoutRepository
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = object : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
            override fun getSharedPreferences(name: String, mode: Int) =
                super.getSharedPreferences("room-test-$name", mode)
        }
        database = Room.inMemoryDatabaseBuilder(context, GymDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = RoomWorkoutRepository(database) { 1_000L }
    }

    @After
    fun tearDown() {
        database.close()
        context.deleteSharedPreferences("room-test-user-settings")
    }

    @Test
    fun workoutIsCreatedUpdatedRestoredCompletedAndRepeated() = runBlocking {
        repository.ensureStarterData()
        val template = repository.observeTemplates().first { it.isNotEmpty() }.single()
        assertEquals("Тренировка A", template.name)

        val sessionId = repository.startWorkoutFromTemplate(template.id)
        val created = repository.observeActiveWorkout().filterNotNull().first()
        val setId = created.exercises.single().sets.first().id

        repository.saveSet(
            SetInput(
                setId = setId,
                loadGrams = 32_000,
                reps = 10,
                effort = EffortMark.RIR_1,
            ),
        )

        val restored = repository.observeActiveWorkout()
            .filter { workout ->
                workout?.exercises?.single()?.sets?.first()?.completed == true
            }
            .filterNotNull()
            .first()
        val savedSet = restored.exercises.single().sets.first()
        assertEquals(32_000L, savedSet.loadGrams)
        assertEquals(10, savedSet.reps)
        assertEquals(EffortMark.RIR_1, savedSet.effort)

        repository.completeWorkout(sessionId)

        assertNull(repository.observeActiveWorkout().first())
        val completed = repository.observeHistory().first { it.size == 1 }.single()
        assertEquals("Тренировка A", completed.name)
        assertEquals(32_000L, completed.exercises.single().sets.first().loadGrams)

        repository.startWorkoutFromPrevious(sessionId)
        val repeated = repository.observeActiveWorkout().filterNotNull().first()
        val repeatedSet = repeated.exercises.single().sets.first()
        assertEquals(32_000L, repeatedSet.loadGrams)
        assertNull(repeatedSet.reps)
        assertEquals(EffortMark.UNKNOWN, repeatedSet.effort)
        assertEquals(32_000L, repeatedSet.previousLoadGrams)
        assertEquals(10, repeatedSet.previousReps)
    }

    @Test
    fun repeatedWorkoutSurvivesDatabaseReopenAndBackupRestore() = runBlocking<Unit> {
        val name = "acceptance-${java.util.UUID.randomUUID()}.db"
        val file = File(context.cacheDir, "$name.json")
        val uri = Uri.fromFile(file)
        val settings = UserSettingsRepository(context)
        fun open() = Room.databaseBuilder(context, GymDatabase::class.java, name).build()
        var db = open()
        try {
            val first = RoomWorkoutRepository(db)
            first.ensureStarterData()
            val template = first.observeTemplates().first().single()
            val id = first.startWorkoutFromTemplate(template.id)
            val exercise = first.observeActiveWorkout().first()!!.exercises.single()
            first.updateWorkoutNote(exercise.id, "Только в истории")
            exercise.sets.forEachIndexed { index, set ->
                first.saveSet(SetInput(set.id, 22000L, 10 - index, EffortMark.RIR_1))
            }
            first.completeWorkout(id)
            first.setArchived(template.exercises.single().exerciseId, true)
            val repeated = first.startWorkoutFromPrevious(id)
            val copy = first.observeActiveWorkout().first()!!.exercises.single()
            assertEquals("", copy.workoutNote)
            assertEquals(listOf(10, 9, 8), copy.sets.map { it.previousReps })
            check(copy.sets.all { !it.completed && it.reps == null && it.previousLoadGrams == 22000L })
            first.saveSet(SetInput(copy.sets.first().id, 24000L, 11, EffortMark.RIR_2_PLUS))
            val expected = first.observeActiveWorkout().first()!!
            val history = first.observeHistory().first()
            assertEquals("Только в истории", history.single().exercises.single().workoutNote)
            db.close()
            db = open()
            val reopened = RoomWorkoutRepository(db)
            assertEquals(expected, reopened.observeActiveWorkout().first())
            val backup = BackupRepository(context, db, settings)
            backup.exportTo(uri)
            reopened.cancelWorkout(repeated)
            assertNull(reopened.observeActiveWorkout().first())
            backup.importFrom(uri)
            assertEquals(expected, reopened.observeActiveWorkout().first())
            assertEquals(history, reopened.observeHistory().first())
            check(reopened.observeTemplates().first().single().exercises.single().archived)
        } finally {
            db.close()
            context.deleteDatabase(name)
            file.delete()
        }
    }

    @Test
    fun customTemplateCreatesWorkoutWithConfiguredPrescription() = runBlocking {
        repository.ensureStarterData()
        repository.createExercise(
            "Румынская тяга",
            LoadMode.EXTERNAL_TOTAL,
            com.gymnotepad.app.domain.LoadProgressionType.BARBELL_PLATES,
            emptyList(),
            20_000,
        )
        repository.createTemplate("Ноги")

        val exercise = repository.observeExercises().first { list ->
            list.any { it.name == "Румынская тяга" }
        }.first { it.name == "Румынская тяга" }
        val template = repository.observeTemplates().first { list ->
            list.any { it.name == "Ноги" }
        }.first { it.name == "Ноги" }

        repository.addExerciseToTemplate(template.id, exercise.id)
        val templateExercise = repository.observeTemplates().first { list ->
            list.firstOrNull { it.id == template.id }?.exercises?.size == 1
        }.first { it.id == template.id }.exercises.single()
        repository.updateTemplateExercise(templateExercise.id, 4, 6, 10)

        val configured = repository.observeTemplates().first { list ->
            list.firstOrNull { it.id == template.id }
                ?.exercises
                ?.singleOrNull()
                ?.workSetCount == 4
        }.first { it.id == template.id }
        assertEquals(6, configured.exercises.single().repMin)
        assertEquals(10, configured.exercises.single().repMax)

        repository.startWorkoutFromTemplate(template.id)
        val workout = repository.observeActiveWorkout().filterNotNull().first()
        assertEquals("Румынская тяга", workout.exercises.single().name)
        assertEquals(4, workout.exercises.single().sets.size)
    }

    @Test
    fun activeWorkoutExercisesAndSetsCanBeEdited() = runBlocking {
        repository.ensureStarterData()
        val definitions = repository.observeExercises().first { it.size >= 4 }
        val press = definitions.first { it.name == "Жим гантелей на наклонной" }
        val squat = definitions.first { it.name == "Приседания со штангой" }
        val pulldown = definitions.first { it.name == "Тяга верхнего блока" }
        val sessionId = repository.startEmptyWorkout("Редактируемая")

        repository.addExerciseToActiveWorkout(sessionId, press.id)
        repository.addExerciseToActiveWorkout(sessionId, squat.id)
        val added = repository.observeActiveWorkout()
            .filterNotNull()
            .first { it.exercises.size == 2 }
        assertEquals(listOf(press.id, squat.id), added.exercises.map { it.definitionId })
        assertEquals(3, added.exercises.first().sets.size)

        repository.moveActiveExercise(added.exercises.last().id, -1)
        val moved = repository.observeActiveWorkout()
            .filterNotNull()
            .first { it.exercises.firstOrNull()?.definitionId == squat.id }
        val firstExerciseId = moved.exercises.first().id

        repository.replaceActiveExercise(firstExerciseId, pulldown.id)
        val replaced = repository.observeActiveWorkout()
            .filterNotNull()
            .first { it.exercises.firstOrNull()?.definitionId == pulldown.id }
        assertEquals(3, replaced.exercises.first().sets.size)

        repository.addSetToActiveExercise(firstExerciseId)
        val withExtraSet = repository.observeActiveWorkout()
            .filterNotNull()
            .first { it.exercises.firstOrNull()?.sets?.size == 4 }
        assertEquals(listOf(0, 1, 2, 3), withExtraSet.exercises.first().sets.map { it.order })

        repository.removeLastSetFromActiveExercise(firstExerciseId)
        val withoutExtraSet = repository.observeActiveWorkout()
            .filterNotNull()
            .first { it.exercises.firstOrNull()?.sets?.size == 3 }
        assertEquals(3, withoutExtraSet.exercises.first().sets.size)

        repository.removeExerciseFromActiveWorkout(moved.exercises.last().id)
        val afterRemoval = repository.observeActiveWorkout()
            .filterNotNull()
            .first { it.exercises.size == 1 }
        assertEquals(pulldown.id, afterRemoval.exercises.single().definitionId)
    }

    @Test
    fun bodyWeightMeasurementsCanBeSavedAndDeleted() = runBlocking {
        repository.saveBodyWeight(80_000)
        repository.saveBodyWeight(79_500)
        repository.saveBodyWeight(5_000)

        val saved = repository.observeBodyWeight().first { it.size == 2 }
        assertEquals(setOf(80_000L, 79_500L), saved.map { it.weightGrams }.toSet())

        repository.deleteBodyWeight(saved.first().id)
        val afterDeletion = repository.observeBodyWeight().first { it.size == 1 }
        assertEquals(saved.last().weightGrams, afterDeletion.single().weightGrams)
    }

    @Test
    fun exerciseAndWorkoutNotesAreSavedSeparately() = runBlocking {
        repository.ensureStarterData()
        val exercise = repository.observeExercises().first { it.isNotEmpty() }.first()
        repository.updateExerciseNotes(
            exercise.id,
            "Сиденье 4, нейтральный хват",
            "https://www.youtube.com/watch?v=example",
        )
        val updated = repository.observeExercises().first {
            it.firstOrNull { item -> item.id == exercise.id }?.notes?.isNotEmpty() == true
        }.first { it.id == exercise.id }
        assertEquals("Сиденье 4, нейтральный хват", updated.notes)

        val sessionId = repository.startEmptyWorkout("Заметки")
        repository.addExerciseToActiveWorkout(sessionId, exercise.id)
        val added = repository.observeActiveWorkout().filterNotNull().first { it.exercises.isNotEmpty() }
        assertEquals(updated.notes, added.exercises.single().instructions)
        assertEquals(updated.referenceUrl, added.exercises.single().referenceUrl)

        repository.updateWorkoutNote(added.exercises.single().id, "Сегодня опустил сиденье")
        val noted = repository.observeActiveWorkout().filterNotNull().first {
            it.exercises.single().workoutNote.isNotEmpty()
        }
        assertEquals("Сегодня опустил сиденье", noted.exercises.single().workoutNote)
    }

    @Test
    fun backupRestoresDatabaseAndSettings() = runBlocking<Unit> {
        val settings = UserSettingsRepository(context)
        val backup = BackupRepository(context, database, settings)
        repository.ensureStarterData()
        repository.saveBodyWeight(82_400)
        settings.setWeightUnit(WeightUnit.POUNDS)
        settings.setRestSeconds(120)
        settings.setWallpaper(Wallpaper.CLASSIC_GYM)
        assertEquals(Wallpaper.CLASSIC_GYM, UserSettingsRepository(context).settings.value.wallpaper)
        val file = File(context.cacheDir, "backup-test.json")

        backup.exportTo(Uri.fromFile(file))
        repository.observeBodyWeight().first { it.isNotEmpty() }.forEach { repository.deleteBodyWeight(it.id) }
        settings.setWeightUnit(WeightUnit.KILOGRAMS)
        settings.setWallpaper(Wallpaper.OLD_SCHOOL_GYM)
        backup.importFrom(Uri.fromFile(file))
        assertEquals(Wallpaper.CLASSIC_GYM, settings.settings.value.wallpaper)

        assertEquals(82_400L, repository.observeBodyWeight().first { it.isNotEmpty() }.single().weightGrams)
        assertEquals(WeightUnit.POUNDS, settings.settings.value.weightUnit)
        assertEquals(120, settings.settings.value.restSeconds)
        assertEquals(1, repository.observeTemplates().first { it.isNotEmpty() }.size)
        file.delete()
    }

    @Test
    fun migrationKeepsExistingExercisesActive() {
        val file = "catalog-migration.db"
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        val entities = assets.open("${GymDatabase::class.java.name}/5.json").bufferedReader().use {
            JSONObject(it.readText()).getJSONObject("database").getJSONArray("entities")
        }
        context.deleteDatabase(file)
        try {
            context.openOrCreateDatabase(file, Context.MODE_PRIVATE, null).use { db ->
                repeat(entities.length()) { i ->
                    val entity = entities.getJSONObject(i)
                    fun create(definition: JSONObject) {
                        db.execSQL(definition.getString("createSql")
                            .replace("\${TABLE_NAME}", entity.getString("tableName")))
                    }
                    create(entity)
                    entity.optJSONArray("indices")?.let { indices ->
                        repeat(indices.length()) { create(indices.getJSONObject(it)) }
                    }
                }
                db.execSQL("""INSERT INTO exercises (id,name,loadMode,notes,referenceUrl,createdAt)
                    VALUES ('x','Тяга','MACHINE','Памятка','',42)""")
                db.version = 5
            }
            val room = Room.databaseBuilder(context, GymDatabase::class.java, file)
                .addMigrations(GymDatabase.MIGRATION_5_6).build()
            try {
                val db = room.openHelper.writableDatabase
                assertEquals(6, db.version)
                db.query("SELECT name,notes,archived FROM exercises WHERE id='x'").use {
                    check(it.moveToFirst())
                    assertEquals("Тяга", it.getString(0))
                    assertEquals("Памятка", it.getString(1))
                    assertEquals(0, it.getInt(2))
                }
            } finally {
                room.close()
            }
        } finally {
            context.deleteDatabase(file)
        }
    }

    @Test
    fun archivePreservesSessionAndReplacementKeepsPrescription() = runBlocking {
        repository.ensureStarterData()
        val template = repository.observeTemplates().first().single()
        val row = template.exercises.single()
        val items = repository.observeExercises().first()
        val item = items.single { it.id == row.exerciseId }
        val other = items.first { it.id != item.id }
        val session = repository.startWorkoutFromTemplate(template.id)
        val set = repository.observeActiveWorkout().filterNotNull().first().exercises.single().sets.first()
        repository.saveSet(SetInput(set.id, 12000, 10, EffortMark.RIR_1))
        repository.editExercise(item.copy(name = "Новое название"))
        repository.editExercise(item.copy(loadMode = LoadMode.MACHINE))
        repository.setArchived(item.id, true)
        repository.addExerciseToActiveWorkout(session, item.id)
        assertEquals(item.name, repository.observeActiveWorkout().filterNotNull().first().exercises.single().name)
        repository.completeWorkout(session)
        val historical = repository.observeHistory().first().single().exercises.single()
        assertEquals(item.name, historical.name)
        assertEquals(item.id, historical.definitionId)
        assertEquals(12000L, historical.sets.first().loadGrams)
        assertEquals(10, historical.sets.first().reps)
        val archived = repository.observeExercises().first().single { it.id == item.id }
        assertEquals(true, archived.used)
        assertEquals(item.loadMode, archived.loadMode)
        val linked = repository.observeTemplates().first().single().exercises.single()
        assertEquals("Новое название", linked.exerciseName)
        assertEquals(true, linked.archived)
        repository.updateTemplateExercise(row.id, 4, 6, 9)
        repository.replaceTemplateExercise(row.id, other.id)
        repository.ensureStarterData()
        val replacement = repository.observeTemplates().first().single().exercises.single()
        assertEquals(other.id, replacement.exerciseId)
        assertEquals(listOf(4, 6, 9), listOf(replacement.workSetCount, replacement.repMin, replacement.repMax))
        repository.addExerciseToTemplate(template.id, item.id)
        assertEquals(1, repository.observeTemplates().first().single().exercises.size)
        repository.setArchived(item.id, false)
        repository.addExerciseToTemplate(template.id, item.id)
        assertEquals(2, repository.observeTemplates().first().single().exercises.size)
    }

    @Test
    fun invalidSettingsDoNotReplaceExistingData() = runBlocking<Unit> {
        val settings = UserSettingsRepository(context)
        val originalSettings = settings.settings.value
        val backup = BackupRepository(context, database, settings)
        val file = File(context.cacheDir, "invalid-settings.json")
        val uri = Uri.fromFile(file)
        try {
            repository.ensureStarterData()
            backup.exportTo(uri)
            val root = JSONObject(file.readText())
            root.getJSONObject("settings").put("weightUnit", "invalid")
            file.writeText(root.toString())
            repository.createTemplate("После экспорта")
            val before = repository.observeTemplates().first()
            check(runCatching { backup.importFrom(uri) }.exceptionOrNull() is IllegalArgumentException)
            assertEquals(before, repository.observeTemplates().first())
            assertEquals(originalSettings, settings.settings.value)
        } finally {
            file.delete()
        }
    }

    @Test
    fun invalidEffortDoesNotReplaceExistingData() = runBlocking<Unit> {
        val settings = UserSettingsRepository(context)
        val backup = BackupRepository(context, database, settings)
        val file = File(context.cacheDir, "invalid-effort.json")
        val uri = Uri.fromFile(file)
        try {
            repository.ensureStarterData()
            repository.startWorkoutFromTemplate(repository.observeTemplates().first().single().id)
            repository.saveBodyWeight(80_000)
            settings.setRestSeconds(150)
            val originalSettings = settings.settings.value
            backup.exportTo(uri)
            val root = JSONObject(file.readText())
            val sets = root.getJSONObject("tables").getJSONArray("workout_sets")
            check(sets.length() > 0)
            sets.getJSONObject(0).put("effort", "RIR_3")
            file.writeText(root.toString())
            repository.createTemplate("После экспорта")
            val before = repository.observeTemplates().first()
            val weightBefore = repository.observeBodyWeight().first()
            check(runCatching { backup.importFrom(uri) }.exceptionOrNull() is IllegalArgumentException)
            assertEquals(before, repository.observeTemplates().first())
            assertEquals(weightBefore, repository.observeBodyWeight().first())
            assertEquals(originalSettings, settings.settings.value)
        } finally {
            file.delete()
        }
    }

    @Test
    fun importSupportsV4V5AndArchiveInV6() = runBlocking<Unit> {
        val backup = BackupRepository(context, database, UserSettingsRepository(context))
        repository.ensureStarterData()
        val template = repository.observeTemplates().first().single()
        val id = template.exercises.single().exerciseId
        repository.startWorkoutFromTemplate(template.id)
        repository.setArchived(id, true)
        val file = File(context.cacheDir, "catalog-backup.json")
        val uri = Uri.fromFile(file)
        backup.exportTo(uri)
        val root = JSONObject(file.readText())
        val tables = root.getJSONObject("tables")
        fun drop(table: String, vararg fields: String) {
            val rows = tables.getJSONArray(table)
            repeat(rows.length()) { index -> fields.forEach { rows.getJSONObject(index).remove(it) } }
        }
        for (version in 6 downTo 4) {
            if (version == 5) drop("exercises", "archived")
            if (version == 4) {
                drop("workout_sessions", "lastActivityAt")
                drop("exercises", "notes", "referenceUrl")
                drop("session_exercises", "instructions", "referenceUrl", "workoutNote")
                drop("workout_sets", "previousLoadGrams", "previousReps")
            }
            file.writeText(root.put("databaseVersion", version).toString())
            repository.setArchived(id, version != 6)
            backup.importFrom(uri)
            assertEquals(version == 6, repository.observeExercises().first().single { it.id == id }.archived)
            val session = repository.observeActiveWorkout().filterNotNull().first()
            assertEquals(id, session.exercises.single().definitionId)
            if (version == 4) assertEquals(session.startedAt, session.lastActivityAt)
        }
        file.delete()
    }
}
