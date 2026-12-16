package com.example.domain.genealogy

import com.example.data.local.ChildRelationType
import com.example.data.local.FamilyChildEntity
import com.example.data.local.FamilyEntity
import com.example.data.local.PersonEntity
import com.example.data.local.UnionType
import kotlin.math.max

data class TreeNodeLayout(
    val person: PersonEntity,
    val generation: Int,
    val xDp: Float,
    val yDp: Float,
    val isRoot: Boolean
)

data class SpouseEdgeLayout(
    val familyId: String,
    val partner1Id: String,
    val partner2Id: String,
    val unionType: UnionType,
    val marriageDate: String
)

data class ParentChildEdgeLayout(
    val familyId: String,
    val parent1Id: String?,
    val parent2Id: String?,
    val childId: String,
    val relationType: ChildRelationType
)

data class FamilyGraphLayout(
    val nodes: List<TreeNodeLayout>,
    val spouseEdges: List<SpouseEdgeLayout>,
    val childEdges: List<ParentChildEdgeLayout>,
    val canvasWidthDp: Float,
    val canvasHeightDp: Float
)

data class FanChartEntry(
    val person: PersonEntity,
    val ringIndex: Int, // 0 = center root, 1 = parents (2), 2 = grandparents (4), 3 = great-grandparents (8)
    val slotIndex: Int,
    val totalSlotsInRing: Int
)

data class KinshipResult(
    val relationshipLabel: String,
    val pathSteps: List<String>,
    val degreesOfSeparation: Int
)

data class ExtendedRelatives(
    val parents: List<Pair<PersonEntity, String>>,
    val spouses: List<Triple<PersonEntity, FamilyEntity, String>>,
    val children: List<Pair<PersonEntity, String>>,
    val siblings: List<Pair<PersonEntity, Boolean>>, // person to isHalfSibling
    val auntsUncles: List<PersonEntity>,
    val grandparents: List<PersonEntity>,
    val cousins: List<PersonEntity>
)

object KinshipGraphEngine {

    const val CARD_WIDTH_DP = 188f
    const val CARD_HEIGHT_DP = 104f
    private const val H_GAP_DP = 36f
    private const val COUPLE_GAP_DP = 28f
    private const val V_GAP_DP = 76f
    private const val PADDING_DP = 64f

    fun buildPedigreeSubset(
        rootId: String,
        persons: List<PersonEntity>,
        families: List<FamilyEntity>,
        children: List<FamilyChildEntity>
    ): FamilyGraphLayout {
        val personMap = persons.associateBy { it.id }
        val keptIds = mutableSetOf<String>()
        val queue = ArrayDeque<Pair<String, Int>>()
        queue.add(rootId to 0)
        keptIds.add(rootId)

        while (queue.isNotEmpty()) {
            val (currId, depth) = queue.removeFirst()
            if (depth >= 4) continue
            val parentFams = children.filter { it.childId == currId }.mapNotNull { link ->
                families.firstOrNull { it.id == link.familyId }
            }
            parentFams.forEach { fam ->
                fam.partner1Id?.let { p1 ->
                    if (p1 in personMap && keptIds.add(p1)) queue.add(p1 to depth + 1)
                }
                fam.partner2Id?.let { p2 ->
                    if (p2 in personMap && keptIds.add(p2)) queue.add(p2 to depth + 1)
                }
            }
        }
        val filteredPersons = persons.filter { it.id in keptIds }
        val filteredFamilies = families.filter {
            (it.partner1Id in keptIds || it.partner2Id in keptIds) &&
                children.any { c -> c.familyId == it.id && c.childId in keptIds }
        }
        val filteredChildren = children.filter { it.childId in keptIds && filteredFamilies.any { f -> f.id == it.familyId } }
        return buildConnectedTreeLayout(rootId, filteredPersons, filteredFamilies, filteredChildren)
    }

    fun buildConnectedTreeLayout(
        rootId: String?,
        persons: List<PersonEntity>,
        families: List<FamilyEntity>,
        children: List<FamilyChildEntity>
    ): FamilyGraphLayout {
        if (persons.isEmpty()) {
            return FamilyGraphLayout(emptyList(), emptyList(), emptyList(), 600f, 400f)
        }
        val personMap = persons.associateBy { it.id }
        val startId = rootId?.takeIf { it in personMap } ?: persons.first().id

        // Assign relative generations via BFS over parent/child/spouse edges
        val genMap = mutableMapOf<String, Int>()
        val queue = ArrayDeque<String>()
        genMap[startId] = 0
        queue.add(startId)

        val childrenByFam = children.groupBy { it.familyId }
        val parentFamsByChild = children.groupBy { it.childId }

        while (queue.isNotEmpty()) {
            val curr = queue.removeFirst()
            val g = genMap[curr] ?: 0

            // Spouses share same generation
            families.filter { it.partner1Id == curr || it.partner2Id == curr }.forEach { fam ->
                val spouse = if (fam.partner1Id == curr) fam.partner2Id else fam.partner1Id
                if (spouse != null && spouse in personMap && spouse !in genMap) {
                    genMap[spouse] = g
                    queue.add(spouse)
                }
                // Children are g + 1
                childrenByFam[fam.id].orEmpty().forEach { link ->
                    if (link.childId in personMap && link.childId !in genMap) {
                        genMap[link.childId] = g + 1
                        queue.add(link.childId)
                    }
                }
            }

            // Parents are g - 1
            parentFamsByChild[curr].orEmpty().forEach { link ->
                val fam = families.firstOrNull { it.id == link.familyId }
                fam?.partner1Id?.let { p1 ->
                    if (p1 in personMap && p1 !in genMap) {
                        genMap[p1] = g - 1
                        queue.add(p1)
                    }
                }
                fam?.partner2Id?.let { p2 ->
                    if (p2 in personMap && p2 !in genMap) {
                        genMap[p2] = g - 1
                        queue.add(p2)
                    }
                }
            }
        }

        // Disconnected individuals fallback
        persons.forEach { p ->
            if (p.id !in genMap) {
                val approxGen = ((p.birthYear ?: 1950) - (personMap[startId]?.birthYear ?: 1950)) / 28
                genMap[p.id] = approxGen
            }
        }

        val minGen = genMap.values.minOrNull() ?: 0
        val normalizedGen = genMap.mapValues { it.value - minGen }

        // Group each generation keeping spouses side-by-side
        val byGen = normalizedGen.entries.groupBy({ it.value }, { it.key }).toSortedMap()
        val placedInRow = mutableMapOf<Int, MutableList<String>>()
        byGen.forEach { (gen, ids) ->
            val ordered = mutableListOf<String>()
            val remaining = ids.toMutableSet()
            // Sort by parent x or birthYear for stable layout
            val sortedIds = ids.sortedBy { personMap[it]?.birthYear ?: 1950 }
            for (pid in sortedIds) {
                if (pid !in remaining) continue
                val spouseIds = families
                    .filter { it.partner1Id == pid || it.partner2Id == pid }
                    .mapNotNull { if (it.partner1Id == pid) it.partner2Id else it.partner1Id }
                    .filter { it in remaining }
                    .distinct()
                if (spouseIds.size >= 2) {
                    // Place first spouse to the left, anchor in center, remaining spouses to the right
                    val firstSpouse = spouseIds.first()
                    ordered.add(firstSpouse)
                    remaining.remove(firstSpouse)
                    ordered.add(pid)
                    remaining.remove(pid)
                    spouseIds.drop(1).forEach { sp ->
                        ordered.add(sp)
                        remaining.remove(sp)
                    }
                } else {
                    ordered.add(pid)
                    remaining.remove(pid)
                    spouseIds.forEach { sp ->
                        ordered.add(sp)
                        remaining.remove(sp)
                    }
                }
            }
            placedInRow[gen] = ordered
        }

        val maxRowWidth = placedInRow.values.maxOfOrNull { row ->
            if (row.isEmpty()) 0f else row.size * CARD_WIDTH_DP + (row.size - 1) * H_GAP_DP
        } ?: CARD_WIDTH_DP

        val canvasWidth = max(720f, maxRowWidth + PADDING_DP * 2)
        val genCount = (placedInRow.keys.maxOrNull() ?: 0) + 1
        val canvasHeight = max(520f, genCount * (CARD_HEIGHT_DP + V_GAP_DP) + PADDING_DP * 2)

        val nodes = mutableListOf<TreeNodeLayout>()
        placedInRow.forEach { (gen, rowIds) ->
            // Calculate row width factoring smaller couple gaps
            var totalW = 0f
            rowIds.forEachIndexed { idx, pid ->
                totalW += CARD_WIDTH_DP
                if (idx < rowIds.lastIndex) {
                    val nextId = rowIds[idx + 1]
                    val areSpouses = families.any {
                        (it.partner1Id == pid && it.partner2Id == nextId) ||
                            (it.partner1Id == nextId && it.partner2Id == pid)
                    }
                    totalW += if (areSpouses) COUPLE_GAP_DP else H_GAP_DP
                }
            }
            var cursorX = (canvasWidth - totalW) / 2f
            val y = PADDING_DP + gen * (CARD_HEIGHT_DP + V_GAP_DP)
            rowIds.forEachIndexed { idx, pid ->
                val p = personMap[pid] ?: return@forEachIndexed
                nodes.add(
                    TreeNodeLayout(
                        person = p,
                        generation = gen,
                        xDp = cursorX,
                        yDp = y,
                        isRoot = p.id == startId
                    )
                )
                cursorX += CARD_WIDTH_DP
                if (idx < rowIds.lastIndex) {
                    val nextId = rowIds[idx + 1]
                    val areSpouses = families.any {
                        (it.partner1Id == pid && it.partner2Id == nextId) ||
                            (it.partner1Id == nextId && it.partner2Id == pid)
                    }
                    cursorX += if (areSpouses) COUPLE_GAP_DP else H_GAP_DP
                }
            }
        }

        val nodeIdSet = nodes.map { it.person.id }.toSet()
        val spouseEdges = families.mapNotNull { f ->
            val p1 = f.partner1Id
            val p2 = f.partner2Id
            if (p1 != null && p2 != null && p1 in nodeIdSet && p2 in nodeIdSet) {
                SpouseEdgeLayout(
                    familyId = f.id,
                    partner1Id = p1,
                    partner2Id = p2,
                    unionType = UnionType.entries.firstOrNull { it.name == f.unionType } ?: UnionType.MARRIAGE,
                    marriageDate = f.marriageDate
                )
            } else null
        }

        val childEdges = children.mapNotNull { link ->
            val fam = families.firstOrNull { it.id == link.familyId } ?: return@mapNotNull null
            if (link.childId !in nodeIdSet) return@mapNotNull null
            val p1 = fam.partner1Id?.takeIf { it in nodeIdSet }
            val p2 = fam.partner2Id?.takeIf { it in nodeIdSet }
            if (p1 == null && p2 == null) return@mapNotNull null
            ParentChildEdgeLayout(
                familyId = fam.id,
                parent1Id = p1,
                parent2Id = p2,
                childId = link.childId,
                relationType = ChildRelationType.entries.firstOrNull { it.name == link.relationshipType }
                    ?: ChildRelationType.BIOLOGICAL
            )
        }

        return FamilyGraphLayout(
            nodes = nodes,
            spouseEdges = spouseEdges,
            childEdges = childEdges,
            canvasWidthDp = canvasWidth,
            canvasHeightDp = canvasHeight
        )
    }

    fun buildFanChartEntries(
        rootId: String,
        persons: List<PersonEntity>,
        families: List<FamilyEntity>,
        children: List<FamilyChildEntity>
    ): List<FanChartEntry> {
        val personMap = persons.associateBy { it.id }
        val root = personMap[rootId] ?: return emptyList()
        val result = mutableListOf<FanChartEntry>()
        result.add(FanChartEntry(root, ringIndex = 0, slotIndex = 0, totalSlotsInRing = 1))

        fun addAncestors(childId: String, ring: Int, slot: Int, totalInRing: Int) {
            if (ring > 3) return
            val link = children.firstOrNull { it.childId == childId } ?: return
            val fam = families.firstOrNull { it.id == link.familyId } ?: return
            fam.partner1Id?.let { p1 ->
                personMap[p1]?.let { parent ->
                    result.add(FanChartEntry(parent, ring, slot * 2, totalInRing))
                    addAncestors(p1, ring + 1, slot * 2, totalInRing * 2)
                }
            }
            fam.partner2Id?.let { p2 ->
                personMap[p2]?.let { parent ->
                    result.add(FanChartEntry(parent, ring, slot * 2 + 1, totalInRing))
                    addAncestors(p2, ring + 1, slot * 2 + 1, totalInRing * 2)
                }
            }
        }
        addAncestors(root.id, ring = 1, slot = 0, totalInRing = 2)
        return result
    }

    /**
     * Graph BFS kinship calculator: "¿Cómo se relaciona Persona A con Persona B?"
     */
    fun calculateKinship(
        personAId: String,
        personBId: String,
        persons: List<PersonEntity>,
        families: List<FamilyEntity>,
        children: List<FamilyChildEntity>
    ): KinshipResult {
        val personMap = persons.associateBy { it.id }
        val a = personMap[personAId] ?: return KinshipResult("Persona no encontrada", emptyList(), 0)
        val b = personMap[personBId] ?: return KinshipResult("Persona no encontrada", emptyList(), 0)
        if (personAId == personBId) return KinshipResult("Misma persona", listOf(a.fullName), 0)

        data class Edge(val toId: String, val type: String) // UP, DOWN, SPOUSE
        val adj = mutableMapOf<String, MutableList<Edge>>()
        fun addEdge(u: String, v: String, type: String) {
            adj.getOrPut(u) { mutableListOf() }.add(Edge(v, type))
        }

        families.forEach { fam ->
            val p1 = fam.partner1Id
            val p2 = fam.partner2Id
            if (p1 != null && p2 != null) {
                addEdge(p1, p2, "SPOUSE")
                addEdge(p2, p1, "SPOUSE")
            }
            children.filter { it.familyId == fam.id }.forEach { link ->
                if (p1 != null) {
                    addEdge(p1, link.childId, "DOWN")
                    addEdge(link.childId, p1, "UP")
                }
                if (p2 != null) {
                    addEdge(p2, link.childId, "DOWN")
                    addEdge(link.childId, p2, "UP")
                }
            }
        }

        val visited = mutableSetOf(personAId)
        val parentStep = mutableMapOf<String, Pair<String, String>>() // node -> (prevNode, edgeType)
        val q = ArrayDeque<String>()
        q.add(personAId)
        var found = false
        while (q.isNotEmpty() && !found) {
            val u = q.removeFirst()
            for (e in adj[u].orEmpty()) {
                if (e.toId !in visited) {
                    visited.add(e.toId)
                    parentStep[e.toId] = u to e.type
                    if (e.toId == personBId) {
                        found = true
                        break
                    }
                    q.add(e.toId)
                }
            }
        }

        if (!found) {
            return KinshipResult(
                relationshipLabel = "Sin vínculo conectado en este árbol",
                pathSteps = listOf("No existe camino en el grafo entre ${a.fullName} y ${b.fullName}."),
                degreesOfSeparation = -1
            )
        }

        val edgeTypes = mutableListOf<String>()
        val nodeIds = mutableListOf<String>()
        var curr = personBId
        nodeIds.add(curr)
        while (curr != personAId) {
            val (prev, type) = parentStep[curr]!!
            edgeTypes.add(type)
            nodeIds.add(prev)
            curr = prev
        }
        edgeTypes.reverse()
        nodeIds.reverse()

        val steps = mutableListOf<String>()
        for (i in edgeTypes.indices) {
            val u = personMap[nodeIds[i]]?.fullName ?: "?"
            val v = personMap[nodeIds[i + 1]]?.fullName ?: "?"
            val verb = when (edgeTypes[i]) {
                "UP" -> "es hijo/a de"
                "DOWN" -> "es padre/madre de"
                else -> "es cónyuge/pareja de"
            }
            steps.add("$u $verb $v")
        }

        val upCount = edgeTypes.count { it == "UP" }
        val downCount = edgeTypes.count { it == "DOWN" }
        val spouseCount = edgeTypes.count { it == "SPOUSE" }

        val label = when {
            spouseCount == 1 && upCount == 0 && downCount == 0 -> "Cónyuge / Pareja"
            spouseCount == 0 && upCount == 1 && downCount == 0 -> "${b.givenNames} es padre/madre de ${a.givenNames}"
            spouseCount == 0 && upCount == 0 && downCount == 1 -> "${b.givenNames} es hijo/a de ${a.givenNames}"
            spouseCount == 0 && upCount == 2 && downCount == 0 -> "${b.givenNames} es abuelo/a de ${a.givenNames}"
            spouseCount == 0 && upCount == 0 && downCount == 2 -> "${b.givenNames} es nieto/a de ${a.givenNames}"
            spouseCount == 0 && upCount == 3 && downCount == 0 -> "${b.givenNames} es bisabuelo/a de ${a.givenNames}"
            spouseCount == 0 && upCount == 0 && downCount == 3 -> "${b.givenNames} es bisnieto/a de ${a.givenNames}"
            spouseCount == 0 && upCount == 1 && downCount == 1 -> "Hermano/a"
            spouseCount == 0 && upCount == 2 && downCount == 1 -> "Tío/a"
            spouseCount == 0 && upCount == 1 && downCount == 2 -> "Sobrino/a"
            spouseCount == 0 && upCount == 2 && downCount == 2 -> "Primo/a hermano/a"
            else -> "Pariente conectado (${edgeTypes.size} grados en grafo)"
        }

        return KinshipResult(label, steps, edgeTypes.size)
    }

    fun resolveExtendedRelatives(
        personId: String,
        persons: List<PersonEntity>,
        families: List<FamilyEntity>,
        children: List<FamilyChildEntity>
    ): ExtendedRelatives {
        val personMap = persons.associateBy { it.id }

        fun parentsOf(targetId: String): List<Pair<PersonEntity, String>> {
            val links = children.filter { it.childId == targetId }
            return links.flatMap { link ->
                val fam = families.firstOrNull { it.id == link.familyId }
                listOfNotNull(fam?.partner1Id, fam?.partner2Id).mapNotNull { pid ->
                    personMap[pid]?.let { it to link.relationshipType }
                }
            }.distinctBy { it.first.id }
        }

        fun siblingsOf(targetId: String): List<Pair<PersonEntity, Boolean>> {
            val myFamIds = children.filter { it.childId == targetId }.map { it.familyId }.toSet()
            val myParentIds = parentsOf(targetId).map { it.first.id }.toSet()
            if (myFamIds.isEmpty() && myParentIds.isEmpty()) return emptyList()

            val fullSibIds = children
                .filter { it.familyId in myFamIds && it.childId != targetId }
                .map { it.childId }
                .toSet()

            val parentFams = families.filter {
                it.partner1Id in myParentIds || it.partner2Id in myParentIds
            }.map { it.id }.toSet()

            val halfSibIds = children
                .filter { it.familyId in parentFams && it.childId != targetId && it.childId !in fullSibIds }
                .map { it.childId }
                .toSet()

            val result = mutableListOf<Pair<PersonEntity, Boolean>>()
            fullSibIds.mapNotNull { personMap[it] }.forEach { result.add(it to false) }
            halfSibIds.mapNotNull { personMap[it] }.forEach { result.add(it to true) }
            return result.distinctBy { it.first.id }
        }

        val myParents = parentsOf(personId)
        val spouseFams = families.filter { it.partner1Id == personId || it.partner2Id == personId }
        val mySpouses = spouseFams.mapNotNull { fam ->
            val spId = if (fam.partner1Id == personId) fam.partner2Id else fam.partner1Id
            val partner = spId?.let { personMap[it] } ?: return@mapNotNull null
            val uLabel = UnionType.entries.firstOrNull { it.name == fam.unionType }?.labelEs ?: "Unión"
            Triple(partner, fam, uLabel)
        }
        val myChildren = spouseFams.flatMap { fam ->
            children.filter { it.familyId == fam.id }.mapNotNull { link ->
                personMap[link.childId]?.let { it to link.relationshipType }
            }
        }.distinctBy { it.first.id }

        val mySiblings = siblingsOf(personId)
        val myGrandparents = myParents.flatMap { (par, _) -> parentsOf(par.id).map { it.first } }
            .distinctBy { it.id }
        val myAuntsUncles = myParents.flatMap { (par, _) -> siblingsOf(par.id).map { it.first } }
            .distinctBy { it.id }
        val myCousins = myAuntsUncles.flatMap { auntUncle ->
            val auFams = families.filter { it.partner1Id == auntUncle.id || it.partner2Id == auntUncle.id }
            auFams.flatMap { fam ->
                children.filter { it.familyId == fam.id }.mapNotNull { personMap[it.childId] }
            }
        }.filter { it.id != personId }.distinctBy { it.id }

        return ExtendedRelatives(
            parents = myParents,
            spouses = mySpouses,
            children = myChildren,
            siblings = mySiblings,
            auntsUncles = myAuntsUncles,
            grandparents = myGrandparents,
            cousins = myCousins
        )
    }
}
