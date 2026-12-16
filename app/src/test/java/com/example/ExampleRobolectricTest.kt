package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LinajeDatabase
import com.example.data.repository.GenealogyRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Linaje", appName)
    }

    @Test
    fun `repository seeds starter tree loads schemas and reverts audit edit`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, LinajeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = GenealogyRepository(db.genealogyDao(), context)
            repo.ensureSeededIfEmpty()

            val initialPersons = repo.persons.first()
            assertEquals(11, initialPersons.size)

            val original = initialPersons.first { it.id == "p_1" }
            repo.savePerson(original.copy(givenNames = "Mateo Editado"), isNew = false)
            assertEquals("Mateo Editado", repo.persons.first().first { it.id == "p_1" }.givenNames)

            val updateLog = repo.auditLogs.first().first { it.entityId == "p_1" && it.action == "UPDATE" }
            val reverted = repo.revertAuditLog(updateLog)
            assertTrue(reverted)
            assertEquals(original.givenNames, repo.persons.first().first { it.id == "p_1" }.givenNames)

            val pg = repo.loadSchemaAsset("postgres_migration_v1.sql")
            val neo = repo.loadSchemaAsset("neo4j_graph_schema.cypher")
            assertTrue(pg.contains("CREATE TABLE persons"))
            assertTrue(neo.contains("CREATE CONSTRAINT person_id_unique"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `compose CUJ navigates tree search migration archive and audit`() {
        composeTestRule.waitUntil(timeoutMillis = 6_000) {
            composeTestRule.onAllNodesWithText("Carlos Eduardo", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("family_tree_canvas").assertIsDisplayed()

        // Navigate to Fuzzy Search & test Baldera/Valdera phonetic matching
        composeTestRule.onNodeWithTag("nav_search").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("fuzzy_search_input").performTextInput("Valdera")
        composeTestRule.waitForIdle()
        assertTrue(
            composeTestRule.onAllNodesWithText("Baldera", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        )

        // Navigate to Migration & Schema screen, test MyHeritage sample & PostgreSQL data export
        composeTestRule.onNodeWithTag("nav_migration").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("migration_screen").performScrollToIndex(1)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gedcom_sample_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("migration_screen").performScrollToIndex(2)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gedcom_merge_commit").assertIsDisplayed()
        composeTestRule.onNodeWithText("Vista previa de migración lista").assertIsDisplayed()

        composeTestRule.onNodeWithTag("migration_screen").performScrollToIndex(0)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("migration_tab_postgres").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("migration_screen").performScrollToIndex(1)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("generate_postgres_data_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Seed SQL PostgreSQL 16").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cerrar").performClick()
        composeTestRule.waitForIdle()

        // Navigate to Archive & Audit screens
        composeTestRule.onNodeWithTag("nav_archive").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("archive_media_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("photo_face_tagging_area").assertExists()

        composeTestRule.onNodeWithTag("nav_audit").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audit_privacy_screen").assertIsDisplayed()
    }
}
