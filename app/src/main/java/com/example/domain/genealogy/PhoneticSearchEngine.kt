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
        val visible = persons.filter { !(maskLiving && it.isLiving) }
        if (query.isBlank()) {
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
        val qNorm = stripAccents(query)
        val qSoundex = soundex(query)
        val qPhonetic = spanishPhonetic(query)

        return visible.mapNotNull { person ->
            val fullNorm = stripAccents(person.fullName)
            val pSoundex = soundex(person.surnames)
            val pPhonetic = spanishPhonetic(person.fullName)
            val pSurnamePhonetic = spanishPhonetic(person.surnames)
            val pGivenPhonetic = spanishPhonetic(person.givenNames)

            val directHit = fullNorm.contains(qNorm) || stripAccents(person.birthPlace).contains(qNorm)
            val phoneticHit = qPhonetic.length >= 2 && (
                pPhonetic.contains(qPhonetic) ||
                    pSurnamePhonetic == qPhonetic ||
                    pGivenPhonetic == qPhonetic
                )
            val soundexHit = pSoundex == qSoundex && qNorm.length >= 3
            val tokenBestSim = person.fullName.split(" ")
                .filter { it.isNotBlank() }
                .maxOfOrNull { token -> levenshteinSimilarity(qNorm, token) } ?: 0.0
            val fullSim = levenshteinSimilarity(qNorm, person.fullName)
            val bestSim = max(tokenBestSim, fullSim)

            val (score, reason) = when {
                directHit -> 0.98 to "Coincidencia exacta / parcial"
                phoneticHit -> 0.91 to "Coincidencia fonética ($pPhonetic)"
                soundexHit -> 0.84 to "Soundex ($pSoundex)"
                bestSim >= 0.58 -> bestSim to "Similitud difusa (${(bestSim * 100).toInt()}%)"
                else -> return@mapNotNull null
            }

            FuzzySearchMatch(
                person = person,
                score = score,
                soundexCode = pSoundex,
                spanishPhoneticCode = pPhonetic,
                matchReason = reason
            )
        }.sortedByDescending { it.score }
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
