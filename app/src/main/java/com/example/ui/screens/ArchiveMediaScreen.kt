package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PhotoFilter
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlin.math.roundToInt
import com.example.R
import com.example.data.local.EventEntity
import com.example.data.local.PersonEntity
import com.example.data.local.SourceEntity
import com.example.data.repository.AiAnalysisResult
import com.example.domain.genealogy.DnaRelationshipEstimate
import com.example.domain.genealogy.RawDnaSummary

private enum class ArchiveSubTab(val label: String) {
    DOCS_OCR("Documentos y OCR"),
    PHOTO_RESTORE("Restauración IA"),
    MIGRATION_MAP("Mapa Migratorio"),
    DNA_CM("Módulo ADN")
}

private data class PhotoFacePin(
    val id: String,
    val xFrac: Float,
    val yFrac: Float,
    val personId: String,
    val personName: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchiveMediaScreen(
    persons: List<PersonEntity>,
    events: List<EventEntity>,
    sources: List<SourceEntity>,
    aiOcrResult: AiAnalysisResult?,
    aiPhotoResult: AiAnalysisResult?,
    isAiLoading: Boolean,
    dnaCmInput: String,
    dnaEstimates: List<DnaRelationshipEstimate>,
    rawDnaSummary: RawDnaSummary?,
    onAddSource: (
        personId: String,
        title: String,
        repo: String,
        citation: String,
        docType: String,
        imageUri: String?,
        ocrText: String,
        taggedFaces: String
    ) -> Unit,
    onRunOcr: (title: String, hasImage: Boolean) -> Unit,
    onRunPhotoRestore: (personName: String, hasImage: Boolean) -> Unit,
    onUpdateDnaCm: (String) -> Unit,
    onParseRawDna: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var subTab by remember { mutableStateOf(ArchiveSubTab.DOCS_OCR) }

    var docTitle by remember { mutableStateOf("") }
    var docRepo by remember { mutableStateOf("") }
    var docCitation by remember { mutableStateOf("") }
    var docTaggedFaces by remember { mutableStateOf("") }
    var docImageUri by remember { mutableStateOf<String?>(null) }
    var facePins by remember { mutableStateOf<List<PhotoFacePin>>(emptyList()) }
    var pendingPinCoords by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var photoBoxSize by remember { mutableStateOf(IntSize.Zero) }
    var selectedPersonId by remember(persons) { mutableStateOf(persons.firstOrNull()?.id ?: "") }
    var personExpanded by remember { mutableStateOf(false) }

    var restoreImageUri by remember { mutableStateOf<String?>(null) }

    val docPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) docImageUri = uri.toString() }

    val restorePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) restoreImageUri = uri.toString() }

    val rawDnaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (!text.isNullOrBlank()) onParseRawDna(text)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("archive_media_screen")
    ) {
        item {
            Text("Archivo Documental, Mapa y ADN", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                ArchiveSubTab.entries.forEach { t ->
                    FilterChip(
                        selected = subTab == t,
                        onClick = { subTab = t },
                        label = { Text(t.label) },
                        modifier = Modifier.testTag("archive_subtab_${t.name.lowercase()}")
                    )
                }
            }
        }

        if (isAiLoading) {
            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
        }

        when (subTab) {
            ArchiveSubTab.DOCS_OCR -> {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Digitalizar Acta o Documento + Etiquetado", style = MaterialTheme.typography.titleMedium)
                            ExposedDropdownMenuBox(expanded = personExpanded, onExpandedChange = { personExpanded = it }) {
                                val currentP = persons.firstOrNull { it.id == selectedPersonId }
                                OutlinedTextField(
                                    value = currentP?.fullName ?: "Seleccionar persona",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Persona vinculada") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = personExpanded) },
                                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                                )
                                ExposedDropdownMenu(expanded = personExpanded, onDismissRequest = { personExpanded = false }) {
                                    persons.forEach { p ->
                                        DropdownMenuItem(
                                            text = { Text(p.fullName) },
                                            onClick = {
                                                selectedPersonId = p.id
                                                personExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = docTitle,
                                onValueChange = { docTitle = it },
                                label = { Text("Título del documento (ej. Acta Bautismal 1921)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = docRepo,
                                onValueChange = { docRepo = it },
                                label = { Text("Archivo / Repositorio") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = docCitation,
                                onValueChange = { docCitation = it },
                                label = { Text("Cita o folio") },
                                maxLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = docTaggedFaces,
                                onValueChange = { docTaggedFaces = it },
                                label = { Text("Rostros etiquetados (separados por coma)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                "Toca cualquier rostro en la fotografía para vincularlo a un perfil:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                    .onSizeChanged { photoBoxSize = it }
                                    .pointerInput(Unit) {
                                        detectTapGestures { tapOffset ->
                                            if (photoBoxSize.width > 0 && photoBoxSize.height > 0) {
                                                val xf = (tapOffset.x / photoBoxSize.width.toFloat()).coerceIn(0.08f, 0.92f)
                                                val yf = (tapOffset.y / photoBoxSize.height.toFloat()).coerceIn(0.10f, 0.88f)
                                                pendingPinCoords = xf to yf
                                            }
                                        }
                                    }
                                    .testTag("photo_face_tagging_area")
                            ) {
                                if (docImageUri != null) {
                                    AsyncImage(
                                        model = docImageUri,
                                        contentDescription = "Documento o foto grupal para etiquetar rostros",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_vintage_portrait),
                                        contentDescription = "Retrato de archivo para etiquetar rostros",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                facePins.forEach { pin ->
                                    val px = (pin.xFrac * photoBoxSize.width).roundToInt()
                                    val py = (pin.yFrac * photoBoxSize.height).roundToInt()
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                                        shadowElevation = 4.dp,
                                        modifier = Modifier
                                            .offset { IntOffset((px - 44).coerceAtLeast(4), (py - 20).coerceAtLeast(4)) }
                                            .minimumInteractiveComponentSize()
                                            .clickable {
                                                facePins = facePins.filterNot { it.id == pin.id }
                                                docTaggedFaces = facePins.joinToString(", ") {
                                                    "${it.personName} (${(it.xFrac * 100).roundToInt()}%, ${(it.yFrac * 100).roundToInt()}%)"
                                                }
                                            }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.secondary)
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                pin.personName,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Quitar etiqueta de ${pin.personName}",
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.Face, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(4.dp))
                                        Text("${facePins.size} rostro(s) etiquetado(s)", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        docPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Foto acta")
                                }
                                OutlinedButton(
                                    onClick = { onRunOcr(docTitle.ifBlank { "Acta Histórica" }, docImageUri != null) },
                                    modifier = Modifier.weight(1f).testTag("run_ocr_button")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Indexar OCR")
                                }
                            }
                            Button(
                                onClick = {
                                    onAddSource(
                                        selectedPersonId,
                                        docTitle,
                                        docRepo,
                                        docCitation,
                                        "ACTA",
                                        docImageUri,
                                        aiOcrResult?.content ?: "",
                                        docTaggedFaces
                                    )
                                    docTitle = ""; docRepo = ""; docCitation = ""; docTaggedFaces = ""; docImageUri = null; facePins = emptyList()
                                },
                                enabled = docTitle.isNotBlank() && selectedPersonId.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Guardar fuente documental")
                            }
                        }
                    }
                }

                if (aiOcrResult != null) {
                    item { AiResultNoticeCard(result = aiOcrResult) }
                }

                item {
                    Text("Fuentes e Índices Guardados (${sources.size})", style = MaterialTheme.typography.titleLarge)
                }

                items(sources, key = { it.id }) { src ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(src.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            if (src.repositoryName.isNotBlank()) {
                                Text(src.repositoryName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            if (src.citationText.isNotBlank()) {
                                Text(src.citationText, style = MaterialTheme.typography.bodySmall)
                            }
                            if (src.taggedFacesSummary.isNotBlank()) {
                                Text("Rostros: ${src.taggedFacesSummary}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                            }
                            if (src.ocrExtractedText.isNotBlank()) {
                                Text(src.ocrExtractedText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            ArchiveSubTab.PHOTO_RESTORE -> {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.PhotoFilter, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                                Spacer(Modifier.width(8.dp))
                                Text("Restauración y Colorización de Fotos Antiguas", style = MaterialTheme.typography.titleMedium)
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            ) {
                                if (restoreImageUri != null) {
                                    AsyncImage(
                                        model = restoreImageUri,
                                        contentDescription = "Foto antigua seleccionada",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_vintage_portrait),
                                        contentDescription = "Retrato de muestra",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        restorePhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Elegir foto")
                                }
                                Button(
                                    onClick = {
                                        val pName = persons.firstOrNull { it.id == selectedPersonId }?.fullName ?: "Ancestro"
                                        onRunPhotoRestore(pName, restoreImageUri != null)
                                    },
                                    modifier = Modifier.weight(1f).testTag("run_photo_restore_button")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Analizar IA")
                                }
                            }
                        }
                    }
                }
                if (aiPhotoResult != null) {
                    item { AiResultNoticeCard(result = aiPhotoResult) }
                }
            }

            ArchiveSubTab.MIGRATION_MAP -> {
                item {
                    MigrationWorldMapCard(events = events, persons = persons)
                }
                val geoEvents = events.filter { it.latitude != null && it.longitude != null }
                items(geoEvents, key = { it.id }) { ev ->
                    val pName = persons.firstOrNull { it.id == ev.personId }?.fullName ?: "Familiar"
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(Icons.Default.Map, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${ev.placeNormalized} · ${ev.dateDisplay}", style = MaterialTheme.typography.titleSmall)
                                Text("$pName · ${ev.description}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            ArchiveSubTab.DNA_CM -> {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Biotech, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text("Calculadora de Segmentos Compartidos (cM)", style = MaterialTheme.typography.titleMedium)
                            }
                            OutlinedTextField(
                                value = dnaCmInput,
                                onValueChange = onUpdateDnaCm,
                                label = { Text("ADN compartido (centimorgans - cM)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("dna_cm_input")
                            )
                            dnaEstimates.forEach { est ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.padding(10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(est.relationship, style = MaterialTheme.typography.titleSmall)
                                            Text("Rango típico: ${est.typicalRangeCm}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        Text(
                                            est.probabilityLabel,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Inspector RAW DNA (23andMe / Ancestry / MyHeritage)", style = MaterialTheme.typography.titleMedium)
                            OutlinedButton(
                                onClick = { rawDnaPicker.launch(arrayOf("text/*", "*/*")) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Cargar archivo RAW DNA (.txt / .csv)")
                            }
                            if (rawDnaSummary != null) {
                                Text(
                                    "Proveedor: ${rawDnaSummary.providerDetected} · ${rawDnaSummary.totalSnps} SNPs · ${rawDnaSummary.chromosomesPresent} cromosomas",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                rawDnaSummary.sampleMarkers.forEach { marker ->
                                    Text(marker, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (pendingPinCoords != null) {
        val (xf, yf) = pendingPinCoords!!
        AlertDialog(
            onDismissRequest = { pendingPinCoords = null },
            title = { Text("Etiquetar rostro en fotografía") },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.heightIn(max = 280.dp)
                ) {
                    items(persons, key = { it.id }) { person ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val newPin = PhotoFacePin(
                                        id = "${person.id}_${System.currentTimeMillis()}",
                                        xFrac = xf,
                                        yFrac = yf,
                                        personId = person.id,
                                        personName = person.fullName
                                    )
                                    facePins = facePins + newPin
                                    docTaggedFaces = facePins.joinToString(", ") {
                                        "${it.personName} (${(it.xFrac * 100).roundToInt()}%, ${(it.yFrac * 100).roundToInt()}%)"
                                    }
                                    pendingPinCoords = null
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(Icons.Default.Face, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Text(person.fullName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { pendingPinCoords = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun MigrationWorldMapCard(
    events: List<EventEntity>,
    persons: List<PersonEntity>
) {
    val geoEvents = remember(events) {
        events.filter { it.latitude != null && it.longitude != null }
            .sortedBy { it.yearApprox ?: 9999 }
    }
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val outline = MaterialTheme.colorScheme.outline

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Mapa Histórico de Migración Atlántica", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Trazado cronológico de nacimientos y migraciones (${geoEvents.size} hitos geolocalizados).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(surfaceVariant.copy(alpha = 0.55f), surfaceVariant.copy(alpha = 0.25f))
                        )
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Bounds focused on Americas + Western Europe: lon [-90..15], lat [5..52]
                    fun project(lat: Double, lon: Double): Offset {
                        val nx = ((lon - (-90.0)) / (15.0 - (-90.0))).toFloat().coerceIn(0.05f, 0.95f)
                        val ny = (1.0 - (lat - 5.0) / (52.0 - 5.0)).toFloat().coerceIn(0.08f, 0.92f)
                        return Offset(nx * size.width, ny * size.height)
                    }

                    // Subtle latitude/longitude graticule
                    for (i in 1..4) {
                        val x = size.width * i / 5f
                        drawLine(outline.copy(alpha = 0.2f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
                        val y = size.height * i / 5f
                        drawLine(outline.copy(alpha = 0.2f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }

                    // Simplified schematic continent silhouettes (Americas / Iberia)
                    val americasPath = Path().apply {
                        moveTo(size.width * 0.08f, size.height * 0.14f)
                        lineTo(size.width * 0.28f, size.height * 0.22f)
                        lineTo(size.width * 0.24f, size.height * 0.55f)
                        lineTo(size.width * 0.34f, size.height * 0.84f)
                        lineTo(size.width * 0.18f, size.height * 0.90f)
                        lineTo(size.width * 0.06f, size.height * 0.45f)
                        close()
                    }
                    drawPath(americasPath, color = primary.copy(alpha = 0.12f))

                    val europePath = Path().apply {
                        moveTo(size.width * 0.72f, size.height * 0.12f)
                        lineTo(size.width * 0.95f, size.height * 0.10f)
                        lineTo(size.width * 0.96f, size.height * 0.42f)
                        lineTo(size.width * 0.78f, size.height * 0.44f)
                        close()
                    }
                    drawPath(europePath, color = tertiary.copy(alpha = 0.14f))

                    val points = geoEvents.map { project(it.latitude!!, it.longitude!!) }
                    for (i in 0 until points.lastIndex) {
                        val a = points[i]
                        val b = points[i + 1]
                        val ctrl = Offset((a.x + b.x) / 2f, minOf(a.y, b.y) - 28.dp.toPx())
                        val arc = Path().apply {
                            moveTo(a.x, a.y)
                            quadraticTo(ctrl.x, ctrl.y, b.x, b.y)
                        }
                        drawPath(
                            path = arc,
                            color = secondary,
                            style = Stroke(
                                width = 2.2.dp.toPx(),
                                cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f))
                            )
                        )
                    }

                    points.forEach { pt ->
                        drawCircle(color = primary.copy(alpha = 0.25f), radius = 11.dp.toPx(), center = pt)
                        drawCircle(color = primary, radius = 5.5.dp.toPx(), center = pt)
                    }
                }
            }
        }
    }
}
