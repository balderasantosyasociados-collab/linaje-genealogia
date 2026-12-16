package com.example

import com.example.data.local.PersonEntity
import com.example.data.local.PrivacyLevel
import com.example.data.local.StarterTreeSeeder
import com.example.domain.genealogy.AdvancedSearchFilter
import com.example.domain.genealogy.AutonomousTreeLinkerEngine
import com.example.domain.genealogy.DatabaseExportEngine
import com.example.domain.genealogy.DnaCentimorganEngine
import com.example.domain.genealogy.GedcomEngine
import com.example.domain.genealogy.KinshipGraphEngine
import com.example.domain.genealogy.PhoneticSearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun gedcomParser_parsesMyHeritageSample() {
        val result = GedcomEngine.parseGedcom(GedcomEngine.SAMPLE_MYHERITAGE_GEDCOM)
        assertEquals(3, result.persons.size)
        assertEquals(1, result.families.size)
        assertEquals(1, result.children.size)
        assertTrue(result.persons.any { it.surnames == "Valdera" })
    }

    @Test
    fun gedcomExport_roundtripAndPrivacyMasking() {
        val bundle = StarterTreeSeeder.buildStarterData()
        val publicGed = GedcomEngine.exportGedcom(
            persons = bundle.persons,
            families = bundle.families,
            children = bundle.children,
            maskLiving = true
        )
        assertTrue(publicGed.contains("Persona Viva"))
        assertFalse(publicGed.contains("Carlos Eduardo"))

        val fullGed = GedcomEngine.exportGedcom(
            persons = bundle.persons,
            families = bundle.families,
            children = bundle.children,
            maskLiving = false
        )
        val reimported = GedcomEngine.parseGedcom(fullGed, "Roundtrip")
        assertEquals(bundle.persons.size, reimported.persons.size)
        assertEquals(bundle.families.size, reimported.families.size)
        assertEquals(bundle.children.size, reimported.children.size)
    }

    @Test
    fun phoneticSearch_matchesBalderaAndValdera() {
        val bundle = StarterTreeSeeder.buildStarterData()
        val hits = PhoneticSearchEngine.search("Valdera", bundle.persons, maskLiving = false)
        assertTrue(hits.any { it.person.surnames.contains("Baldera") })
        assertTrue(hits.any { it.person.surnames.contains("Valdera") })
    }

    @Test
    fun advancedSearch_matchesNationalityAddressBirthplaceAndRelatives() {
        val bundle = StarterTreeSeeder.buildStarterData()

        val byNatAndPlace = PhoneticSearchEngine.searchAdvanced(
            filter = AdvancedSearchFilter(
                nationality = "Dominicana",
                birthPlace = "La Vega"
            ),
            persons = bundle.persons,
            families = bundle.families,
            children = bundle.children,
            maskLiving = false
        )
        assertTrue(byNatAndPlace.isNotEmpty())
        assertTrue(byNatAndPlace.all { it.person.nationality.contains("Dominicana", true) })

        val byAddress = PhoneticSearchEngine.searchAdvanced(
            filter = AdvancedSearchFilter(addressOrLocation = "Calle El Conde"),
            persons = bundle.persons,
            families = bundle.families,
            children = bundle.children,
            maskLiving = false
        )
        assertTrue(byAddress.any { it.person.id == "p_3" })

        val byAuntUncle = PhoneticSearchEngine.searchAdvanced(
            filter = AdvancedSearchFilter(relativeNameQuery = "Lucía Beatriz"),
            persons = bundle.persons,
            families = bundle.families,
            children = bundle.children,
            maskLiving = false
        )
        assertTrue(byAuntUncle.any { it.person.id == "p_8" })
    }

    @Test
    fun phoneticSearch_matchesJoseAndJosef_andDetectsDuplicates() {
        val p1 = PersonEntity(
            id = "dup_1",
            givenNames = "José",
            surnames = "Baldera",
            isLiving = false,
            privacyLevel = PrivacyLevel.PUBLIC.name,
            birthYear = 1921,
            birthPlace = "Santiago, República Dominicana"
        )
        val p2 = PersonEntity(
            id = "dup_2",
            givenNames = "Josef",
            surnames = "Valdera",
            isLiving = false,
            privacyLevel = PrivacyLevel.PUBLIC.name,
            birthYear = 1922,
            birthPlace = "Santiago, RD"
        )
        val hits = PhoneticSearchEngine.search("Josef Valdera", listOf(p1, p2), maskLiving = false)
        assertEquals(2, hits.size)

        val candidates = PhoneticSearchEngine.detectPotentialDuplicates(listOf(p1, p2))
        assertTrue("Expected Smart Match duplicate candidate", candidates.isNotEmpty())
        assertTrue(candidates.first().confidence >= 55)
    }

    @Test
    fun kinshipGraph_supportsMultiSpouseExtendedRelativesAndLayouts() {
        val bundle = StarterTreeSeeder.buildStarterData()
        val res = KinshipGraphEngine.calculateKinship(
            personAId = "p_8",
            personBId = "p_1",
            persons = bundle.persons,
            families = bundle.families,
            children = bundle.children
        )
        assertTrue(res.relationshipLabel.contains("abuelo", ignoreCase = true))
        assertEquals(2, res.degreesOfSeparation)

        // p_5 (father) has 2 wives; p_7 (mother) has 2 husbands
        val fatherRels = KinshipGraphEngine.resolveExtendedRelatives("p_5", bundle.persons, bundle.families, bundle.children)
        assertEquals(2, fatherRels.spouses.size)

        val motherRels = KinshipGraphEngine.resolveExtendedRelatives("p_7", bundle.persons, bundle.families, bundle.children)
        assertEquals(2, motherRels.spouses.size)

        // p_8 has half-sibling p_13 and aunt Lucía Beatriz (p_7)
        val childRels = KinshipGraphEngine.resolveExtendedRelatives("p_8", bundle.persons, bundle.families, bundle.children)
        assertTrue(childRels.siblings.any { it.first.id == "p_13" && it.second })
        assertTrue(childRels.auntsUncles.any { it.id == "p_7" })

        val graphLayout = KinshipGraphEngine.buildConnectedTreeLayout(
            rootId = "p_8",
            persons = bundle.persons,
            families = bundle.families,
            children = bundle.children
        )
        assertEquals(bundle.persons.size, graphLayout.nodes.size)
        assertTrue(graphLayout.spouseEdges.isNotEmpty() && graphLayout.childEdges.isNotEmpty())

        val fan = KinshipGraphEngine.buildFanChartEntries(
            rootId = "p_11",
            persons = bundle.persons,
            families = bundle.families,
            children = bundle.children
        )
        assertTrue(fan.any { it.ringIndex == 0 && it.person.id == "p_11" })
        assertTrue(fan.any { it.ringIndex >= 1 })
    }

    @Test
    fun autonomousTreeLinker_discoversBranchesAndCrossTreeLinks() {
        val bundle = StarterTreeSeeder.buildStarterData()
        val branches = AutonomousTreeLinkerEngine.discoverTreeBranches(bundle.persons)
        assertTrue(branches.size >= 3)

        val extParsed = GedcomEngine.parseGedcom(
            AutonomousTreeLinkerEngine.SAMPLE_EXTERNAL_TREES.first().gedcomPayload,
            AutonomousTreeLinkerEngine.SAMPLE_EXTERNAL_TREES.first().title
        )
        val combinedPersons = bundle.persons + extParsed.persons
        val combinedFamilies = bundle.families + extParsed.families
        val combinedChildren = bundle.children + extParsed.children

        val proposals = AutonomousTreeLinkerEngine.discoverAutonomousLinks(
            persons = combinedPersons,
            families = combinedFamilies,
            children = combinedChildren
        )
        assertTrue("Expected cross-tree autonomous link proposals", proposals.isNotEmpty())
    }

    @Test
    fun dnaEngine_estimatesFirstCousin_andParsesRawDna() {
        val est = DnaCentimorganEngine.estimateRelationships(865.0)
        assertTrue(est.any { it.relationship.contains("Primo", ignoreCase = true) })

        val summary = DnaCentimorganEngine.parseRawDnaText(DnaCentimorganEngine.SAMPLE_RAW_DNA)
        assertEquals("MyHeritage DNA", summary.providerDetected)
        assertEquals(8, summary.totalSnps)
        assertEquals(5, summary.chromosomesPresent)
    }

    @Test
    fun databaseExport_generatesPostgresSqlAndNeo4jCypherWithPrivacyAndEscaping() {
        val bundle = StarterTreeSeeder.buildStarterData()
        val pWithQuote = bundle.persons.first().copy(biography = "O'Higgins & Sevilla")
        val persons = listOf(pWithQuote) + bundle.persons.drop(1)

        val sql = DatabaseExportEngine.generatePostgresDataSeed(
            persons = persons,
            families = bundle.families,
            children = bundle.children,
            events = bundle.events,
            sources = bundle.sources,
            maskLiving = true
        )
        assertTrue(sql.contains("INSERT INTO persons"))
        assertTrue(sql.contains("O''Higgins & Sevilla"))
        assertTrue(sql.contains("Persona Viva"))
        assertFalse(sql.contains("Carlos Eduardo"))

        val cypher = DatabaseExportEngine.generateNeo4jCypherSeed(
            persons = persons,
            families = bundle.families,
            children = bundle.children,
            maskLiving = true
        )
        assertTrue(cypher.contains("MERGE (p:Person"))
        assertTrue(cypher.contains("[:SPOUSE_OF"))
        assertTrue(cypher.contains("[:PARENT_OF"))
        assertFalse(cypher.contains("Carlos Eduardo"))
    }
}
