package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PhotoFilter
import androidx.compose.material.icons.filled.PlayCircle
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
import androidx.compose.material3.IconButton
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
import com.example.R
import com.example.data.local.EventEntity
import com.example.data.local.MediaKind
import com.example.data.local.PersonEntity
import com.example.data.local.SourceEntity
import com.example.data.repository.AiAnalysisResult
import com.example.domain.genealogy.DnaRelationshipEstimate
import com.example.domain.genealogy.RawDnaSummary
import kotlin.math.roundToInt

private enum class ArchiveSubTab(val label: String) {
    DOCS_OCR("Historias, Fotos y Videos"),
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ArchiveMediaScreen(
    persons: List<PersonEntity>,
    events: List<EventEntity>,
    sources: List<SourceEntity>,
    aiOcrResult: AiAnalysisResult?,
    aiPhotoResult: AiAnalysisResult?,
    aiChronicleResult: AiAnalysisResult?,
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
        mediaKind: MediaKind,
        imageUri: String?,
        externalUrl: String,
        storyText: String,
        ocrText: String,
        taggedFaces: String
    ) -> Unit,
    onUpdateSource: (SourceEntity) -> Unit,
    onDeleteSource: (SourceEntity) -> Unit,
    onRunOcr: (title: String, hasImage: Boolean) -> Unit,
    onRunPhotoRestore: (personName: String, hasImage: Boolean) -> Unit,
    onBuildStoryChronicle: (personId: String) -> Unit,
    onUpdateDnaCm: (String) -> Unit,
    onParseRawDna: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var subTab by remember { mutableStateOf(ArchiveSubTab.DOCS_OCR) }

    var docTitle by remember { mutableStateOf("") }
    var docRepo by remember { mutableStateOf("") }
    var docCitation by remember { mutableStateOf("") }
    var docExternalUrl by remember { mutableStateOf("") }
    var docStoryText by remember { mutableStateOf("") }
    var docMediaKind by remember { mutableStateOf(MediaKind.PHOTO) }
    var docTaggedFaces by remember { mutableStateOf("") }
    var docImageUri by remember { mutableStateOf<String?>(null) }
    var facePins by remember { mutableStateOf<List<PhotoFacePin>>(emptyList()) }
    var pendingPinCoords by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var photoBoxSize by remember { mutableStateOf(IntSize.Zero) }
    var selectedPersonId by remember(persons) { mutableStateOf(persons.firstOrNull()?.id ?: "") }
    var personExpanded by remember { mutableStateOf(false) }
    var editingSource by remember { mutableStateOf<SourceEntity?>(null) }

    var restoreImageUri by remember { mutableStateOf<String?>(null) }

    // Supports both Photos and Videos with zero broad storage permissions
    val docPhotoVideoPicker = rememberLauncherForActivityResult(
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
            Text("Historias, Fotos, Videos y ADN", style = MaterialTheme.typography.headlineMedium)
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
                            Text("Subir Historia, Foto, Video o Enlace de Redes", style = MaterialTheme.typography.titleMedium)
                            ExposedDropdownMenuBox(expanded = personExpanded, onExpandedChange = { personExpanded = it }) {
                                val currentP = persons.firstOrNull { it.id == selectedPersonId }
                                OutlinedTextField(
                                    value = currentP?.fullName ?: "Seleccionar persona",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Persona conectada") },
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
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MediaKind.entries.forEach { mk ->
                                    FilterChip(
                                        selected = docMediaKind == mk,
                                        onClick = { docMediaKind = mk },
                                        label = { Text(mk.labelEs) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = docTitle,
                                onValueChange = { docTitle = it },
                                label = { Text("Título (ej. Video boda 1984 / Historia familiar)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("archive_doc_title_input")
                            )
                            OutlinedTextField(
                                value = docStoryText,
                                onValueChange = { docStoryText = it },
                                label = { Text("Historia / relato / descripción") },
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = docExternalUrl,
                                onValueChange = { docExternalUrl = it },
                                label = { Text("Enlace en redes (YouTube, Instagram, Facebook, TikTok)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = docRepo,
                                onValueChange = { docRepo = it },
                                label = { Text("Archivo, álbum o red social") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = docCitation,
                                onValueChange = { docCitation = it },
                                label = { Text("Cita o folio (opcional)") },
                                singleLine = true,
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
                                "Toca cualquier rostro en la vista previa para etiquetarlo:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(176.dp)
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
                                        contentDescription = "Foto o video seleccionado",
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
                                            Text(pin.personName, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                            Spacer(Modifier.width(4.dp))
                                            Icon(Icons.Default.Close, contentDescription = "Quitar etiqueta", modifier = Modifier.size(12.dp))
                                        }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.Face, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(4.dp))
                                        Text("${facePins.size} rostro(s)", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        docPhotoVideoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                        )
                                    },
                                    modifier = Modifier.testTag("pick_photo_video_btn")
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Foto o Video")
                                }
                                OutlinedButton(
                                    onClick = { onRunOcr(docTitle.ifBlank { "Acta Histórica" }, docImageUri != null) },
                                    modifier = Modifier.testTag("run_ocr_button")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Indexar OCR")
                                }
                                OutlinedButton(
                                    onClick = { if (selectedPersonId.isNotBlank()) onBuildStoryChronicle(selectedPersonId) },
                                    modifier = Modifier.testTag("build_chronicle_ai_btn")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Crónica IA")
                                }
                            }
                            Button(
                                onClick = {
                                    onAddSource(
                                        selectedPersonId,
                                        docTitle,
                                        docRepo,
                                        docCitation,
                                        docMediaKind.name,
                                        docMediaKind,
                                        docImageUri,
                                        docExternalUrl,
                                        docStoryText,
                                        aiOcrResult?.content ?: "",
                                        docTaggedFaces
                                    )
                                    docTitle = ""; docRepo = ""; docCitation = ""; docExternalUrl = ""
                                    docStoryText = ""; docTaggedFaces = ""; docImageUri = null; facePins = emptyList()
                                },
                                enabled = docTitle.isNotBlank() && selectedPersonId.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().testTag("save_source_story_btn")
                            ) {
                                Text("Guardar historia / archivo")
                            }
                        }
                    }
                }

                if (aiOcrResult != null) {
                    item { AiResultNoticeCard(result = aiOcrResult) }
                }
                if (aiChronicleResult != null) {
                    item { AiResultNoticeCard(result = aiChronicleResult) }
                }

                item {
                    Text("Historias y Archivos Guardados (${sources.size})", style = MaterialTheme.typography.titleLarge)
                }

                items(sources, key = { it.id }) { src ->
                    val ownerName = persons.firstOrNull { it.id == src.personId }?.fullName ?: "Familiar"
                    val kindLabel = MediaKind.entries.firstOrNull { it.name == src.mediaKind }?.labelEs ?: src.documentType
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        imageVector = if (src.mediaKind == MediaKind.VIDEO.name) Icons.Default.PlayCircle else Icons.Default.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(src.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                Row {
                                    IconButton(onClick = { editingSource = src }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Editar historia o cambiar conexión")
                                    }
                                    IconButton(onClick = { onDeleteSource(src) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Eliminar registro", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                            Text("$kindLabel · Conectado a: $ownerName", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            if (src.storyText.isNotBlank()) {
                                Text(src.storyText, style = MaterialTheme.typography.bodySmall)
                            }
                            if (src.repositoryName.isNotBlank() || src.citationText.isNotBlank()) {
                                Text(
                                    listOf(src.repositoryName, src.citationText).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (src.externalUrl.isNotBlank()) {
                                OutlinedButton(onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(src.externalUrl)))
                                    }
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Abrir video / red social")
                                }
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

    editingSource?.let { src ->
        EditSourceStoryDialog(
            source = src,
            persons = persons,
            onDismiss = { editingSource = null },
            onSave = { updated ->
                onUpdateSource(updated)
                editingSource = null
            }
        )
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
