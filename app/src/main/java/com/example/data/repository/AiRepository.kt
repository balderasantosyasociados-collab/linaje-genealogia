package com.example.data.repository

import kotlinx.coroutines.delay

data class AiAnalysisResult(
    val title: String,
    val content: String,
    val extractedFields: Map<String, String> = emptyMap(),
    val isPlaceholder: Boolean = true,
    val notice: String = FIREBASE_REQUIRED_NOTICE
) {
    companion object {
        const val FIREBASE_REQUIRED_NOTICE =
            "Aviso: Las funciones de IA muestran resultados de ejemplo porque Firebase no está habilitado. Habilita Firebase AI Logic para conectar con Gemini."
    }
}

interface AiRepository {
    suspend fun extractOcrFromDocument(documentTitle: String, hasImage: Boolean): AiAnalysisResult
    suspend fun analyzePhotoRestoration(personName: String, hasImage: Boolean): AiAnalysisResult
    suspend fun generateSmartMatchInsight(personAName: String, personBName: String, reasons: List<String>): AiAnalysisResult
    suspend fun suggestTreeEnrichmentAndLinks(personName: String, relativesSummary: String, branchesSummary: String): AiAnalysisResult
    suspend fun buildFamilyStoryChronicle(personName: String, timelineSummary: String, mediaCount: Int): AiAnalysisResult
}

/**
 * Placeholder implementation used when Firebase setup was declined by the user.
 * Clearly labels every output as sample data requiring Firebase AI Logic for live Gemini calls.
 */
class PlaceholderAiRepository : AiRepository {
    override suspend fun extractOcrFromDocument(documentTitle: String, hasImage: Boolean): AiAnalysisResult {
        delay(350)
        val sourceHint = if (hasImage) "imagen adjunta" else "registro '$documentTitle'"
        return AiAnalysisResult(
            title = "Indexación OCR de ejemplo ($sourceHint)",
            content = "[Muestra local] Transcripción simulada: En la ciudad de Santiago, a los 10 días del mes de agosto de 1953, comparecen José Alejandro Baldera Mendoza y Carmen Rosa Santos De León para contraer matrimonio civil.",
            extractedFields = mapOf(
                "Tipo de acta" to "Matrimonio Civil",
                "Fecha detectada" to "10 Ago 1953",
                "Lugar normalizado" to "Santiago de los Caballeros, RD",
                "Personas indexadas" to "José A. Baldera; Carmen R. Santos"
            ),
            isPlaceholder = true
        )
    }

    override suspend fun analyzePhotoRestoration(personName: String, hasImage: Boolean): AiAnalysisResult {
        delay(350)
        val imageNote = if (hasImage) "fotografía seleccionada" else "retrato de archivo"
        return AiAnalysisResult(
            title = "Previsualización de Restauración ($personName)",
            content = "[Muestra local] Diagnóstico sobre $imageNote: detección de grano sepia de época (c. 1930), corrección sugerida de contraste facial, reducción de rasgaduras en bordes y paleta natural cálida.",
            extractedFields = mapOf(
                "Época estimada" to "1925 – 1940",
                "Nitidez facial" to "Mejora simulada (+45%)",
                "Colorización" to "Paleta histórica Caribe/España"
            ),
            isPlaceholder = true
        )
    }

    override suspend fun generateSmartMatchInsight(
        personAName: String,
        personBName: String,
        reasons: List<String>
    ): AiAnalysisResult {
        delay(300)
        val reasonText = reasons.joinToString("; ").ifBlank { "coincidencia fonética de apellido" }
        return AiAnalysisResult(
            title = "Análisis Genealógico de Coincidencia",
            content = "[Muestra local] Hipótesis de fusión entre '$personAName' y '$personBName': ambos registros comparten $reasonText. Se recomienda conservar ambas citas de fuentes y verificar el acta parroquial antes de fusionar.",
            extractedFields = mapOf(
                "Criterio principal" to reasonText,
                "Acción recomendada" to "Revisar fechas y fusionar preservando fuentes"
            ),
            isPlaceholder = true
        )
    }

    override suspend fun suggestTreeEnrichmentAndLinks(
        personName: String,
        relativesSummary: String,
        branchesSummary: String
    ): AiAnalysisResult {
        delay(350)
        return AiAnalysisResult(
            title = "Entrelazado y Mejora Sugerida ($personName)",
            content = "[Muestra local] Análisis estructural sobre $relativesSummary. Ramas activas detectadas: $branchesSummary. Se sugiere cruzar actas parroquiales por variación fonética (Baldera/Valdera), normalizar coordenadas migratorias y enlazar la rama materna con el tronco cibaeño.",
            extractedFields = mapOf(
                "Vínculos analizados" to relativesSummary.ifBlank { "Sin vínculos aún" },
                "Ramas evaluadas" to branchesSummary.ifBlank { "Linaje Local" },
                "Siguiente paso" to "Ejecutar enlace autónomo en la pestaña Buscar"
            ),
            isPlaceholder = true
        )
    }

    override suspend fun buildFamilyStoryChronicle(
        personName: String,
        timelineSummary: String,
        mediaCount: Int
    ): AiAnalysisResult {
        delay(300)
        return AiAnalysisResult(
            title = "Crónica Narrativa Sugerida ($personName)",
            content = "[Muestra local] Borrador biográfico basado en $mediaCount archivo(s) multimedia y eventos ($timelineSummary): Desde su tierra natal hacia nuevas generaciones, la trayectoria de $personName enlaza dos orillas familiares preservadas en fotografías, videos y actas.",
            extractedFields = mapOf(
                "Fuentes consultadas" to "$mediaCount documentos/medios",
                "Eventos clave" to timelineSummary.ifBlank { "Nacimiento y residencia" }
            ),
            isPlaceholder = true
        )
    }
}
