package com.example.data.repository

import android.content.Context
import com.example.data.local.AuditLogEntity
import com.example.data.local.ChildRelationType
import com.example.data.local.EventEntity
import com.example.data.local.FamilyChildEntity
import com.example.data.local.FamilyEntity
import com.example.data.local.GenealogyDao
import com.example.data.local.PersonEntity
import com.example.data.local.PrivacyLevel
import com.example.data.local.SourceEntity
import com.example.data.local.StarterTreeSeeder
import com.example.data.local.UnionType
import com.example.domain.genealogy.GedcomImportResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

class GenealogyRepository(
    private val dao: GenealogyDao,
    private val appContext: Context
) {
    val persons: Flow<List<PersonEntity>> = dao.observePersons()
    val families: Flow<List<FamilyEntity>> = dao.observeFamilies()
    val familyChildren: Flow<List<FamilyChildEntity>> = dao.observeFamilyChildren()
    val events: Flow<List<EventEntity>> = dao.observeEvents()
    val sources: Flow<List<SourceEntity>> = dao.observeSources()
    val auditLogs: Flow<List<AuditLogEntity>> = dao.observeAuditLogs()

    suspend fun ensureSeededIfEmpty() {
        if (dao.countPersons() == 0) {
            val bundle = StarterTreeSeeder.buildStarterData()
            dao.replaceEntireTree(
                persons = bundle.persons,
                families = bundle.families,
                children = bundle.children,
                events = bundle.events,
                sources = bundle.sources
            )
            bundle.logs.forEach { dao.insertAuditLog(it) }
        }
    }

    suspend fun resetStarterTree() {
        val bundle = StarterTreeSeeder.buildStarterData()
        dao.replaceEntireTree(
            persons = bundle.persons,
            families = bundle.families,
            children = bundle.children,
            events = bundle.events,
            sources = bundle.sources
        )
        dao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                entityType = "TREE",
                entityId = "starter",
                action = "RESET",
                summary = "Árbol de ejemplo restaurado (${bundle.persons.size} personas)."
            )
        )
    }

    suspend fun clearAllTreeData() {
        dao.clearAllFamilyChildren()
        dao.clearAllFamilies()
        dao.clearAllEvents()
        dao.clearAllSources()
        dao.clearAllPersons()
        dao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                entityType = "TREE",
                entityId = "all",
                action = "CLEAR",
                summary = "Base local limpiada para nueva importación."
            )
        )
    }

    suspend fun savePerson(person: PersonEntity, isNew: Boolean) {
        val previous = if (isNew) null else dao.getPersonById(person.id)
        dao.upsertPerson(person.copy(updatedAt = System.currentTimeMillis()))
        dao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                entityType = "PERSON",
                entityId = person.id,
                action = if (isNew) "CREATE" else "UPDATE",
                summary = if (isNew) "Añadido ${person.fullName}" else "Actualizado ${person.fullName}",
                previousPayload = previous?.let { serializePerson(it) } ?: "",
                newPayload = serializePerson(person)
            )
        )
    }

    suspend fun addRelative(
        anchorPersonId: String,
        relationKind: RelativeAddKind,
        newPerson: PersonEntity,
        childRelationType: ChildRelationType = ChildRelationType.BIOLOGICAL,
        unionType: UnionType = UnionType.MARRIAGE,
        targetFamilyId: String? = null
    ) {
        val savedPerson = newPerson.copy(id = newPerson.id.ifBlank { "p_${UUID.randomUUID().toString().take(8)}" })
        dao.upsertPerson(savedPerson)

        val allFams = dao.getAllFamiliesSync()
        val allLinks = dao.getAllFamilyChildrenSync()

        when (relationKind) {
            RelativeAddKind.SPOUSE -> {
                val fam = FamilyEntity(
                    id = "f_${UUID.randomUUID().toString().take(8)}",
                    partner1Id = anchorPersonId,
                    partner2Id = savedPerson.id,
                    unionType = unionType.name
                )
                dao.upsertFamily(fam)
            }
            RelativeAddKind.CHILD -> {
                val selectedFam = targetFamilyId?.let { tid -> allFams.firstOrNull { it.id == tid } }
                    ?: allFams.firstOrNull { it.partner1Id == anchorPersonId || it.partner2Id == anchorPersonId }
                val famId = if (selectedFam != null) {
                    selectedFam.id
                } else {
                    val created = FamilyEntity(
                        id = "f_${UUID.randomUUID().toString().take(8)}",
                        partner1Id = anchorPersonId,
                        partner2Id = null,
                        unionType = UnionType.UNKNOWN.name
                    )
                    dao.upsertFamily(created)
                    created.id
                }
                val order = allLinks.count { it.familyId == famId } + 1
                dao.upsertFamilyChild(
                    FamilyChildEntity(
                        familyId = famId,
                        childId = savedPerson.id,
                        relationshipType = childRelationType.name,
                        birthOrder = order
                    )
                )
            }
            RelativeAddKind.PARENT -> {
                val existingChildLink = allLinks.firstOrNull { it.childId == anchorPersonId }
                if (existingChildLink != null) {
                    val fam = dao.getFamilyById(existingChildLink.familyId)
                    if (fam != null && (fam.partner1Id == null || fam.partner2Id == null)) {
                        val updated = if (fam.partner1Id == null) {
                            fam.copy(partner1Id = savedPerson.id)
                        } else {
                            fam.copy(partner2Id = savedPerson.id)
                        }
                        dao.upsertFamily(updated)
                    } else {
                        val newFam = FamilyEntity(
                            id = "f_${UUID.randomUUID().toString().take(8)}",
                            partner1Id = savedPerson.id,
                            partner2Id = null,
                            unionType = UnionType.UNKNOWN.name
                        )
                        dao.upsertFamily(newFam)
                        dao.upsertFamilyChild(
                            FamilyChildEntity(
                                familyId = newFam.id,
                                childId = anchorPersonId,
                                relationshipType = childRelationType.name,
                                birthOrder = 1
                            )
                        )
                    }
                } else {
                    val newFam = FamilyEntity(
                        id = "f_${UUID.randomUUID().toString().take(8)}",
                        partner1Id = savedPerson.id,
                        partner2Id = null,
                        unionType = UnionType.UNKNOWN.name
                    )
                    dao.upsertFamily(newFam)
                    dao.upsertFamilyChild(
                        FamilyChildEntity(
                            familyId = newFam.id,
                            childId = anchorPersonId,
                            relationshipType = childRelationType.name,
                            birthOrder = 1
                        )
                    )
                }
            }
        }

        dao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                entityType = "PERSON",
                entityId = savedPerson.id,
                action = "CREATE",
                summary = "Vinculado ${savedPerson.fullName} (${relationKind.labelEs}) a perfil existente",
                newPayload = serializePerson(savedPerson)
            )
        )
    }

    suspend fun deletePerson(person: PersonEntity) {
        dao.deleteChildLinksForPerson(person.id)
        dao.clearPartner1(person.id)
        dao.clearPartner2(person.id)
        dao.deleteEventsForPerson(person.id)
        dao.deleteSourcesForPerson(person.id)
        dao.deletePersonById(person.id)
        dao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                entityType = "PERSON",
                entityId = person.id,
                action = "DELETE",
                summary = "Eliminado perfil ${person.fullName}",
                previousPayload = serializePerson(person)
            )
        )
    }

    suspend fun addEvent(event: EventEntity) {
        dao.upsertEvent(event)
        dao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                entityType = "EVENT",
                entityId = event.id,
                action = "CREATE",
                summary = "Evento ${event.eventType} (${event.placeNormalized}) añadido"
            )
        )
    }

    suspend fun connectExistingRelative(
        anchorPersonId: String,
        targetPersonId: String,
        relationKind: RelativeAddKind,
        targetFamilyId: String? = null,
        childRelationType: ChildRelationType = ChildRelationType.BIOLOGICAL,
        unionType: UnionType = UnionType.MARRIAGE,
        marriageDate: String = "",
        marriagePlace: String = ""
    ) {
        if (anchorPersonId == targetPersonId) return
        val anchor = dao.getPersonById(anchorPersonId) ?: return
        val target = dao.getPersonById(targetPersonId) ?: return
        val allFams = dao.getAllFamiliesSync()
        val allLinks = dao.getAllFamilyChildrenSync()

        when (relationKind) {
            RelativeAddKind.SPOUSE -> {
                val alreadyExists = allFams.any {
                    (it.partner1Id == anchorPersonId && it.partner2Id == targetPersonId) ||
                        (it.partner1Id == targetPersonId && it.partner2Id == anchorPersonId)
                }
                if (!alreadyExists) {
                    dao.upsertFamily(
                        FamilyEntity(
                            id = "f_${UUID.randomUUID().toString().take(8)}",
                            partner1Id = anchorPersonId,
                            partner2Id = targetPersonId,
                            unionType = unionType.name,
                            marriageDate = marriageDate.trim(),
                            marriagePlace = marriagePlace.trim()
                        )
                    )
                }
            }
            RelativeAddKind.CHILD -> {
                val chosenFam = targetFamilyId?.let { tid -> allFams.firstOrNull { it.id == tid } }
                    ?: allFams.firstOrNull { it.partner1Id == anchorPersonId || it.partner2Id == anchorPersonId }
                val famId = chosenFam?.id ?: run {
                    val f = FamilyEntity(
                        id = "f_${UUID.randomUUID().toString().take(8)}",
                        partner1Id = anchorPersonId,
                        unionType = UnionType.UNKNOWN.name
                    )
                    dao.upsertFamily(f)
                    f.id
                }
                val order = allLinks.count { it.familyId == famId } + 1
                dao.upsertFamilyChild(
                    FamilyChildEntity(
                        familyId = famId,
                        childId = targetPersonId,
                        relationshipType = childRelationType.name,
                        birthOrder = order
                    )
                )
            }
            RelativeAddKind.PARENT -> {
                val existingChildLink = allLinks.firstOrNull { it.childId == anchorPersonId }
                if (existingChildLink != null) {
                    val fam = dao.getFamilyById(existingChildLink.familyId)
                    if (fam != null && (fam.partner1Id == null || fam.partner2Id == null) &&
                        fam.partner1Id != targetPersonId && fam.partner2Id != targetPersonId
                    ) {
                        val updated = if (fam.partner1Id == null) fam.copy(partner1Id = targetPersonId) else fam.copy(partner2Id = targetPersonId)
                        dao.upsertFamily(updated)
                    } else {
                        val f = FamilyEntity(id = "f_${UUID.randomUUID().toString().take(8)}", partner1Id = targetPersonId, unionType = UnionType.UNKNOWN.name)
                        dao.upsertFamily(f)
                        dao.upsertFamilyChild(FamilyChildEntity(f.id, anchorPersonId, childRelationType.name, 1))
                    }
                } else {
                    val f = FamilyEntity(id = "f_${UUID.randomUUID().toString().take(8)}", partner1Id = targetPersonId, unionType = UnionType.UNKNOWN.name)
                    dao.upsertFamily(f)
                    dao.upsertFamilyChild(FamilyChildEntity(f.id, anchorPersonId, childRelationType.name, 1))
                }
            }
        }

        dao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                entityType = "FAMILY_LINK",
                entityId = target.id,
                action = "CONNECT",
                summary = "Conectado ${target.fullName} como ${relationKind.labelEs} de ${anchor.fullName}"
            )
        )
    }

    suspend fun updateFamilyUnion(
        familyId: String,
        unionType: UnionType,
        marriageDate: String,
        marriagePlace: String
    ) {
        val fam = dao.getFamilyById(familyId) ?: return
        dao.upsertFamily(
            fam.copy(
                unionType = unionType.name,
                marriageDate = marriageDate.trim(),
                marriagePlace = marriagePlace.trim()
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                entityType = "FAMILY",
                entityId = familyId,
                action = "UPDATE",
                summary = "Actualizada unión (${unionType.labelEs} · ${marriageDate.ifBlank { "s/f" }})"
            )
        )
    }

    suspend fun createBranch(branchTitle: String, rootPerson: PersonEntity) {
        val cleaned = branchTitle.trim().ifBlank { "Nueva Rama" }
        val entity = rootPerson.copy(treeOrigin = cleaned, updatedAt = System.currentTimeMillis())
        dao.upsertPerson(entity)
        dao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                entityType = "PERSON",
                entityId = entity.id,
                action = "CREATE",
                summary = "Creada rama '$cleaned' con raíz ${entity.fullName}",
                newPayload = serializePerson(entity)
            )
        )
    }

    suspend fun addSource(source: SourceEntity) {
        dao.upsertSource(source)
        dao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                entityType = "SOURCE",
                entityId = source.id,
                action = "CREATE",
                summary = "Archivo / historia '${source.title}' guardado"
            )
        )
    }

    suspend fun updateSource(source: SourceEntity) {
        dao.upsertSource(source)
        dao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                entityType = "SOURCE",
                entityId = source.id,
                action = "UPDATE",
                summary = "Editado registro '${source.title}'"
            )
        )
    }

    suspend fun deleteSource(source: SourceEntity) {
        dao.deleteSourceById(source.id)
        dao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                entityType = "SOURCE",
                entityId = source.id,
                action = "DELETE",
                summary = "Eliminado registro documental '${source.title}'"
            )
        )
    }

    suspend fun importGedcomResult(result: GedcomImportResult, replaceExisting: Boolean) {
        if (replaceExisting) {
            dao.replaceEntireTree(
                persons = result.persons,
                families = result.families,
                children = result.children,
                events = result.events,
                sources = result.sources
            )
        } else {
            dao.mergeImportedTree(
                persons = result.persons,
                families = result.families,
                children = result.children,
                events = result.events,
                sources = result.sources
            )
        }
        dao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                entityType = "GEDCOM_IMPORT",
                entityId = "gedcom_${System.currentTimeMillis()}",
                action = if (replaceExisting) "REPLACE_IMPORT" else "MERGE_IMPORT",
                summary = "Importación GEDCOM: ${result.persons.size} personas, ${result.families.size} familias, ${result.events.size} eventos."
            )
        )
    }

    suspend fun mergeDuplicates(keep: PersonEntity, duplicate: PersonEntity) {
        val merged = keep.copy(
            birthDateDisplay = keep.birthDateDisplay.ifBlank { duplicate.birthDateDisplay },
            birthYear = keep.birthYear ?: duplicate.birthYear,
            birthPlace = keep.birthPlace.ifBlank { duplicate.birthPlace },
            deathDateDisplay = keep.deathDateDisplay.ifBlank { duplicate.deathDateDisplay },
            deathYear = keep.deathYear ?: duplicate.deathYear,
            deathPlace = keep.deathPlace.ifBlank { duplicate.deathPlace },
            biography = listOf(keep.biography, duplicate.biography)
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString("\n"),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertPerson(merged)
        dao.deleteChildLinksForPerson(duplicate.id)
        dao.clearPartner1(duplicate.id)
        dao.clearPartner2(duplicate.id)
        dao.deletePersonById(duplicate.id)
        dao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                entityType = "PERSON",
                entityId = keep.id,
                action = "MERGE",
                summary = "Fusionado '${duplicate.fullName}' dentro de '${keep.fullName}'",
                previousPayload = serializePerson(duplicate)
            )
        )
    }

    suspend fun executeAutonomousLink(
        proposal: com.example.domain.genealogy.AutonomousLinkProposal
    ): Boolean {
        val a = dao.getPersonById(proposal.personA.id) ?: return false
        val b = dao.getPersonById(proposal.personB.id) ?: return false

        when (proposal.kind) {
            com.example.domain.genealogy.AutonomousLinkKind.MERGE_SAME_PERSON -> {
                val enriched = a.copy(
                    birthDateDisplay = a.birthDateDisplay.ifBlank { b.birthDateDisplay },
                    birthYear = a.birthYear ?: b.birthYear,
                    birthPlace = a.birthPlace.ifBlank { b.birthPlace },
                    deathDateDisplay = a.deathDateDisplay.ifBlank { b.deathDateDisplay },
                    deathYear = a.deathYear ?: b.deathYear,
                    deathPlace = a.deathPlace.ifBlank { b.deathPlace },
                    nationality = a.nationality.ifBlank { b.nationality },
                    currentAddress = a.currentAddress.ifBlank { b.currentAddress },
                    residenceLocation = a.residenceLocation.ifBlank { b.residenceLocation },
                    socialLinks = listOf(a.socialLinks, b.socialLinks).filter { it.isNotBlank() }.distinct().joinToString("\n"),
                    biography = listOf(a.biography, b.biography).filter { it.isNotBlank() }.distinct().joinToString("\n"),
                    updatedAt = System.currentTimeMillis()
                )
                // Rewire any families/children referencing b -> a before removing b
                val allFams = dao.getAllFamiliesSync()
                allFams.forEach { fam ->
                    if (fam.partner1Id == b.id || fam.partner2Id == b.id) {
                        dao.upsertFamily(
                            fam.copy(
                                partner1Id = if (fam.partner1Id == b.id) a.id else fam.partner1Id,
                                partner2Id = if (fam.partner2Id == b.id) a.id else fam.partner2Id
                            )
                        )
                    }
                }
                val allChildren = dao.getAllFamilyChildrenSync()
                allChildren.filter { it.childId == b.id }.forEach { link ->
                    dao.upsertFamilyChild(link.copy(childId = a.id))
                }
                dao.upsertPerson(enriched)
                dao.deleteChildLinksForPerson(b.id)
                dao.deletePersonById(b.id)
                dao.insertAuditLog(
                    AuditLogEntity(
                        id = "aud_${UUID.randomUUID().toString().take(8)}",
                        entityType = "PERSON",
                        entityId = a.id,
                        action = "AUTO_MERGE",
                        summary = "Enlace autónomo fusionó '${b.fullName}' (${b.treeOrigin}) con '${a.fullName}' (${a.treeOrigin})",
                        previousPayload = serializePerson(b),
                        newPayload = serializePerson(enriched)
                    )
                )
                return true
            }
            com.example.domain.genealogy.AutonomousLinkKind.LINK_SPOUSE -> {
                connectExistingRelative(
                    anchorPersonId = a.id,
                    targetPersonId = b.id,
                    relationKind = RelativeAddKind.SPOUSE,
                    unionType = UnionType.MARRIAGE
                )
                return true
            }
            com.example.domain.genealogy.AutonomousLinkKind.LINK_PARENT_CHILD -> {
                // proposal.personA is older parent, proposal.personB is younger child
                connectExistingRelative(
                    anchorPersonId = b.id,
                    targetPersonId = a.id,
                    relationKind = RelativeAddKind.PARENT
                )
                return true
            }
            com.example.domain.genealogy.AutonomousLinkKind.LINK_SIBLING_PARENTAGE -> {
                // Attach b to the same parental family as a
                val parentLink = dao.getAllFamilyChildrenSync().firstOrNull { it.childId == a.id } ?: return false
                dao.upsertFamilyChild(
                    FamilyChildEntity(
                        familyId = parentLink.familyId,
                        childId = b.id,
                        relationshipType = ChildRelationType.BIOLOGICAL.name,
                        birthOrder = dao.getAllFamilyChildrenSync().count { it.familyId == parentLink.familyId } + 1
                    )
                )
                dao.insertAuditLog(
                    AuditLogEntity(
                        id = "aud_${UUID.randomUUID().toString().take(8)}",
                        entityType = "FAMILY_LINK",
                        entityId = b.id,
                        action = "AUTO_SIBLING",
                        summary = "Enlace autónomo vinculó a '${b.fullName}' como hermano/a de '${a.fullName}'"
                    )
                )
                return true
            }
        }
    }

    suspend fun executeAutoConnectBatch(
        proposals: List<com.example.domain.genealogy.AutonomousLinkProposal>,
        minConfidence: Int = 75
    ): Int {
        var applied = 0
        for (proposal in proposals) {
            if (proposal.confidence >= minConfidence) {
                if (executeAutonomousLink(proposal)) {
                    applied++
                }
            }
        }
        return applied
    }

    suspend fun revertAuditLog(log: AuditLogEntity): Boolean {
        if (log.isReverted) return false
        return when {
            log.entityType == "PERSON" && (log.action == "UPDATE" || log.action == "DELETE") && log.previousPayload.isNotBlank() -> {
                val restored = deserializePerson(log.previousPayload) ?: return false
                dao.upsertPerson(restored.copy(updatedAt = System.currentTimeMillis()))
                dao.markAuditReverted(log.id)
                dao.insertAuditLog(
                    AuditLogEntity(
                        id = "aud_${UUID.randomUUID().toString().take(8)}",
                        entityType = "PERSON",
                        entityId = restored.id,
                        action = "REVERT",
                        summary = "Revertido cambio sobre ${restored.fullName}"
                    )
                )
                true
            }
            log.entityType == "PERSON" && log.action == "CREATE" -> {
                val existing = dao.getPersonById(log.entityId) ?: return false
                dao.deleteChildLinksForPerson(existing.id)
                dao.clearPartner1(existing.id)
                dao.clearPartner2(existing.id)
                dao.deletePersonById(existing.id)
                dao.markAuditReverted(log.id)
                dao.insertAuditLog(
                    AuditLogEntity(
                        id = "aud_${UUID.randomUUID().toString().take(8)}",
                        entityType = "PERSON",
                        entityId = existing.id,
                        action = "REVERT",
                        summary = "Revertida creación de ${existing.fullName}"
                    )
                )
                true
            }
            else -> false
        }
    }

    suspend fun loadSchemaAsset(fileName: String): String = withContext(Dispatchers.IO) {
        runCatching {
            appContext.assets.open("schemas/$fileName").bufferedReader().use { it.readText() }
        }.getOrElse { "No se pudo leer el esquema $fileName" }
    }

    private fun serializePerson(p: PersonEntity): String {
        return listOf(
            p.id,
            p.gedcomXref,
            p.givenNames.replace("|", "/"),
            p.surnames.replace("|", "/"),
            p.sex,
            p.isLiving.toString(),
            p.privacyLevel,
            p.birthDateDisplay.replace("|", "/"),
            p.birthYear?.toString() ?: "",
            p.birthPlace.replace("|", "/"),
            p.deathDateDisplay.replace("|", "/"),
            p.deathYear?.toString() ?: "",
            p.deathPlace.replace("|", "/"),
            p.biography.replace("|", "/").replace("\n", "\\n"),
            p.nationality.replace("|", "/"),
            p.currentAddress.replace("|", "/"),
            p.residenceLocation.replace("|", "/"),
            p.socialLinks.replace("|", "/").replace("\n", "\\n"),
            p.treeOrigin.replace("|", "/")
        ).joinToString("|")
    }

    private fun deserializePerson(raw: String): PersonEntity? {
        val parts = raw.split("|")
        if (parts.size < 14) return null
        return PersonEntity(
            id = parts[0],
            gedcomXref = parts[1],
            givenNames = parts[2],
            surnames = parts[3],
            sex = parts[4],
            isLiving = parts[5].toBooleanStrictOrNull() ?: false,
            privacyLevel = parts[6].ifBlank { PrivacyLevel.PUBLIC.name },
            birthDateDisplay = parts[7],
            birthYear = parts[8].toIntOrNull(),
            birthPlace = parts[9],
            deathDateDisplay = parts[10],
            deathYear = parts[11].toIntOrNull(),
            deathPlace = parts[12],
            biography = parts[13].replace("\\n", "\n"),
            nationality = parts.getOrNull(14) ?: "",
            currentAddress = parts.getOrNull(15) ?: "",
            residenceLocation = parts.getOrNull(16) ?: "",
            socialLinks = (parts.getOrNull(17) ?: "").replace("\\n", "\n"),
            treeOrigin = parts.getOrNull(18)?.ifBlank { "Linaje Local" } ?: "Linaje Local"
        )
    }
}

enum class RelativeAddKind(val labelEs: String) {
    PARENT("Padre / Madre"),
    SPOUSE("Cónyuge / Pareja"),
    CHILD("Hijo / Hija")
}
