package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class SexType(val gedcomCode: String, val labelEs: String) {
    MALE("M", "Masculino"),
    FEMALE("F", "Femenino"),
    OTHER("X", "Otro"),
    UNKNOWN("U", "No especificado")
}

enum class PrivacyLevel(val labelEs: String) {
    PUBLIC("Público"),
    FAMILY_ONLY("Solo familia"),
    PRIVATE_LIVING("Privado (Persona viva)")
}

enum class UnionType(val labelEs: String) {
    MARRIAGE("Matrimonio"),
    CIVIL_UNION("Unión civil"),
    COMMON_LAW("Unión libre"),
    DIVORCED("Divorciados"),
    UNKNOWN("Unión")
}

enum class ChildRelationType(val labelEs: String, val gedcomPedi: String) {
    BIOLOGICAL("Biológico", "birth"),
    ADOPTED("Adoptado", "adopted"),
    FOSTER("Crianza", "foster"),
    STEP("Hijastro", "step")
}

enum class EventType(val gedcomTag: String, val labelEs: String) {
    BIRTH("BIRT", "Nacimiento"),
    BAPTISM("BAPM", "Bautismo"),
    MARRIAGE("MARR", "Matrimonio"),
    MIGRATION("EMIG", "Migración"),
    CENSUS("CENS", "Censo"),
    RESIDENCE("RESI", "Residencia"),
    DEATH("DEAT", "Defunción"),
    OTHER("EVEN", "Evento")
}

enum class MediaKind(val labelEs: String) {
    PHOTO("Fotografía"),
    VIDEO("Video"),
    DOCUMENT("Acta / Documento"),
    STORY("Historia / Crónica"),
    SOCIAL_LINK("Enlace en Redes")
}

@Entity(tableName = "persons")
data class PersonEntity(
    @PrimaryKey val id: String,
    val gedcomXref: String = "",
    val givenNames: String,
    val surnames: String,
    val sex: String = SexType.UNKNOWN.name,
    val isLiving: Boolean = true,
    val privacyLevel: String = PrivacyLevel.PRIVATE_LIVING.name,
    val birthDateDisplay: String = "",
    val birthYear: Int? = null,
    val isBirthApprox: Boolean = false,
    val birthPlace: String = "",
    val deathDateDisplay: String = "",
    val deathYear: Int? = null,
    val isDeathApprox: Boolean = false,
    val deathPlace: String = "",
    val nationality: String = "",
    val currentAddress: String = "",
    val residenceLocation: String = "",
    val socialLinks: String = "",
    val biography: String = "",
    val photoUri: String? = null,
    val treeOrigin: String = "Linaje Local",
    val generationHint: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val fullName: String get() = "$givenNames $surnames".trim()

    val initials: String
        get() {
            val g = givenNames.firstOrNull()?.uppercaseChar() ?: '?'
            val s = surnames.firstOrNull()?.uppercaseChar() ?: '?'
            return "$g$s"
        }

    fun lifeSpanLabel(maskLiving: Boolean): String {
        if (maskLiving && (isLiving || privacyLevel == PrivacyLevel.PRIVATE_LIVING.name)) {
            return "Persona viva · Privado"
        }
        val b = when {
            birthDateDisplay.isNotBlank() -> (if (isBirthApprox && !birthDateDisplay.startsWith("abt", true)) "abt. $birthDateDisplay" else birthDateDisplay)
            birthYear != null -> (if (isBirthApprox) "abt. $birthYear" else "$birthYear")
            else -> "?"
        }
        if (isLiving) return "n. $b · Vivo"
        val d = when {
            deathDateDisplay.isNotBlank() -> (if (isDeathApprox && !deathDateDisplay.startsWith("abt", true)) "abt. $deathDateDisplay" else deathDateDisplay)
            deathYear != null -> (if (isDeathApprox) "abt. $deathYear" else "$deathYear")
            else -> "?"
        }
        return "$b – $d"
    }
}

@Entity(tableName = "families")
data class FamilyEntity(
    @PrimaryKey val id: String,
    val gedcomXref: String = "",
    val partner1Id: String? = null,
    val partner2Id: String? = null,
    val unionType: String = UnionType.MARRIAGE.name,
    val marriageDate: String = "",
    val marriagePlace: String = "",
    val notes: String = ""
)

@Entity(tableName = "family_children", primaryKeys = ["familyId", "childId"])
data class FamilyChildEntity(
    val familyId: String,
    val childId: String,
    val relationshipType: String = ChildRelationType.BIOLOGICAL.name,
    val birthOrder: Int = 0
)

@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey val id: String,
    val personId: String,
    val eventType: String = EventType.OTHER.name,
    val dateDisplay: String = "",
    val yearApprox: Int? = null,
    val isApproximate: Boolean = false,
    val placeNormalized: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val description: String = ""
)

@Entity(tableName = "sources")
data class SourceEntity(
    @PrimaryKey val id: String,
    val personId: String,
    val title: String,
    val repositoryName: String = "",
    val citationText: String = "",
    val documentType: String = "ACTA",
    val mediaKind: String = MediaKind.DOCUMENT.name,
    val imageUri: String? = null,
    val externalUrl: String = "",
    val storyText: String = "",
    val ocrExtractedText: String = "",
    val taggedFacesSummary: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val entityType: String,
    val entityId: String,
    val action: String,
    val summary: String,
    val previousPayload: String = "",
    val newPayload: String = "",
    val actorName: String = "Editor Local",
    val isReverted: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
