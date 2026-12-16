package com.example.domain.genealogy

import com.example.data.local.ChildRelationType
import com.example.data.local.EventEntity
import com.example.data.local.EventType
import com.example.data.local.FamilyChildEntity
import com.example.data.local.FamilyEntity
import com.example.data.local.PersonEntity
import com.example.data.local.PrivacyLevel
import com.example.data.local.SexType
import com.example.data.local.SourceEntity
import com.example.data.local.UnionType
import java.util.UUID

data class GedcomImportResult(
    val persons: List<PersonEntity>,
    val families: List<FamilyEntity>,
    val children: List<FamilyChildEntity>,
    val events: List<EventEntity>,
    val sources: List<SourceEntity>,
    val warnings: List<String> = emptyList()
)

object GedcomEngine {

    private data class GedLine(
        val level: Int,
        val xref: String?,
        val tag: String,
        val value: String
    )

    private fun parseLine(raw: String): GedLine? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val firstSpace = trimmed.indexOf(' ')
        if (firstSpace <= 0) return null
        val level = trimmed.substring(0, firstSpace).toIntOrNull() ?: return null
        val rest = trimmed.substring(firstSpace + 1).trim()
        if (rest.startsWith("@")) {
            val endXref = rest.indexOf('@', 1)
            if (endXref > 1) {
                val xref = rest.substring(0, endXref + 1)
                val afterXref = rest.substring(endXref + 1).trim()
                val sp = afterXref.indexOf(' ')
                val tag = if (sp > 0) afterXref.substring(0, sp) else afterXref
                val value = if (sp > 0) afterXref.substring(sp + 1).trim() else ""
                return GedLine(level, xref, tag.uppercase(), value)
            }
        }
        val sp = rest.indexOf(' ')
        val tag = if (sp > 0) rest.substring(0, sp) else rest
        val value = if (sp > 0) rest.substring(sp + 1).trim() else ""
        return GedLine(level, null, tag.uppercase(), value)
    }

    fun parseGedcom(rawText: String, sourceLabel: String = "MyHeritage GEDCOM"): GedcomImportResult {
        val lines = rawText.lines().mapNotNull { parseLine(it) }
        val warnings = mutableListOf<String>()

        val xrefToPersonId = mutableMapOf<String, String>()
        val xrefToFamilyId = mutableMapOf<String, String>()

        val persons = mutableListOf<PersonEntity>()
        val families = mutableListOf<FamilyEntity>()
        val children = mutableListOf<FamilyChildEntity>()
        val events = mutableListOf<EventEntity>()
        val sources = mutableListOf<SourceEntity>()

        // Pre-pass to map xrefs deterministically
        lines.filter { it.level == 0 && it.xref != null }.forEach { line ->
            when (line.tag) {
                "INDI" -> xrefToPersonId[line.xref!!] = "ged_${UUID.randomUUID().toString().take(8)}"
                "FAM" -> xrefToFamilyId[line.xref!!] = "fam_${UUID.randomUUID().toString().take(8)}"
            }
        }

        var currentRecordType: String? = null
        var currentXref: String? = null
        var currentSubTag: String? = null

        // Person accumulators
        var given = ""
        var surname = ""
        var sex = SexType.UNKNOWN.name
        var isLiving = false
        var hasDeathTag = false
        var birthDate = ""
        var birthPlace = ""
        var deathDate = ""
        var deathPlace = ""
        var bioNotes = StringBuilder()

        // Family accumulators
        var husbId: String? = null
        var wifeId: String? = null
        var unionType = UnionType.MARRIAGE.name
        var marrDate = ""
        var marrPlace = ""
        val famChildIds = mutableListOf<Pair<String, String>>()

        // Child PEDI tracking inside INDI FAMC
        val childPedigreeOverride = mutableMapOf<Pair<String, String>, String>() // (famId, personId) -> relType
        var pendingFamcId: String? = null

        // Source accumulators
        var sourTitle = ""
        var sourRepo = ""
        var sourText = StringBuilder()

        fun extractYear(dateStr: String): Pair<Int?, Boolean> {
            val approx = dateStr.contains("ABT", true) ||
                dateStr.contains("EST", true) ||
                dateStr.contains("CAL", true) ||
                dateStr.contains("BEF", true) ||
                dateStr.contains("AFT", true)
            val match = Regex("\\b(1[0-9]{3}|20[0-2][0-9])\\b").find(dateStr)
            return match?.value?.toIntOrNull() to approx
        }

        fun flushRecord() {
            when (currentRecordType) {
                "INDI" -> {
                    val pid = xrefToPersonId[currentXref] ?: return
                    val (bYear, bApprox) = extractYear(birthDate)
                    val (dYear, dApprox) = extractYear(deathDate)
                    val computedLiving = !hasDeathTag && deathDate.isBlank() && (bYear == null || bYear > 1925)
                    val finalGiven = given.ifBlank { "Sin nombre" }
                    val finalSurname = surname.ifBlank { "Desconocido" }

                    persons.add(
                        PersonEntity(
                            id = pid,
                            gedcomXref = currentXref.orEmpty(),
                            givenNames = finalGiven,
                            surnames = finalSurname,
                            sex = sex,
                            isLiving = computedLiving,
                            privacyLevel = if (computedLiving) PrivacyLevel.PRIVATE_LIVING.name else PrivacyLevel.PUBLIC.name,
                            birthDateDisplay = birthDate,
                            birthYear = bYear,
                            isBirthApprox = bApprox,
                            birthPlace = birthPlace,
                            deathDateDisplay = deathDate,
                            deathYear = dYear,
                            isDeathApprox = dApprox,
                            deathPlace = deathPlace,
                            biography = bioNotes.toString().trim(),
                            treeOrigin = sourceLabel
                        )
                    )
                    if (birthDate.isNotBlank() || birthPlace.isNotBlank()) {
                        events.add(
                            EventEntity(
                                id = "ev_${UUID.randomUUID().toString().take(8)}",
                                personId = pid,
                                eventType = EventType.BIRTH.name,
                                dateDisplay = birthDate,
                                yearApprox = bYear,
                                isApproximate = bApprox,
                                placeNormalized = birthPlace,
                                description = "Importado desde $sourceLabel"
                            )
                        )
                    }
                    if (deathDate.isNotBlank() || deathPlace.isNotBlank()) {
                        events.add(
                            EventEntity(
                                id = "ev_${UUID.randomUUID().toString().take(8)}",
                                personId = pid,
                                eventType = EventType.DEATH.name,
                                dateDisplay = deathDate,
                                yearApprox = dYear,
                                isApproximate = dApprox,
                                placeNormalized = deathPlace,
                                description = "Importado desde $sourceLabel"
                            )
                        )
                    }
                }
                "FAM" -> {
                    val fid = xrefToFamilyId[currentXref] ?: return
                    families.add(
                        FamilyEntity(
                            id = fid,
                            gedcomXref = currentXref.orEmpty(),
                            partner1Id = husbId,
                            partner2Id = wifeId,
                            unionType = unionType,
                            marriageDate = marrDate,
                            marriagePlace = marrPlace
                        )
                    )
                    famChildIds.forEachIndexed { idx, (cid, rel) ->
                        val overrideRel = childPedigreeOverride[fid to cid] ?: rel
                        children.add(
                            FamilyChildEntity(
                                familyId = fid,
                                childId = cid,
                                relationshipType = overrideRel,
                                birthOrder = idx + 1
                            )
                        )
                    }
                }
                "SOUR" -> {
                    val targetPerson = persons.firstOrNull()?.id ?: "unlinked"
                    if (sourTitle.isNotBlank()) {
                        sources.add(
                            SourceEntity(
                                id = "src_${UUID.randomUUID().toString().take(8)}",
                                personId = targetPerson,
                                title = sourTitle,
                                repositoryName = sourRepo.ifBlank { sourceLabel },
                                citationText = sourText.toString().trim(),
                                documentType = "FUENTE_GEDCOM"
                            )
                        )
                    }
                }
            }
        }

        for (line in lines) {
            if (line.level == 0) {
                flushRecord()
                currentRecordType = line.tag
                currentXref = line.xref
                currentSubTag = null
                given = ""; surname = ""; sex = SexType.UNKNOWN.name
                isLiving = false; hasDeathTag = false
                birthDate = ""; birthPlace = ""; deathDate = ""; deathPlace = ""
                bioNotes = StringBuilder()
                husbId = null; wifeId = null; unionType = UnionType.MARRIAGE.name
                marrDate = ""; marrPlace = ""; famChildIds.clear()
                pendingFamcId = null
                sourTitle = ""; sourRepo = ""; sourText = StringBuilder()
                continue
            }

            when (currentRecordType) {
                "INDI" -> {
                    if (line.level == 1) {
                        currentSubTag = line.tag
                        pendingFamcId = null
                        when (line.tag) {
                            "NAME" -> {
                                val parts = line.value.split("/")
                                if (parts.size >= 2) {
                                    if (given.isBlank()) given = parts[0].trim()
                                    if (surname.isBlank()) surname = parts[1].trim()
                                } else if (given.isBlank()) {
                                    given = line.value.replace("/", "").trim()
                                }
                            }
                            "SEX" -> {
                                sex = when (line.value.uppercase()) {
                                    "M" -> SexType.MALE.name
                                    "F" -> SexType.FEMALE.name
                                    "X" -> SexType.OTHER.name
                                    else -> SexType.UNKNOWN.name
                                }
                            }
                            "DEAT" -> {
                                hasDeathTag = true
                                if (line.value.equals("Y", ignoreCase = true)) {
                                    deathDate = "Fallecido"
                                }
                            }
                            "NOTE" -> {
                                if (line.value.isNotBlank()) bioNotes.append(line.value).append(' ')
                            }
                            "FAMC" -> {
                                pendingFamcId = xrefToFamilyId[line.value]
                            }
                        }
                    } else if (line.level == 2) {
                        when (currentSubTag) {
                            "NAME" -> {
                                if (line.tag == "GIVN") given = line.value
                                if (line.tag == "SURN") surname = line.value
                            }
                            "BIRT" -> {
                                if (line.tag == "DATE") birthDate = line.value
                                if (line.tag == "PLAC") birthPlace = line.value
                            }
                            "DEAT" -> {
                                if (line.tag == "DATE") deathDate = line.value
                                if (line.tag == "PLAC") deathPlace = line.value
                            }
                            "RESI", "EMIG", "BAPM", "CHR", "CENS" -> {
                                val pid = xrefToPersonId[currentXref]
                                if (pid != null && (line.tag == "PLAC" || line.tag == "DATE")) {
                                    val evType = when (currentSubTag) {
                                        "BAPM", "CHR" -> EventType.BAPTISM.name
                                        "EMIG" -> EventType.MIGRATION.name
                                        "CENS" -> EventType.CENSUS.name
                                        "RESI" -> EventType.RESIDENCE.name
                                        else -> EventType.OTHER.name
                                    }
                                    val existing = events.lastOrNull { it.personId == pid && it.eventType == evType }
                                    if (existing != null && line.tag == "PLAC" && existing.placeNormalized.isBlank()) {
                                        events[events.lastIndex] = existing.copy(placeNormalized = line.value)
                                    } else {
                                        val (yr, approx) = if (line.tag == "DATE") extractYear(line.value) else (null to false)
                                        events.add(
                                            EventEntity(
                                                id = "ev_${UUID.randomUUID().toString().take(8)}",
                                                personId = pid,
                                                eventType = evType,
                                                dateDisplay = if (line.tag == "DATE") line.value else "",
                                                yearApprox = yr,
                                                isApproximate = approx,
                                                placeNormalized = if (line.tag == "PLAC") line.value else ""
                                            )
                                        )
                                    }
                                }
                            }
                            "FAMC" -> {
                                val famId = pendingFamcId
                                val pid = xrefToPersonId[currentXref]
                                if (famId != null && pid != null && line.tag == "PEDI") {
                                    val rel = when (line.value.lowercase()) {
                                        "adopted" -> ChildRelationType.ADOPTED.name
                                        "foster" -> ChildRelationType.FOSTER.name
                                        else -> ChildRelationType.BIOLOGICAL.name
                                    }
                                    childPedigreeOverride[famId to pid] = rel
                                }
                            }
                        }
                    }
                }
                "FAM" -> {
                    if (line.level == 1) {
                        currentSubTag = line.tag
                        when (line.tag) {
                            "HUSB" -> husbId = xrefToPersonId[line.value]
                            "WIFE" -> wifeId = xrefToPersonId[line.value]
                            "CHIL" -> {
                                val cid = xrefToPersonId[line.value]
                                if (cid != null) {
                                    famChildIds.add(cid to ChildRelationType.BIOLOGICAL.name)
                                }
                            }
                            "DIV" -> unionType = UnionType.DIVORCED.name
                        }
                    } else if (line.level == 2 && currentSubTag == "MARR") {
                        if (line.tag == "DATE") marrDate = line.value
                        if (line.tag == "PLAC") marrPlace = line.value
                    }
                }
                "SOUR" -> {
                    if (line.level == 1) {
                        when (line.tag) {
                            "TITL" -> sourTitle = line.value
                            "AUTH", "PUBL" -> if (sourRepo.isBlank()) sourRepo = line.value
                            "TEXT" -> sourText.append(line.value).append(' ')
                        }
                    }
                }
            }
        }
        flushRecord()

        if (persons.isEmpty()) {
            warnings.add("No se encontraron registros 0 @I...@ INDI válidos en el archivo GEDCOM.")
        }
        return GedcomImportResult(persons, families, children, events, sources, warnings)
    }

    fun exportGedcom(
        persons: List<PersonEntity>,
        families: List<FamilyEntity>,
        children: List<FamilyChildEntity>,
        maskLiving: Boolean
    ): String {
        val sb = StringBuilder()
        sb.appendLine("0 HEAD")
        sb.appendLine("1 SOUR LINAJE_ANDROID")
        sb.appendLine("2 NAME Linaje Genealogy Platform")
        sb.appendLine("2 VERS 1.0")
        sb.appendLine("1 GEDC")
        sb.appendLine("2 VERS 5.5.1")
        sb.appendLine("2 FORM LINEAGE-LINKED")
        sb.appendLine("1 CHAR UTF-8")

        val personXrefMap = persons.mapIndexed { i, p ->
            val xref = p.gedcomXref.ifBlank { "@I${i + 1}@" }
            p.id to xref
        }.toMap()

        val familyXrefMap = families.mapIndexed { i, f ->
            val xref = f.gedcomXref.ifBlank { "@F${i + 1}@" }
            f.id to xref
        }.toMap()

        persons.forEach { p ->
            val xref = personXrefMap[p.id] ?: "@I0@"
            val masked = maskLiving && (p.isLiving || p.privacyLevel == PrivacyLevel.PRIVATE_LIVING.name)
            sb.appendLine("0 $xref INDI")
            if (masked) {
                sb.appendLine("1 NAME Persona Viva /Privado/")
            } else {
                sb.appendLine("1 NAME ${p.givenNames} /${p.surnames}/")
                sb.appendLine("2 GIVN ${p.givenNames}")
                sb.appendLine("2 SURN ${p.surnames}")
            }
            val sexCode = SexType.entries.firstOrNull { it.name == p.sex }?.gedcomCode ?: "U"
            sb.appendLine("1 SEX $sexCode")
            if (!masked && (p.birthDateDisplay.isNotBlank() || p.birthPlace.isNotBlank())) {
                sb.appendLine("1 BIRT")
                if (p.birthDateDisplay.isNotBlank()) sb.appendLine("2 DATE ${p.birthDateDisplay}")
                if (p.birthPlace.isNotBlank()) sb.appendLine("2 PLAC ${p.birthPlace}")
            }
            if (!p.isLiving && (p.deathDateDisplay.isNotBlank() || p.deathPlace.isNotBlank())) {
                sb.appendLine("1 DEAT")
                if (p.deathDateDisplay.isNotBlank()) sb.appendLine("2 DATE ${p.deathDateDisplay}")
                if (p.deathPlace.isNotBlank()) sb.appendLine("2 PLAC ${p.deathPlace}")
            }
            children.filter { it.childId == p.id }.forEach { link ->
                familyXrefMap[link.familyId]?.let { fx ->
                    sb.appendLine("1 FAMC $fx")
                    val pedi = ChildRelationType.entries.firstOrNull { it.name == link.relationshipType }?.gedcomPedi
                    if (pedi != null && pedi != "birth") sb.appendLine("2 PEDI $pedi")
                }
            }
            families.filter { it.partner1Id == p.id || it.partner2Id == p.id }.forEach { fam ->
                familyXrefMap[fam.id]?.let { fx -> sb.appendLine("1 FAMS $fx") }
            }
        }

        families.forEach { f ->
            val fx = familyXrefMap[f.id] ?: "@F0@"
            sb.appendLine("0 $fx FAM")
            f.partner1Id?.let { p1 -> personXrefMap[p1]?.let { sb.appendLine("1 HUSB $it") } }
            f.partner2Id?.let { p2 -> personXrefMap[p2]?.let { sb.appendLine("1 WIFE $it") } }
            children.filter { it.familyId == f.id }.forEach { link ->
                personXrefMap[link.childId]?.let { sb.appendLine("1 CHIL $it") }
            }
            if (f.marriageDate.isNotBlank() || f.marriagePlace.isNotBlank()) {
                sb.appendLine("1 MARR")
                if (f.marriageDate.isNotBlank()) sb.appendLine("2 DATE ${f.marriageDate}")
                if (f.marriagePlace.isNotBlank()) sb.appendLine("2 PLAC ${f.marriagePlace}")
            }
        }
        sb.appendLine("0 TRLR")
        return sb.toString()
    }

    val SAMPLE_MYHERITAGE_GEDCOM = """
        0 HEAD
        1 SOUR MYHERITAGE
        2 NAME MyHeritage Family Tree Builder
        1 GEDC
        2 VERS 5.5.1
        1 CHAR UTF-8
        0 @I101@ INDI
        1 NAME Antonio /Valdera/
        2 GIVN Antonio
        2 SURN Valdera
        1 SEX M
        1 BIRT
        2 DATE ABT 1890
        2 PLAC Sevilla, España
        1 DEAT
        2 DATE 1961
        2 PLAC Santiago, República Dominicana
        1 FAMS @F101@
        0 @I102@ INDI
        1 NAME María del Carmen /Reyes/
        2 GIVN María del Carmen
        2 SURN Reyes
        1 SEX F
        1 BIRT
        2 DATE 1902
        2 PLAC La Vega, República Dominicana
        1 DEAT
        2 DATE 1978
        2 PLAC Santiago, República Dominicana
        1 FAMS @F101@
        0 @I103@ INDI
        1 NAME Josef /Valdera Reyes/
        2 GIVN Josef
        2 SURN Valdera Reyes
        1 SEX M
        1 BIRT
        2 DATE 1922
        2 PLAC Santiago, República Dominicana
        1 DEAT
        2 DATE 1998
        2 PLAC Santo Domingo, República Dominicana
        1 FAMC @F101@
        0 @F101@ FAM
        1 HUSB @I101@
        1 WIFE @I102@
        1 CHIL @I103@
        1 MARR
        2 DATE 1920
        2 PLAC La Vega, República Dominicana
        0 @S101@ SOUR
        1 TITL Registro Parroquial Santiago 1922 (MyHeritage Smart Match)
        1 PUBL Archivo Arquidiocesano
        0 TRLR
    """.trimIndent()
}
