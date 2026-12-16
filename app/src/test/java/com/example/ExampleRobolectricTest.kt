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
import com.example.data.local.MediaKind
import com.example.data.local.PersonEntity
import com.example.data.local.SourceEntity
import com.example.data.local.UnionType
import com.example.data.repository.GenealogyRepository
import com.example.data.repository.RelativeAddKind
import com.example.domain.genealogy.AutonomousTreeLinkerEngine
import com.example.domain.genealogy.GedcomEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun `repository seeds starter tree supports multi-spouse branching story edit and autonomous links`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, LinajeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = GenealogyRepository(db.genealogyDao(), context)
            repo.ensureSeededIfEmpty()

            val initialPersons = repo.persons.first()
            assertEquals(15, initialPersons.size)

            val original = initialPersons.first { it.id == "p_1" }
            repo.savePerson(original.copy(givenNames = "Mateo Editado"), isNew = false)
            assertEquals("Mateo Editado", repo.persons.first().first { it.id == "p_1" }.givenNames)

            val updateLog = repo.auditLogs.first().first { it.entityId == "p_1" && it.action == "UPDATE" }
            val reverted = repo.revertAuditLog(updateLog)
            assertTrue(reverted)
            assertEquals(original.givenNames, repo.persons.first().first { it.id == "p_1" }.givenNames)

            // Create new branch and connect existing person as additional spouse
            val branchPerson = PersonEntity(
                id = "p_branch_1",
                givenNames = "Elena María",
                surnames = "Rojas",
                sex = "FEMALE",
                isLiving = false,
                birthYear = 1930,
                birthPlace = "Moca, República Dominicana",
                nationality = "Dominicana",
                treeOrigin = "Rama Rojas Moca"
            )
            repo.createBranch("Rama Rojas Moca", branchPerson)
            assertTrue(repo.persons.first().any { it.id == "p_branch_1" && it.treeOrigin == "Rama Rojas Moca" })

            repo.connectExistingRelative(
                anchorPersonId = "p_5",
                targetPersonId = "p_branch_1",
                relationKind = RelativeAddKind.SPOUSE,
                unionType = UnionType.CIVIL_UNION,
                marriageDate = "1968"
            )
            assertTrue(repo.families.first().count { it.partner1Id == "p_5" || it.partner2Id == "p_5" } >= 3)

            // Save, edit, and delete story/media source
            val story = SourceEntity(
                id = "src_test_story",
                personId = "p_8",
                title = "Video Reunión Familiar",
                mediaKind = MediaKind.VIDEO.name,
                externalUrl = "https://youtube.com/watch?v=linaje123",
                storyText = "Encuentro en Santo Domingo"
            )
            repo.addSource(story)
            assertTrue(repo.sources.first().any { it.id == "src_test_story" })

            repo.updateSource(story.copy(title = "Video Reunión Editado", personId = "p_10"))
            val updatedStory = repo.sources.first().first { it.id == "src_test_story" }
            assertEquals("Video Reunión Editado", updatedStory.title)
            assertEquals("p_10", updatedStory.personId)

            repo.deleteSource(updatedStory)
            assertFalse(repo.sources.first().any { it.id == "src_test_story" })

            // External tree import + autonomous link execution
            val ext = GedcomEngine.parseGedcom(
                AutonomousTreeLinkerEngine.SAMPLE_EXTERNAL_TREES.first().gedcomPayload,
                AutonomousTreeLinkerEngine.SAMPLE_EXTERNAL_TREES.first().title
            )
            repo.importGedcomResult(ext, replaceExisting = false)
            val proposals = AutonomousTreeLinkerEngine.discoverAutonomousLinks(
                repo.persons.first(),
                repo.families.first(),
                repo.familyChildren.first()
            )
            assertTrue(proposals.isNotEmpty())
            val appliedCount = repo.executeAutoConnectBatch(proposals, minConfidence = 70)
            assertTrue(appliedCount >= 1)

            val pg = repo.loadSchemaAsset("postgres_migration_v1.sql")
            val neo = repo.loadSchemaAsset("neo4j_graph_schema.cypher")
            assertTrue(pg.contains("CREATE TABLE persons"))
            assertTrue(neo.contains("CREATE CONSTRAINT person_id_unique"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `compose CUJ navigates tree advanced search autonomous links migration archive and audit`() {
        composeTestRule.waitUntil(timeoutMillis = 6_000) {
            composeTestRule.onAllNodesWithText("Carlos Eduardo", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("family_tree_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_branch_btn").assertIsDisplayed()

        // Navigate to Fuzzy Search & test Baldera/Valdera phonetic matching + autonomous links tab
        composeTestRule.onNodeWithTag("nav_search").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("fuzzy_search_input").performTextInput("Valdera")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("search_matches_screen").performScrollToIndex(2)
        composeTestRule.waitUntil(timeoutMillis = 3_000) {
            composeTestRule.onAllNodesWithText("Baldera", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("search_matches_screen").performScrollToIndex(0)
        composeTestRule.onNodeWithTag("toggle_advanced_search").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("filter_surname_input").assertExists()
        composeTestRule.onNodeWithTag("filter_nationality_input").assertExists()

        composeTestRule.onNodeWithTag("tab_autonomous_links").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("search_matches_screen").performScrollToIndex(5)
        composeTestRule.waitUntil(timeoutMillis = 3_000) {
            composeTestRule.onAllNodesWithText("Archivo Cibao", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }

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
        composeTestRule.onNodeWithTag("pick_photo_video_btn").assertExists()

        composeTestRule.onNodeWithTag("nav_audit").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audit_privacy_screen").assertIsDisplayed()
    }
}
