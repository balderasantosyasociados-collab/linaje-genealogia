package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface GenealogyDao {
    @Query("SELECT * FROM persons ORDER BY birthYear ASC, givenNames ASC")
    fun observePersons(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM families")
    fun observeFamilies(): Flow<List<FamilyEntity>>

    @Query("SELECT * FROM family_children ORDER BY birthOrder ASC")
    fun observeFamilyChildren(): Flow<List<FamilyChildEntity>>

    @Query("SELECT * FROM events ORDER BY yearApprox ASC")
    fun observeEvents(): Flow<List<EventEntity>>

    @Query("SELECT * FROM sources ORDER BY createdAt DESC")
    fun observeSources(): Flow<List<SourceEntity>>

    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT COUNT(*) FROM persons")
    suspend fun countPersons(): Int

    @Query("SELECT * FROM persons WHERE id = :id LIMIT 1")
    suspend fun getPersonById(id: String): PersonEntity?

    @Query("SELECT * FROM families WHERE id = :id LIMIT 1")
    suspend fun getFamilyById(id: String): FamilyEntity?

    @Query("SELECT * FROM families")
    suspend fun getAllFamiliesSync(): List<FamilyEntity>

    @Query("SELECT * FROM family_children")
    suspend fun getAllFamilyChildrenSync(): List<FamilyChildEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPerson(person: PersonEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPersons(persons: List<PersonEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFamily(family: FamilyEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFamilies(families: List<FamilyEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFamilyChild(link: FamilyChildEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFamilyChildren(links: List<FamilyChildEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvent(event: EventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvents(events: List<EventEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSource(source: SourceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSources(sources: List<SourceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Query("UPDATE audit_logs SET isReverted = 1 WHERE id = :logId")
    suspend fun markAuditReverted(logId: String)

    @Query("DELETE FROM persons WHERE id = :personId")
    suspend fun deletePersonById(personId: String)

    @Query("DELETE FROM family_children WHERE childId = :personId")
    suspend fun deleteChildLinksForPerson(personId: String)

    @Query("UPDATE families SET partner1Id = NULL WHERE partner1Id = :personId")
    suspend fun clearPartner1(personId: String)

    @Query("UPDATE families SET partner2Id = NULL WHERE partner2Id = :personId")
    suspend fun clearPartner2(personId: String)

    @Query("DELETE FROM events WHERE personId = :personId")
    suspend fun deleteEventsForPerson(personId: String)

    @Query("DELETE FROM sources WHERE personId = :personId")
    suspend fun deleteSourcesForPerson(personId: String)

    @Query("DELETE FROM sources WHERE id = :sourceId")
    suspend fun deleteSourceById(sourceId: String)

    @Query("DELETE FROM family_children")
    suspend fun clearAllFamilyChildren()

    @Query("DELETE FROM families")
    suspend fun clearAllFamilies()

    @Query("DELETE FROM events")
    suspend fun clearAllEvents()

    @Query("DELETE FROM sources")
    suspend fun clearAllSources()

    @Query("DELETE FROM persons")
    suspend fun clearAllPersons()

    @Query("DELETE FROM audit_logs")
    suspend fun clearAllAuditLogs()

    @Transaction
    suspend fun replaceEntireTree(
        persons: List<PersonEntity>,
        families: List<FamilyEntity>,
        children: List<FamilyChildEntity>,
        events: List<EventEntity>,
        sources: List<SourceEntity>
    ) {
        clearAllFamilyChildren()
        clearAllFamilies()
        clearAllEvents()
        clearAllSources()
        clearAllPersons()
        upsertPersons(persons)
        upsertFamilies(families)
        upsertFamilyChildren(children)
        upsertEvents(events)
        upsertSources(sources)
    }

    @Transaction
    suspend fun mergeImportedTree(
        persons: List<PersonEntity>,
        families: List<FamilyEntity>,
        children: List<FamilyChildEntity>,
        events: List<EventEntity>,
        sources: List<SourceEntity>
    ) {
        upsertPersons(persons)
        upsertFamilies(families)
        upsertFamilyChildren(children)
        upsertEvents(events)
        upsertSources(sources)
    }
}
