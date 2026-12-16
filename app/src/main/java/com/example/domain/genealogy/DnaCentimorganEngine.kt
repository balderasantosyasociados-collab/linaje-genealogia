package com.example.domain.genealogy

data class DnaRelationshipEstimate(
    val relationship: String,
    val probabilityLabel: String,
    val typicalRangeCm: String
)

data class RawDnaSummary(
    val providerDetected: String,
    val totalSnps: Int,
    val chromosomesPresent: Int,
    val sampleMarkers: List<String>
)

object DnaCentimorganEngine {

    fun estimateRelationships(sharedCm: Double): List<DnaRelationshipEstimate> {
        if (sharedCm <= 0.0) return emptyList()
        return when {
            sharedCm >= 3300.0 -> listOf(
                DnaRelationshipEstimate("Gemelo idéntico / Mismo perfil", "99%", "3400–3600 cM")
            )
            sharedCm >= 2300.0 -> listOf(
                DnaRelationshipEstimate("Padre / Madre / Hijo/a", "95%", "3330–3720 cM"),
                DnaRelationshipEstimate("Hermano/a completo/a", "5%", "2209–3384 cM")
            )
            sharedCm >= 1300.0 -> listOf(
                DnaRelationshipEstimate("Abuelo/a · Nieto/a", "38%", "1156–2311 cM"),
                DnaRelationshipEstimate("Tío/a · Sobrino/a", "34%", "1201–2282 cM"),
                DnaRelationshipEstimate("Medio hermano/a", "28%", "1160–2436 cM")
            )
            sharedCm >= 550.0 -> listOf(
                DnaRelationshipEstimate("Primo/a hermano/a", "68%", "396–1397 cM"),
                DnaRelationshipEstimate("Tío abuelo / Sobrino nieto", "22%", "330–1467 cM"),
                DnaRelationshipEstimate("Bisabuelo / Bisnieto", "10%", "485–1486 cM")
            )
            sharedCm >= 180.0 -> listOf(
                DnaRelationshipEstimate("Primo/a segundo/a", "54%", "41–592 cM"),
                DnaRelationshipEstimate("Primo/a hermano/a una vez removido", "36%", "102–980 cM"),
                DnaRelationshipEstimate("Medio primo/a hermano/a", "10%", "156–979 cM")
            )
            sharedCm >= 45.0 -> listOf(
                DnaRelationshipEstimate("Primo/a tercero/a", "55%", "0–234 cM"),
                DnaRelationshipEstimate("Primo/a segundo/a una vez removido", "35%", "14–353 cM")
            )
            else -> listOf(
                DnaRelationshipEstimate("Primo/a cuarto/a o ancestro lejano (4ª–6ª gen.)", "80%", "6–90 cM")
            )
        }
    }

    fun parseRawDnaText(rawText: String): RawDnaSummary {
        val lines = rawText.lines()
        val provider = when {
            rawText.contains("MyHeritage", true) -> "MyHeritage DNA"
            rawText.contains("AncestryDNA", true) -> "AncestryDNA"
            rawText.contains("23andMe", true) -> "23andMe"
            else -> "Archivo RAW SNP genérico"
        }
        val dataLines = lines.filter { line ->
            val t = line.trim()
            t.isNotEmpty() && !t.startsWith("#") && !t.startsWith("rsid", true) && !t.startsWith("RSID", true)
        }
        val chromosomes = mutableSetOf<String>()
        val samples = mutableListOf<String>()
        dataLines.forEach { line ->
            val cols = line.split(',', '\t', ' ').filter { it.isNotBlank() }
            if (cols.size >= 4) {
                chromosomes.add(cols[1].replace("\"", ""))
                if (samples.size < 6) {
                    samples.add("${cols[0].replace("\"", "")} · Chr ${cols[1].replace("\"", "")} · pos ${cols[2].replace("\"", "")}")
                }
            }
        }
        return RawDnaSummary(
            providerDetected = provider,
            totalSnps = dataLines.size,
            chromosomesPresent = chromosomes.size,
            sampleMarkers = samples
        )
    }

    val SAMPLE_RAW_DNA = """
        # MyHeritage / 23andMe Raw DNA Data Sample
        # rsid, chromosome, position, result
        rs4477212,1,82154,AA
        rs3094315,1,752566,AG
        rs3131972,1,752721,GG
        rs12124819,1,776546,AA
        rs11240777,2,798959,AG
        rs6681049,3,800007,CC
        rs4970383,7,838555,AC
        rs7537756,11,854250,AA
    """.trimIndent()
}
