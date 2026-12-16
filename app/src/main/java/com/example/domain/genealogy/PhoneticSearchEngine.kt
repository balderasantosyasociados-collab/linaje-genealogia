package com.example.domain.genealogy

import com.example.data.local.PersonEntity
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class FuzzySearchMatch(
    val person: PersonEntity,
    val score: Double, // 0.0 to 1.0
    val soundexCode: String,
    val spanishPhoneticCode: String,
    val matchReason: String
)

data class SmartMatchCandidate(
    val id: String,
    val personA: PersonEntity,
    val personB: PersonEntity,
    val confidence: Int, // 0..100
    val reasons: List<String>
)

data class AdvancedSearchFilter(
    val query: String = "",
    val surname: String = "",
    val birthPlace: String = "",
    val nationality: String = "",
    val addressOrLocation: String = "",
    val relativeNameQuery: String = ""
)

object PhoneticSearchEngine {

    fun stripAccents(input: String): String {
        val normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
        return normalized.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase()
            .trim()
    }

    /**
     * Standard Soundex code (handles classic surname indexing like Baldera/Valdera -> B436 / V436)
     */
    fun soundex(raw: String): String {
        val clean = stripAccents(raw).uppercase().replace(Regex("[^A-Z]"), "")
        if (clean.isEmpty()) return "0000"
        val first = clean[0]
        fun code(c: Char): Char = when (c) {
            'B', 'F', 'P', 'V' -> '1'
            'C', 'G', 'J', 'K', 'Q', 'S', 'X', 'Z' -> '2'
            'D', 'T' -> '3'
            'L' -> '4'
            'M', 'N' -> '5'
            'R' -> '6'
            else -> '0'
        }
        val sb = StringBuilder().append(first)
        var lastCode = code(first)
        for (i in 1 until clean.length) {
            val c = code(clean[i])
            if (c != '0' && c != lastCode) {
                sb.append(c)
                if (sb.length == 4) break
            }
            if (clean[i] != 'H' && clean[i] != 'W') {
                lastCode = c
            }
        }
        while (sb.length < 4) sb.append('0')
        return sb.toString()
    }

    /**
     * Spanish-adapted Metaphone / phonetic normalizer:
     * Equates B/V (Baldera == Valdera), S/C/Z, J/G, LL/Y, silent H, and F/PH (José/Josef).
     */
    fun spanishPhonetic(raw: String): String {
        var s = stripAccents(raw).uppercase().replace(Regex("[^A-Z]"), "")
        if (s.isEmpty()) return ""
        s = s.replace("PH", "F")
            .replace("QU", "K")
            .replace("LL", "Y")
            .replace("CH", "X")
            .replace(Regex("[BV]"), "B")
            .replace(Regex("[CZS]"), "S")
            .replace(Regex("[GJ]"), "J")
            .replace("H", "")
            .replace(Regex("([A-Z])\\1+"), "$1")
        // Drop internal vowels while preserving initial letter
        val first = s.firstOrNull() ?: return ""
        val consonants = s.drop(1).replace(Regex("[AEIOU]"), "")
        return (first + consonants).take(8)
    }

    fun levenshteinSimilarity(a: String, b: String): Double {
        val s1 = stripAccents(a)
        val s2 = stripAccents(b)
        if (s1 == s2) return 1.0
        if (s1.isEmpty() || s2.isEmpty()) return 0.0
        val dp = Array(s1.length + 1) { IntArray(s2.length + 1) }
        for (i in 0..s1.length) dp[i][0] = i
        for (j in 0..s2.length) dp[0][j] = j
        for (i in 1..s1.length) {
            for (j in 1..s2.length) {
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                dp[i][j] = min(
                    min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                    dp[i - 1][j - 1] + cost
                )
            }
        }
        val maxLen = max(s1.length, s2.length).toDouble()
        return 1.0 - (dp[s1.length][s2.length] / maxLen)
    }

    fun search(query: String, persons: List<PersonEntity>, maskLiving: Boolean): List<FuzzySearchMatch> {
        return searchAdvanced(
            filter = AdvancedSearchFilter(query = query),
            persons = persons,
            families = emptyList(),
            children = emptyList(),
            maskLiving = maskLiving
        )
    }

    fun searchAdvanced(
        filter: AdvancedSearchFilter,
        persons: List<PersonEntity>,
        families: List<com.example.data.local.FamilyEntity>,
        children: List<com.example.data.local.FamilyChildEntity>,
        maskLiving: Boolean
    ): List<FuzzySearchMatch> {
        val visible = persons.filter { !(maskLiving && it.isLiving) }
        val hasAnyFilter = listOf(
            filter.query,
            filter.surname,
            filter.birthPlace,
            filter.nationality,
            filter.addressOrLocation,
            filter.relativeNameQuery
        ).any { it.isNotBlank() }

        if (!hasAnyFilter) {
            return visible.map {
                FuzzySearchMatch(
                    person = it,
                    score = 1.0,
                    soundexCode = soundex(it.surnames),
                    spanishPhoneticCode = spanishPhonetic(it.fullName),
                    matchReason = "Índice completo"
                )
            }
        }

        val hasGraph = families.isNotEmpty() || children.isNotEmpty()
        val relCache = if (hasGraph) {
            visible.associate { p ->
                p.id to KinshipGraphEngine.resolveExtendedRelatives(p.id, persons, families, children)
            }
        } else {
            emptyMap()
        }

        return visible.mapNotNull { person ->
            val reasons = mutableListOf<String>()
            var totalScore = 0.0
            var matchedCriteria = 0
            var requiredCriteria = 0

            val pSoundex = soundex(person.surnames)
            val pPhonetic = spanishPhonetic(person.fullName)

            fun matchNameOrText(q: String, targetText: String): Pair<Double, String?> {
                val qn = stripAccents(q)
                val tn = stripAccents(targetText)
                if (qn.isBlank() || tn.isBlank()) return 0.0 to null
                if (tn.contains(qn)) return 0.98 to "Coincidencia exacta"
                val qPh = spanishPhonetic(q)
                val tPh = spanishPhonetic(targetText)
                if (qPh.length >= 2 && (tPh.contains(qPh) || tPh == qPh)) {
                    return 0.91 to "Fonética ($tPh)"
                }
                val qSx = soundex(q)
                val tSx = soundex(targetText)
                if (qn.length >= 3 && qSx == tSx) {
                    return 0.84 to "Soundex ($tSx)"
                }
                val tokenSim = targetText.split(" ", ",").filter { it.isNotBlank() }
                    .maxOfOrNull { levenshteinSimilarity(qn, it) } ?: 0.0
                val fullSim = levenshteinSimilarity(qn, targetText)
                val best = max(tokenSim, fullSim)
                return if (best >= 0.58) best to "Difusa (${(best * 100).toInt()}%)" else 0.0 to null
            }

            if (filter.query.isNotBlank()) {
                requiredCriteria++
                val qNorm = stripAccents(filter.query)
                val nameHit = matchNameOrText(filter.query, person.fullName)
                val placeHit = listOf(
                    person.birthPlace,
                    person.nationality,
                    person.currentAddress,
                    person.residenceLocation,
                    person.treeOrigin
                ).any { stripAccents(it).contains(qNorm) }

                val relHitLabel = if (hasGraph) {
                    val rels = relCache[person.id]
                    findMatchingRelativeLabel(filter.query, rels, maskLiving)
                } else null

                when {
                    nameHit.second != null -> {
                        matchedCriteria++
                        totalScore += nameHit.first
                        reasons.add(nameHit.second!!)
                    }
                    placeHit -> {
                        matchedCriteria++
                        totalScore += 0.92
                        reasons.add("Lugar / nacionalidad / dirección")
                    }
                    relHitLabel != null -> {
                        matchedCriteria++
                        totalScore += 0.85
                        reasons.add("Por familiar ($relHitLabel)")
                    }
                }
            }

            if (filter.surname.isNotBlank()) {
                requiredCriteria++
                val sHit = matchNameOrText(filter.surname, person.surnames)
                if (sHit.second != null) {
                    matchedCriteria++
                    totalScore += sHit.first
                    reasons.add("Apellido: ${sHit.second}")
                }
            }

            if (filter.birthPlace.isNotBlank()) {
                requiredCriteria++
                val bq = stripAccents(filter.birthPlace)
                val bp = stripAccents(person.birthPlace)
                if (bp.contains(bq) || levenshteinSimilarity(bq, person.birthPlace) >= 0.6) {
                    matchedCriteria++
                    totalScore += 0.94
                    reasons.add("Nacimiento: ${person.birthPlace.substringBefore(",")}")
                }
            }

            if (filter.nationality.isNotBlank()) {
                requiredCriteria++
                val nq = stripAccents(filter.nationality)
                val np = stripAccents(person.nationality)
                if (np.contains(nq) || (np.isNotBlank() && levenshteinSimilarity(nq, person.nationality) >= 0.6)) {
                    matchedCriteria++
                    totalScore += 0.95
                    reasons.add("Nacionalidad: ${person.nationality}")
                }
            }

            if (filter.addressOrLocation.isNotBlank()) {
                requiredCriteria++
                val aq = stripAccents(filter.addressOrLocation)
                val combinedLoc = "${person.currentAddress} ${person.residenceLocation} ${person.birthPlace}"
                if (stripAccents(combinedLoc).contains(aq)) {
                    matchedCriteria++
                    totalScore += 0.93
                    reasons.add("Ubicación / dirección: ${person.residenceLocation.ifBlank { person.currentAddress }}")
                }
            }

            if (filter.relativeNameQuery.isNotBlank()) {
                requiredCriteria++
                val rels = relCache[person.id]
                val relHit = findMatchingRelativeLabel(filter.relativeNameQuery, rels, maskLiving)
                if (relHit != null) {
                    matchedCriteria++
                    totalScore += 0.92
                    reasons.add("Familiar conectado: $relHit")
                }
            }

            if (requiredCriteria == 0 || matchedCriteria < requiredCriteria) return@mapNotNull null

            FuzzySearchMatch(
                person = person,
                score = (totalScore / matchedCriteria).coerceIn(0.0, 1.0),
                soundexCode = pSoundex,
                spanishPhoneticCode = pPhonetic,
                matchReason = reasons.joinToString(" · ")
            )
        }.sortedByDescending { it.score }
    }

    private fun findMatchingRelativeLabel(
        query: String,
        relatives: ExtendedRelatives?,
        maskLiving: Boolean
    ): String? {
        if (relatives == null || query.isBlank()) return null
        val qNorm = stripAccents(query)
        val qPh = spanishPhonetic(query)

        fun matchesPerson(p: PersonEntity): Boolean {
            if (maskLiving && p.isLiving) return false
            val fullNorm = stripAccents(p.fullName)
            if (fullNorm.contains(qNorm)) return true
            if (qPh.length >= 2 && (spanishPhonetic(p.fullName).contains(qPh) || spanishPhonetic(p.surnames) == qPh)) return true
            return levenshteinSimilarity(qNorm, p.fullName) >= 0.62 ||
                p.fullName.split(" ").any { it.isNotBlank() && levenshteinSimilarity(qNorm, it) >= 0.72 }
        }

        relatives.parents.firstOrNull { matchesPerson(it.first) }?.let { (p, _) ->
            return "Padre/Madre: ${p.fullName}"
        }
        relatives.spouses.firstOrNull { matchesPerson(it.first) }?.let { (p, _, _) ->
            return "Cónyuge: ${p.fullName}"
        }
        relatives.children.firstOrNull { matchesPerson(it.first) }?.let { (p, _) ->
            return "Hijo/a: ${p.fullName}"
        }
        relatives.siblings.firstOrNull { matchesPerson(it.first) }?.let { (p, isHalf) ->
            return "${if (isHalf) "Medio hermano/a" else "Hermano/a"}: ${p.fullName}"
        }
        relatives.auntsUncles.firstOrNull { matchesPerson(it) }?.let { p ->
            return "Tío/a: ${p.fullName}"
        }
        relatives.grandparents.firstOrNull { matchesPerson(it) }?.let { p ->
            return "Abuelo/a: ${p.fullName}"
        }
        relatives.cousins.firstOrNull { matchesPerson(it) }?.let { p ->
            return "Primo/a: ${p.fullName}"
        }
        return null
    }

    fun detectPotentialDuplicates(persons: List<PersonEntity>): List<SmartMatchCandidate> {
        val candidates = mutableListOf<SmartMatchCandidate>()
        for (i in persons.indices) {
            for (j in (i + 1) until persons.size) {
                val a = persons[i]
                val b = persons[j]
                val reasons = mutableListOf<String>()
                var score = 0

                val surnamePhoneticMatch = spanishPhonetic(a.surnames) == spanishPhonetic(b.surnames)
                val surnameSim = levenshteinSimilarity(a.surnames, b.surnames)
                val givenSim = levenshteinSimilarity(a.givenNames, b.givenNames)
                val givenPhoneticMatch = spanishPhonetic(a.givenNames.split(" ").first()) ==
                    spanishPhonetic(b.givenNames.split(" ").first())

                if (surnamePhoneticMatch && a.surnames != b.surnames) {
                    score += 38
                    reasons.add("Apellido fonéticamente equivalente: '${a.surnames}' ≈ '${b.surnames}'")
                } else if (surnameSim >= 0.82) {
                    score += 36
                    reasons.add("Apellido coincidente (${(surnameSim * 100).toInt()}%)")
                }

                if (givenPhoneticMatch || givenSim >= 0.72) {
                    score += 28
                    reasons.add("Nombre similar: '${a.givenNames}' / '${b.givenNames}'")
                }

                if (a.birthYear != null && b.birthYear != null) {
                    val diff = abs(a.birthYear - b.birthYear)
                    if (diff <= 4) {
                        score += if (diff == 0) 24 else 18
                        reasons.add("Año de nacimiento cercano (${a.birthYear} vs ${b.birthYear})")
                    }
                }

                if (a.birthPlace.isNotBlank() && b.birthPlace.isNotBlank() &&
                    levenshteinSimilarity(a.birthPlace, b.birthPlace) >= 0.55
                ) {
                    score += 14
                    reasons.add("Lugar coincidente (${a.birthPlace.substringBefore(",")})")
                }

                if (score >= 60) {
                    candidates.add(
                        SmartMatchCandidate(
                            id = "${a.id}_${b.id}",
                            personA = a,
                            personB = b,
                            confidence = score.coerceAtMost(99),
                            reasons = reasons
                        )
                    )
                }
            }
        }
        return candidates.sortedByDescending { it.confidence }
    }
}
