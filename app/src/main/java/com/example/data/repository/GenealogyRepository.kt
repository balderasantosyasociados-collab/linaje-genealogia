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
        unionType: UnionType = UnionType.MARRIAGE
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
                val existingFam = allFams.firstOrNull { it.partner1Id == anchorPersonId || it.partner2Id == anchorPersonId }
                val famId = if (existingFam != null) {
                    existingFam.id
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

    suspend fun addSource(source: SourceEntity) {
        dao.upsertSource(source)
        dao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                entityType = "SOURCE",
                entityId = source.id,
                action = "CREATE",
                summary = "Fuente documental '${source.title}' indexada"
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
            p.biography.replace("|", "/").replace("\n", "\\n")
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
            biography = parts[13].replace("\\n", "\n")
        )
    }
}

enum class RelativeAddKind(val labelEs: String) {
    PARENT("Padre / Madre"),
    SPOUSE("Cónyuge / Pareja"),
    CHILD("Hijo / Hija")
}
