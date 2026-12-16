package com.example.domain.genealogy

import com.example.data.local.ChildRelationType
import com.example.data.local.EventEntity
import com.example.data.local.FamilyChildEntity
import com.example.data.local.FamilyEntity
import com.example.data.local.PersonEntity
import com.example.data.local.PrivacyLevel
import com.example.data.local.SourceEntity
import com.example.data.local.UnionType

object DatabaseExportEngine {

    private fun sqlEscape(v: String): String = "'" + v.replace("'", "''") + "'"

    fun generatePostgresDataSeed(
        persons: List<PersonEntity>,
        families: List<FamilyEntity>,
        children: List<FamilyChildEntity>,
        events: List<EventEntity>,
        sources: List<SourceEntity>,
        maskLiving: Boolean
    ): String {
        val sb = StringBuilder()
        sb.appendLine("-- ===========================================================================")
        sb.appendLine("-- LINAJE DATA MIGRATION -> POSTGRESQL 16 (Generado desde el árbol actual)")
        sb.appendLine("-- ===========================================================================")
        sb.appendLine("BEGIN;")
        sb.appendLine()
        sb.appendLine("INSERT INTO trees (id, owner_user_id, title, source_system)")
        sb.appendLine("VALUES ('00000000-0000-4000-8000-000000000001', '00000000-0000-4000-8000-000000000099', 'Linaje Migrado', 'LINAJE_ANDROID')")
        sb.appendLine("ON CONFLICT (id) DO NOTHING;")
        sb.appendLine()

        val pUuid = persons.mapIndexed { idx, p ->
            p.id to "10000000-0000-4000-8000-${(idx + 1).toString().padStart(12, '0')}"
        }.toMap()

        val fUuid = families.mapIndexed { idx, f ->
            f.id to "20000000-0000-4000-8000-${(idx + 1).toString().padStart(12, '0')}"
        }.toMap()

        persons.forEach { p ->
            val uid = pUuid[p.id] ?: return@forEach
            val masked = maskLiving && (p.isLiving || p.privacyLevel == PrivacyLevel.PRIVATE_LIVING.name)
            val given = if (masked) "Persona Viva" else p.givenNames
            val surn = if (masked) "Privado" else p.surnames
            val sexCode = when (p.sex) {
                "MALE" -> "M"
                "FEMALE" -> "F"
                "OTHER" -> "X"
                else -> "U"
            }
            val priv = if (p.isLiving) "PRIVATE_LIVING" else "PUBLIC"
            val nat = if (masked) "NULL" else sqlEscape(p.nationality)
            val addr = if (masked) "NULL" else sqlEscape(p.currentAddress)
            val loc = if (masked) "NULL" else sqlEscape(p.residenceLocation)
            val soc = if (masked) "NULL" else sqlEscape(p.socialLinks)
            val notes = if (masked) "NULL" else sqlEscape(p.biography)
            sb.appendLine(
                "INSERT INTO persons (id, tree_id, gedcom_xref, given_names, surnames, sex, is_living, privacy_level, nationality, current_address, residence_location, social_links, biography_notes) " +
                    "VALUES ('$uid', '00000000-0000-4000-8000-000000000001', ${sqlEscape(p.gedcomXref)}, ${sqlEscape(given)}, ${sqlEscape(surn)}, '$sexCode', ${p.isLiving}, '$priv', $nat, $addr, $loc, $soc, $notes) ON CONFLICT (id) DO NOTHING;"
            )
        }
        sb.appendLine()

        families.forEach { f ->
            val fid = fUuid[f.id] ?: return@forEach
            val p1 = f.partner1Id?.let { pUuid[it] }?.let { "'$it'" } ?: "NULL"
            val p2 = f.partner2Id?.let { pUuid[it] }?.let { "'$it'" } ?: "NULL"
            val uType = when (f.unionType) {
                UnionType.DIVORCED.name -> "DIVORCED"
                UnionType.COMMON_LAW.name -> "COMMON_LAW"
                UnionType.CIVIL_UNION.name -> "CIVIL_UNION"
                else -> "MARRIAGE"
            }
            sb.appendLine(
                "INSERT INTO families (id, tree_id, gedcom_xref, partner1_id, partner2_id, union_type, marriage_date, marriage_place) " +
                    "VALUES ('$fid', '00000000-0000-4000-8000-000000000001', ${sqlEscape(f.gedcomXref)}, $p1, $p2, '$uType', ${sqlEscape(f.marriageDate)}, ${sqlEscape(f.marriagePlace)}) ON CONFLICT (id) DO NOTHING;"
            )
        }
        sb.appendLine()

        children.forEach { c ->
            val fid = fUuid[c.familyId] ?: return@forEach
            val cid = pUuid[c.childId] ?: return@forEach
            val rel = when (c.relationshipType) {
                ChildRelationType.ADOPTED.name -> "ADOPTED"
                ChildRelationType.FOSTER.name -> "FOSTER"
                ChildRelationType.STEP.name -> "STEP"
                else -> "BIOLOGICAL"
            }
            sb.appendLine(
                "INSERT INTO family_children (family_id, child_id, relationship_type, birth_order) " +
                    "VALUES ('$fid', '$cid', '$rel', ${c.birthOrder}) ON CONFLICT DO NOTHING;"
            )
        }
        sb.appendLine()

        events.forEachIndexed { idx, e ->
            val pid = pUuid[e.personId] ?: return@forEachIndexed
            val eid = "30000000-0000-4000-8000-${(idx + 1).toString().padStart(12, '0')}"
            val lat = e.latitude?.toString() ?: "NULL"
            val lon = e.longitude?.toString() ?: "NULL"
            val yr = e.yearApprox?.toString() ?: "NULL"
            sb.appendLine(
                "INSERT INTO events (id, tree_id, person_id, event_type, date_raw, year_approx, is_approximate, place_raw, place_normalized, latitude, longitude, description) " +
                    "VALUES ('$eid', '00000000-0000-4000-8000-000000000001', '$pid', '${e.eventType}', ${sqlEscape(e.dateDisplay)}, $yr, ${e.isApproximate}, ${sqlEscape(e.placeNormalized)}, ${sqlEscape(e.placeNormalized)}, $lat, $lon, ${sqlEscape(e.description)}) ON CONFLICT (id) DO NOTHING;"
            )
        }
        sb.appendLine()

        sources.forEachIndexed { idx, s ->
            val sid = "40000000-0000-4000-8000-${(idx + 1).toString().padStart(12, '0')}"
            sb.appendLine(
                "INSERT INTO sources (id, tree_id, title, repository_name, citation_text, document_type, media_kind, external_url, story_text, ocr_text) " +
                    "VALUES ('$sid', '00000000-0000-4000-8000-000000000001', ${sqlEscape(s.title)}, ${sqlEscape(s.repositoryName)}, ${sqlEscape(s.citationText)}, ${sqlEscape(s.documentType)}, ${sqlEscape(s.mediaKind)}, ${sqlEscape(s.externalUrl)}, ${sqlEscape(s.storyText)}, ${sqlEscape(s.ocrExtractedText)}) ON CONFLICT (id) DO NOTHING;"
            )
        }

        sb.appendLine()
        sb.appendLine("COMMIT;")
        return sb.toString()
    }

    fun generateNeo4jCypherSeed(
        persons: List<PersonEntity>,
        families: List<FamilyEntity>,
        children: List<FamilyChildEntity>,
        maskLiving: Boolean
    ): String {
        val sb = StringBuilder()
        sb.appendLine("// ===========================================================================")
        sb.appendLine("// LINAJE DATA MIGRATION -> NEO4J 5.x CYPHER")
        sb.appendLine("// ===========================================================================")
        persons.forEach { p ->
            val masked = maskLiving && (p.isLiving || p.privacyLevel == PrivacyLevel.PRIVATE_LIVING.name)
            val given = if (masked) "Persona Viva" else p.givenNames
            val surn = if (masked) "Privado" else p.surnames
            val soundex = PhoneticSearchEngine.soundex(surn)
            val bYear = if (masked) "null" else (p.birthYear?.toString() ?: "null")
            val nat = if (masked) "" else p.nationality
            val loc = if (masked) "" else p.residenceLocation
            sb.appendLine(
                "MERGE (p:Person {id: ${sqlEscape(p.id)}}) " +
                    "SET p.givenNames = ${sqlEscape(given)}, p.surnames = ${sqlEscape(surn)}, " +
                    "p.isLiving = ${p.isLiving}, p.birthYear = $bYear, p.nationality = ${sqlEscape(nat)}, " +
                    "p.location = ${sqlEscape(loc)}, p.treeOrigin = ${sqlEscape(p.treeOrigin)}, p.soundexSurname = ${sqlEscape(soundex)};"
            )
        }
        sb.appendLine()
        families.forEach { f ->
            val p1 = f.partner1Id
            val p2 = f.partner2Id
            if (p1 != null && p2 != null) {
                sb.appendLine(
                    "MATCH (a:Person {id: ${sqlEscape(p1)}}), (b:Person {id: ${sqlEscape(p2)}}) " +
                        "MERGE (a)-[:SPOUSE_OF {familyId: ${sqlEscape(f.id)}, unionType: ${sqlEscape(f.unionType)}, date: ${sqlEscape(f.marriageDate)}}]->(b);"
                )
            }
            children.filter { it.familyId == f.id }.forEach { link ->
                if (p1 != null) {
                    sb.appendLine(
                        "MATCH (parent:Person {id: ${sqlEscape(p1)}}), (child:Person {id: ${sqlEscape(link.childId)}}) " +
                            "MERGE (parent)-[:PARENT_OF {type: ${sqlEscape(link.relationshipType)}}]->(child);"
                    )
                }
                if (p2 != null) {
                    sb.appendLine(
                        "MATCH (parent:Person {id: ${sqlEscape(p2)}}), (child:Person {id: ${sqlEscape(link.childId)}}) " +
                            "MERGE (parent)-[:PARENT_OF {type: ${sqlEscape(link.relationshipType)}}]->(child);"
                    )
                }
            }
        }
        return sb.toString()
    }
}
