package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ChildRelationType
import com.example.data.local.EventEntity
import com.example.data.local.EventType
import com.example.data.local.FamilyChildEntity
import com.example.data.local.FamilyEntity
import com.example.data.local.PersonEntity
import com.example.data.local.PrivacyLevel
import com.example.data.local.SourceEntity
import com.example.data.repository.AiAnalysisResult
import com.example.data.repository.RelativeAddKind
import com.example.domain.genealogy.KinshipGraphEngine

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonDetailContent(
    person: PersonEntity,
    allPersons: List<PersonEntity>,
    families: List<FamilyEntity>,
    familyChildren: List<FamilyChildEntity>,
    events: List<EventEntity>,
    sources: List<SourceEntity>,
    maskLiving: Boolean,
    isRoot: Boolean,
    aiEnrichmentResult: AiAnalysisResult?,
    onClose: () -> Unit,
    onSetAsRoot: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onNavigateToPerson: (PersonEntity) -> Unit,
    onQuickAddRelative: (RelativeAddKind) -> Unit,
    onOpenConnectExisting: () -> Unit,
    onEditUnion: (FamilyEntity, String) -> Unit,
    onRunAiEnrichment: () -> Unit,
    onUpdatePhotoUri: (String) -> Unit,
    onAddEvent: (eventType: String, dateDisplay: String, isApprox: Boolean, place: String, desc: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isMasked = maskLiving && (person.isLiving || person.privacyLevel == PrivacyLevel.PRIVATE_LIVING.name)
    var showAddEvent by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUpdatePhotoUri(uri.toString())
        }
    }

    val relatives = remember(person.id, allPersons, families, familyChildren) {
        KinshipGraphEngine.resolveExtendedRelatives(person.id, allPersons, families, familyChildren)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), CircleShape)
                    .clickable(enabled = !isMasked) {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
            ) {
                when {
                    isMasked -> Icon(Icons.Default.Lock, contentDescription = "Privado", tint = MaterialTheme.colorScheme.primary)
                    !person.photoUri.isNullOrBlank() -> AsyncImage(
                        model = person.photoUri,
                        contentDescription = person.fullName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(64.dp)
                    )
                    else -> Image(
                        painter = painterResource(id = R.drawable.img_vintage_portrait),
                        contentDescription = "Retrato de archivo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(64.dp)
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isMasked) "Persona Viva (Privado)" else person.fullName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = person.lifeSpanLabel(maskLiving),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!isMasked) {
                    Text(
                        text = listOfNotNull(
                            person.gedcomXref.takeIf { it.isNotBlank() },
                            person.treeOrigin.takeIf { it.isNotBlank() }
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            IconButton(onClick = onClose, modifier = Modifier.testTag("detail_close_button")) {
                Icon(Icons.Default.Close, contentDescription = "Cerrar ficha")
            }
        }

        if (!isMasked) {
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.testTag("detail_pick_photo")
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Foto")
                }
                if (!isRoot) {
                    OutlinedButton(onClick = onSetAsRoot, modifier = Modifier.testTag("detail_set_root")) {
                        Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Fijar raíz")
                    }
                }
                OutlinedButton(onClick = onEdit, modifier = Modifier.testTag("detail_edit_person")) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Editar")
                }
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("detail_delete_person")
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Eliminar")
                }
            }

            Spacer(Modifier.height(12.dp))
            Text("Vincular familiar o múltiple cónyuge", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RelativeAddKind.entries.forEach { kind ->
                    FilterChip(
                        selected = false,
                        onClick = { onQuickAddRelative(kind) },
                        label = { Text("+ ${kind.labelEs.substringBefore(" /")}") }
                    )
                }
                FilterChip(
                    selected = false,
                    onClick = onOpenConnectExisting,
                    leadingIcon = { Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Conectar existente") },
                    modifier = Modifier.testTag("detail_connect_existing_btn")
                )
            }

            // Extended Connected Relatives
            val hasAnyRelative = relatives.parents.isNotEmpty() ||
                relatives.spouses.isNotEmpty() ||
                relatives.children.isNotEmpty() ||
                relatives.siblings.isNotEmpty() ||
                relatives.auntsUncles.isNotEmpty() ||
                relatives.grandparents.isNotEmpty() ||
                relatives.cousins.isNotEmpty()

            if (hasAnyRelative) {
                Spacer(Modifier.height(12.dp))
                Text("Familiares conectados", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    relatives.parents.forEach { (rel, relType) ->
                        val relSuffix = if (relType != ChildRelationType.BIOLOGICAL.name) " (${relType.lowercase()})" else ""
                        FilterChip(
                            selected = false,
                            onClick = { onNavigateToPerson(rel) },
                            label = { Text("Padre/Madre: ${rel.givenNames}$relSuffix") }
                        )
                    }
                    relatives.spouses.forEach { (rel, fam, uLabel) ->
                        FilterChip(
                            selected = false,
                            onClick = { onNavigateToPerson(rel) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { onEditUnion(fam, rel.givenNames) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Editar unión con ${rel.givenNames}", modifier = Modifier.size(14.dp))
                                }
                            },
                            label = { Text("$uLabel: ${rel.givenNames}") }
                        )
                    }
                    relatives.children.forEach { (rel, relType) ->
                        val relSuffix = if (relType != ChildRelationType.BIOLOGICAL.name) " (adopt.)" else ""
                        FilterChip(
                            selected = false,
                            onClick = { onNavigateToPerson(rel) },
                            label = { Text("Hijo/a: ${rel.givenNames}$relSuffix") }
                        )
                    }
                    relatives.siblings.forEach { (rel, isHalf) ->
                        FilterChip(
                            selected = false,
                            onClick = { onNavigateToPerson(rel) },
                            label = { Text("${if (isHalf) "Medio hno/a" else "Hermano/a"}: ${rel.givenNames}") }
                        )
                    }
                    relatives.auntsUncles.forEach { rel ->
                        FilterChip(
                            selected = false,
                            onClick = { onNavigateToPerson(rel) },
                            label = { Text("Tío/a: ${rel.givenNames}") }
                        )
                    }
                    relatives.grandparents.forEach { rel ->
                        FilterChip(
                            selected = false,
                            onClick = { onNavigateToPerson(rel) },
                            label = { Text("Abuelo/a: ${rel.givenNames}") }
                        )
                    }
                    relatives.cousins.forEach { rel ->
                        FilterChip(
                            selected = false,
                            onClick = { onNavigateToPerson(rel) },
                            label = { Text("Primo/a: ${rel.givenNames}") }
                        )
                    }
                }
            }

            // Location, Nationality, Address & Social Network Links Card
            val hasBioInfo = person.birthPlace.isNotBlank() ||
                person.deathPlace.isNotBlank() ||
                person.nationality.isNotBlank() ||
                person.currentAddress.isNotBlank() ||
                person.residenceLocation.isNotBlank() ||
                person.socialLinks.isNotBlank() ||
                person.biography.isNotBlank()

            if (hasBioInfo) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (person.nationality.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(6.dp))
                                Text("Nacionalidad: ${person.nationality}", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        if (person.birthPlace.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(6.dp))
                                Text("Nacimiento: ${person.birthPlace}", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        if (person.currentAddress.isNotBlank() || person.residenceLocation.isNotBlank()) {
                            val locStr = listOf(person.currentAddress, person.residenceLocation)
                                .filter { it.isNotBlank() }.joinToString(" · ")
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Dirección / Ubicación: $locStr", style = MaterialTheme.typography.bodyMedium)
                                }
                                TextButton(onClick = {
                                    runCatching {
                                        val geoUri = Uri.parse("geo:0,0?q=${Uri.encode(locStr)}")
                                        context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                                    }
                                }) {
                                    Text("Mapa")
                                }
                            }
                        }
                        if (!person.isLiving && person.deathPlace.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(6.dp))
                                Text("Defunción: ${person.deathPlace}", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        if (person.socialLinks.isNotBlank()) {
                            val links = person.socialLinks.lines().map { it.trim() }.filter { it.isNotBlank() }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                links.forEach { rawLink ->
                                    val url = Regex("https?://\\S+").find(rawLink)?.value ?: rawLink
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            if (url.startsWith("http", ignoreCase = true)) {
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                }
                                            }
                                        },
                                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                        label = { Text(rawLink.take(36)) }
                                    )
                                }
                            }
                        }
                        if (person.biography.isNotBlank()) {
                            Text(person.biography, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onRunAiEnrichment,
                modifier = Modifier.fillMaxWidth().testTag("detail_ai_enrich_btn")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Entrelazar y construir mejora con IA")
            }

            if (aiEnrichmentResult != null) {
                Spacer(Modifier.height(8.dp))
                AiResultNoticeCard(result = aiEnrichmentResult)
            }

            Spacer(Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Eventos vitales y migraciones (${events.size})", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { showAddEvent = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Añadir")
                }
            }
            if (events.isEmpty()) {
                Text(
                    "Sin eventos adicionales registrados.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                events.forEach { ev ->
                    val evLabel = EventType.entries.firstOrNull { it.name == ev.eventType }?.labelEs ?: ev.eventType
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("$evLabel · ${ev.dateDisplay.ifBlank { "Fecha s/d" }}", style = MaterialTheme.typography.labelLarge)
                            if (ev.placeNormalized.isNotBlank()) {
                                Text(ev.placeNormalized, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text("Historias, medios y fuentes (${sources.size})", style = MaterialTheme.typography.titleMedium)
            if (sources.isEmpty()) {
                Text("Sin fuentes ni historias vinculadas.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                sources.forEach { src ->
                    Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(vertical = 4.dp)) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(src.title, style = MaterialTheme.typography.labelLarge)
                            if (src.storyText.isNotBlank()) {
                                Text(src.storyText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else if (src.citationText.isNotBlank()) {
                                Text(src.citationText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        } else {
            Spacer(Modifier.height(16.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Modo Público activo (GDPR / Ley 172-13): los datos personales, direcciones, enlaces, fechas exactas y biografía de personas vivas permanecen ocultos.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showAddEvent) {
        AddEventDialog(
            onDismiss = { showAddEvent = false },
            onSave = { type, date, approx, place, desc ->
                onAddEvent(type, date, approx, place, desc)
                showAddEvent = false
            }
        )
    }

    if (showDeleteConfirm) {
        BackHandler { showDeleteConfirm = false }
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Eliminar perfil del árbol") },
            text = {
                Text(
                    "Se eliminará a ${person.fullName} junto con sus vínculos directos. Podrás revertirlo desde el historial de Auditoría."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_person_btn")
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancelar") }
            }
        )
    }
}
