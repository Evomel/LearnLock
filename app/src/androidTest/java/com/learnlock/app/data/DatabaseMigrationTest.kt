package com.learnlock.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Проверка миграции Room 9→10: колонка `task_attempt.practice`.
 *
 * БД версии 9 создаётся вручную (экспорт схемы выключен, MigrationTestHelper
 * недоступен), затем открывается через [AppDatabase.create] — Room прогоняет
 * [AppDatabase.Companion.MIGRATION_9_10] и валидирует схему.
 */
@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var database: AppDatabase? = null

    @Before
    fun setUp() {
        context.deleteDatabase("learnlock.db")
    }

    @After
    fun tearDown() {
        database?.close()
        database = null
        context.deleteDatabase("learnlock.db")
    }

    @Test
    fun migration9to10AddsPracticeColumnAndPreservesRows() = runBlocking {
        createVersion9Database()

        val db = AppDatabase.create(context)
        database = db

        // Старая строка пережила миграцию и помечена как боевая (practice = 0).
        val legacy = db.statsDao().recentLearningAttempts(10)
        assertEquals(1, legacy.size)
        assertEquals("MATH_ADD", legacy.first().skillTag)

        // Новая практика пишется с practice = true и не попадает в адаптацию.
        db.statsDao().insert(
            TaskAttemptEntity(
                timestampMillis = System.currentTimeMillis(),
                category = "MATH",
                correct = true,
                usedHint = false,
                usedParentUnlock = false,
                difficultyLevel = 3,
                skillTag = "MATH_ADD",
                practice = true
            )
        )
        val adaptive = db.statsDao().recentLearningAttempts(10)
        assertEquals(1, adaptive.size, "practice-попытка не должна входить в recentLearningAttempts")

        // Колонка реально существует со значением по умолчанию.
        val cursor = db.openHelper.readableDatabase
            .query("SELECT practice FROM task_attempt ORDER BY id")
        try {
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
            assertTrue(cursor.moveToNext())
            assertEquals(1, cursor.getInt(0))
        } finally {
            cursor.close()
        }
    }

    /** Создаёт learnlock.db со схемой версии 9 и одной боевой попыткой. */
    private fun createVersion9Database() {
        val dbFile = context.getDatabasePath("learnlock.db")
        dbFile.parentFile?.mkdirs()
        val raw = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            raw.execSQL(
                """
                CREATE TABLE child_profile (
                    id INTEGER NOT NULL PRIMARY KEY,
                    displayName TEXT NOT NULL,
                    ageYears INTEGER NOT NULL,
                    difficultyOffset INTEGER NOT NULL,
                    sessionMinutes INTEGER NOT NULL,
                    launchIntervalMinutes INTEGER NOT NULL,
                    accessDurationMinutes INTEGER NOT NULL,
                    tasksToUnlock INTEGER NOT NULL,
                    backgroundColor INTEGER NOT NULL,
                    mathEnabled INTEGER NOT NULL,
                    readingEnabled INTEGER NOT NULL,
                    logicEnabled INTEGER NOT NULL,
                    englishEnabled INTEGER NOT NULL,
                    mathWeight INTEGER NOT NULL,
                    readingWeight INTEGER NOT NULL,
                    logicWeight INTEGER NOT NULL,
                    englishWeight INTEGER NOT NULL,
                    maxWrongBeforeEasier INTEGER NOT NULL,
                    hintsEnabled INTEGER NOT NULL,
                    soundsEnabled INTEGER NOT NULL DEFAULT 1,
                    lockEnabled INTEGER NOT NULL
                )
                """.trimIndent()
            )
            raw.execSQL(
                """
                CREATE TABLE parent_auth (
                    id INTEGER NOT NULL PRIMARY KEY,
                    pinHash TEXT NOT NULL,
                    salt TEXT NOT NULL,
                    failedAttempts INTEGER NOT NULL,
                    lockedUntilMillis INTEGER NOT NULL
                )
                """.trimIndent()
            )
            raw.execSQL(
                """
                CREATE TABLE task_attempt (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    timestampMillis INTEGER NOT NULL,
                    category TEXT NOT NULL,
                    correct INTEGER NOT NULL,
                    usedHint INTEGER NOT NULL,
                    usedParentUnlock INTEGER NOT NULL,
                    difficultyLevel INTEGER NOT NULL,
                    skillTag TEXT NOT NULL
                )
                """.trimIndent()
            )
            raw.execSQL(
                """
                INSERT INTO task_attempt (
                    timestampMillis, category, correct, usedHint,
                    usedParentUnlock, difficultyLevel, skillTag
                ) VALUES (1, 'MATH', 1, 0, 0, 3, 'MATH_ADD')
                """.trimIndent()
            )
            raw.version = 9
        } finally {
            raw.close()
        }
    }
}
