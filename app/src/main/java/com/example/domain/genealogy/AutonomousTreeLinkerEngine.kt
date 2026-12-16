package com.example.domain.genealogy

import com.example.data.local.FamilyChildEntity
import com.example.data.local.FamilyEntity
import com.example.data.local.PersonEntity
import kotlin.math.abs

data class TreeBranchSummary(
    val branchName: String,
    val personCount: Int,
    val sampleMembers: List<String>,
    val anchorPersonId: String?
)

data class ExternalTreeCatalogItem(
    val id: String,
    val title: String,
    val region: String,
    val summary: String,
    val gedcomPayload: String
)

enum class AutonomousLinkKind(val labelEs: String) {
    MERGE_SAME_PERSON("Fusionar coincidencia exacta entre árboles"),
    LINK_SPOUSE("Conectar unión / cónyuge entre ramas"),
    LINK_PARENT_CHILD("Conectar padre/madre e hijo entre ramas"),
    LINK_SIBLING_PARENTAGE("Vincular hermanos al mismo tronco familiar")
}

data class AutonomousLinkProposal(
    val id: String,
    val kind: AutonomousLinkKind,
    val personA: PersonEntity,
    val personB: PersonEntity,
    val confidence: Int,
    val reason: String,
    val branchA: String,
    val branchB: String
)

object AutonomousTreeLinkerEngine {

    val SAMPLE_EXTERNAL_TREES: List<ExternalTreeCatalogItem> = listOf(
        ExternalTreeCatalogItem(
            id = "ext_cibao_1890",
            title = "Archivo Cibao 1890–1960 (MyHeritage)",
            region = "Santiago / La Vega, Rep. Dominicana",
            summary = "Contiene registros parroquiales Baldera, Valdera y Peña del Cibao con enlaces listos para cruzar.",
            gedcomPayload = """
                0 HEAD
                1 SOUR ArchivoCibao
                1 GEDC
                2 VERS 5.5.1
                0 @I901@ INDI
                1 NAME Mateo /Valdera/
                1 SEX M
                1 BIRT
                2 DATE 1896
                2 PLAC Santiago, República Dominicana
                1 DEAT
                2 DATE 1972
                2 PLAC La Vega, República Dominicana
                0 @I902@ INDI
                1 NAME Lucía /Valdera/
                1 SEX F
                1 BIRT
                2 DATE 1957
                2 PLAC Santiago de los Caballeros, República Dominicana
                0 @I903@ INDI
                1 NAME Ramón Ernesto /Peña/
                1 SEX M
                1 BIRT
                2 DATE 1902
                2 PLAC Moca, República Dominicana
                1 DEAT
                2 DATE 1978
                2 PLAC Santiago, República Dominicana
                0 @I904@ INDI
                1 NAME Altagracia /Baldera/
                1 SEX F
                1 BIRT
                2 DATE 1927
                2 PLAC La Vega, República Dominicana
                1 DEAT
                2 DATE 2003
                2 PLAC Santiago, República Dominicana
                0 @F901@ FAM
                1 HUSB @I901@
                1 CHIL @I904@
                0 TRLR
            """.trimIndent()
        ),
        ExternalTreeCatalogItem(
            id = "ext_madrid_santos",
            title = "Rama Santos-Rojas Madrid (FamilySearch)",
            region = "Madrid / Sevilla, España",
            summary = "Rama española de los apellidos Santos y De León con vínculos emigratorios hacia el Caribe.",
            gedcomPayload = """
                0 HEAD
                1 SOUR FamilySearchMadrid
                0 @I951@ INDI
                1 NAME Fernando /Santos/
                1 SEX M
                1 BIRT
                2 DATE 1900
                2 PLAC Madrid, España
                1 DEAT
                2 DATE 1974
                2 PLAC Santo Domingo, República Dominicana
                0 @I952@ INDI
                1 NAME Beatriz /De León/
                1 SEX F
                1 BIRT
                2 DATE 1905
                2 PLAC Sevilla, España
                1 DEAT
                2 DATE 1982
                2 PLAC Madrid, España
                0 @F951@ FAM
                1 HUSB @I951@
                1 WIFE @I952@
                0 TRLR
            """.trimIndent()
        )
    )

    fun discoverTreeBranches(persons: List<PersonEntity>): List<TreeBranchSummary> {
        return persons
            .groupBy { it.treeOrigin.ifBlank { "Linaje Local" } }
            .entries
            .map { (branch, members) ->
                val anchor = members.minByOrNull { it.birthYear ?: 9999 }?.id ?: members.firstOrNull()?.id
                TreeBranchSummary(
                    branchName = branch,
                    personCount = members.size,
                    sampleMembers = members.take(3).map { it.fullName },
                    anchorPersonId = anchor
                )
            }
            .sortedByDescending { it.personCount }
    }

    fun discoverAutonomousLinks(
        persons: List<PersonEntity>,
        families: List<FamilyEntity>,
        children: List<FamilyChildEntity>
    ): List<AutonomousLinkProposal> {
        if (persons.size < 2) return emptyList()

        val spousePairs = mutableSetOf<Pair<String, String>>()
        families.forEach { f ->
            val p1 = f.partner1Id
            val p2 = f.partner2Id
            if (p1 != null && p2 != null) {
                spousePairs.add(p1 to p2)
                spousePairs.add(p2 to p1)
            }
        }

        val parentChildPairs = mutableSetOf<Pair<String, String>>()
        val parentIdsByChild = mutableMapOf<String, MutableSet<String>>()
        children.forEach { link ->
            val fam = families.firstOrNull { it.id == link.familyId } ?: return@forEach
            listOfNotNull(fam.partner1Id, fam.partner2Id).forEach { pid ->
                parentChildPairs.add(pid to link.childId)
                parentChildPairs.add(link.childId to pid)
                parentIdsByChild.getOrPut(link.childId) { mutableSetOf() }.add(pid)
            }
        }

        val proposals = mutableListOf<AutonomousLinkProposal>()
        val seenKeys = mutableSetOf<String>()

        for (i in persons.indices) {
            for (j in (i + 1) until persons.size) {
                val a = persons[i]
                val b = persons[j]
                val differentBranch = a.treeOrigin != b.treeOrigin

                // 1. Check cross-branch same person (phonetic + birthYear + place)
                val sPhoneticSame = PhoneticSearchEngine.spanishPhonetic(a.surnames) ==
                    PhoneticSearchEngine.spanishPhonetic(b.surnames)
                val givenFirstA = a.givenNames.split(" ").firstOrNull().orEmpty()
                val givenFirstB = b.givenNames.split(" ").firstOrNull().orEmpty()
                val gPhoneticSame = givenFirstA.isNotBlank() &&
                    PhoneticSearchEngine.spanishPhonetic(givenFirstA) == PhoneticSearchEngine.spanishPhonetic(givenFirstB)
                val birthClose = a.birthYear != null && b.birthYear != null && abs(a.birthYear - b.birthYear) <= 4
                val placeSimilar = a.birthPlace.isNotBlank() && b.birthPlace.isNotBlank() &&
                    PhoneticSearchEngine.levenshteinSimilarity(a.birthPlace, b.birthPlace) >= 0.45

                if (differentBranch && sPhoneticSame && gPhoneticSame && (birthClose || placeSimilar)) {
                    val conf = (72 + (if (birthClose) 18 else 0) + (if (placeSimilar) 8 else 0)).coerceAtMost(98)
                    val key = "merge_${minOf(a.id, b.id)}_${maxOf(a.id, b.id)}"
                    if (seenKeys.add(key)) {
                        proposals.add(
                            AutonomousLinkProposal(
                                id = key,
                                kind = AutonomousLinkKind.MERGE_SAME_PERSON,
                                personA = a,
                                personB = b,
                                confidence = conf,
                                reason = "Mismo individuo detectado entre '${a.treeOrigin}' y '${b.treeOrigin}' (fonética + nacimiento).",
                                branchA = a.treeOrigin,
                                branchB = b.treeOrigin
                            )
                        )
                    }
                    continue
                }

                // Skip already directly connected pairs for parent/spouse links
                if ((a.id to b.id) in spousePairs || (a.id to b.id) in parentChildPairs) continue

                // 2. Check cross-branch or unlinked generational Parent -> Child link
                if (a.birthYear != null && b.birthYear != null) {
                    val ageDiff = b.birthYear - a.birthYear
                    val (older, younger) = if (ageDiff in 17..48) a to b else if (-ageDiff in 17..48) b to a else null to null
                    if (older != null && younger != null) {
                        val sharedSurname = younger.surnames.split(" ").any { tok ->
                            tok.length >= 3 && older.surnames.split(" ").any { ot ->
                                PhoneticSearchEngine.spanishPhonetic(tok) == PhoneticSearchEngine.spanishPhonetic(ot)
                            }
                        }
                        val youngerHasFewParents = (parentIdsByChild[younger.id]?.size ?: 0) < 2
                        val sameOriginArea = older.birthPlace.substringAfterLast(",").trim().equals(
                            younger.birthPlace.substringAfterLast(",").trim(),
                            ignoreCase = true
                        ) || (older.nationality.isNotBlank() && older.nationality.equals(younger.nationality, true))

                        if (sharedSurname && youngerHasFewParents && (differentBranch || sameOriginArea)) {
                            val conf = (68 + (if (differentBranch) 12 else 6) + (if (sameOriginArea) 10 else 0)).coerceAtMost(94)
                            val key = "parent_${older.id}_${younger.id}"
                            if (seenKeys.add(key)) {
                                proposals.add(
                                    AutonomousLinkProposal(
                                        id = key,
                                        kind = AutonomousLinkKind.LINK_PARENT_CHILD,
                                        personA = older,
                                        personB = younger,
                                        confidence = conf,
                                        reason = "${older.fullName} (n. ${older.birthYear}) comparte apellido y brecha generacional con ${younger.fullName} (n. ${younger.birthYear}).",
                                        branchA = older.treeOrigin,
                                        branchB = younger.treeOrigin
                                    )
                                )
                            }
                        }
                    }
                }

                // 3. Detect unlinked siblings in close years without parents, or potential couple sharing unlinked surname/location
                val aParents = parentIdsByChild[a.id].orEmpty()
                val bParents = parentIdsByChild[b.id].orEmpty()
                if (differentBranch && aParents.isNotEmpty() && bParents.isEmpty() &&
                    sPhoneticSame && a.birthYear != null && b.birthYear != null && abs(a.birthYear - b.birthYear) <= 14
                ) {
                    val key = "sib_${a.id}_${b.id}"
                    if (seenKeys.add(key)) {
                        proposals.add(
                            AutonomousLinkProposal(
                                id = key,
                                kind = AutonomousLinkKind.LINK_SIBLING_PARENTAGE,
                                personA = a,
                                personB = b,
                                confidence = 78,
                                reason = "${b.givenNames} (${b.treeOrigin}) coincide en apellido y época con ${a.fullName}; puede vincularse como hermano/a.",
                                branchA = a.treeOrigin,
                                branchB = b.treeOrigin
                            )
                        )
                    }
                }
            }
        }

        return proposals.sortedByDescending { it.confidence }
    }
}
