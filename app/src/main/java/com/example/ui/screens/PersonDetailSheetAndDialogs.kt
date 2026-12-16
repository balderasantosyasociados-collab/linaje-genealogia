package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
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
import com.example.data.local.SexType
import com.example.data.local.SourceEntity
import com.example.data.local.UnionType
import com.example.data.repository.RelativeAddKind
import com.example.domain.genealogy.KinshipResult
import java.util.UUID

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
    onClose: () -> Unit,
    onSetAsRoot: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onNavigateToPerson: (PersonEntity) -> Unit,
    onQuickAddRelative: (RelativeAddKind) -> Unit,
    onUpdatePhotoUri: (String) -> Unit,
    onAddEvent: (eventType: String, dateDisplay: String, isApprox: Boolean, place: String, desc: String) -> Unit,
    modifier: Modifier = Modifier
) {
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
                if (!isMasked && person.gedcomXref.isNotBlank()) {
                    Text(
                        text = "GEDCOM ${person.gedcomXref} · ${person.treeOrigin}",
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
            Text("Vincular familiar directo", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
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
            }

            // Connected relatives navigation chips
            val personMap = remember(allPersons) { allPersons.associateBy { it.id } }
            val parentLinks = familyChildren.filter { it.childId == person.id }
            val parents = parentLinks.flatMap { link ->
                val fam = families.firstOrNull { it.id == link.familyId }
                listOfNotNull(fam?.partner1Id, fam?.partner2Id).mapNotNull { pid ->
                    personMap[pid]?.let { it to link.relationshipType }
                }
            }
            val spouseFams = families.filter { it.partner1Id == person.id || it.partner2Id == person.id }
            val spouses = spouseFams.mapNotNull { fam ->
                val spId = if (fam.partner1Id == person.id) fam.partner2Id else fam.partner1Id
                spId?.let { personMap[it] }?.let { it to fam.unionType }
            }
            val childrenList = spouseFams.flatMap { fam ->
                familyChildren.filter { it.familyId == fam.id }.mapNotNull { link ->
                    personMap[link.childId]?.let { it to link.relationshipType }
                }
            }
            if (parents.isNotEmpty() || spouses.isNotEmpty() || childrenList.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text("Nodos conectados", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    parents.forEach { (rel, relType) ->
                        val relSuffix = if (relType != ChildRelationType.BIOLOGICAL.name) " (${relType.lowercase()})" else ""
                        FilterChip(
                            selected = false,
                            onClick = { onNavigateToPerson(rel) },
                            label = { Text("Padre/Madre: ${rel.givenNames}$relSuffix") }
                        )
                    }
                    spouses.forEach { (rel, _) ->
                        FilterChip(
                            selected = false,
                            onClick = { onNavigateToPerson(rel) },
                            label = { Text("Pareja: ${rel.givenNames}") }
                        )
                    }
                    childrenList.forEach { (rel, relType) ->
                        val relSuffix = if (relType != ChildRelationType.BIOLOGICAL.name) " (adopt.)" else ""
                        FilterChip(
                            selected = false,
                            onClick = { onNavigateToPerson(rel) },
                            label = { Text("Hijo/a: ${rel.givenNames}$relSuffix") }
                        )
                    }
                }
            }

            if (person.birthPlace.isNotBlank() || person.deathPlace.isNotBlank() || person.biography.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (person.birthPlace.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(6.dp))
                                Text("Nacimiento: ${person.birthPlace}", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        if (!person.isLiving && person.deathPlace.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(6.dp))
                                Text("Defunción: ${person.deathPlace}", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        if (person.biography.isNotBlank()) {
                            Text(person.biography, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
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
            Text("Fuentes y citas (${sources.size})", style = MaterialTheme.typography.titleMedium)
            if (sources.isEmpty()) {
                Text("Sin fuentes documentales vinculadas.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                sources.forEach { src ->
                    Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(vertical = 4.dp)) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(src.title, style = MaterialTheme.typography.labelLarge)
                            if (src.citationText.isNotBlank()) {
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
                    text = "Modo Público activo (GDPR / Ley 172-13): los datos personales, fechas exactas y biografía de personas vivas permanecen ocultos.",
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

@Composable
fun PersonEditorDialog(
    initial: PersonEntity?,
    onDismiss: () -> Unit,
    onSave: (PersonEntity, Boolean) -> Unit
) {
    BackHandler { onDismiss() }
    var given by remember { mutableStateOf(initial?.givenNames ?: "") }
    var surnames by remember { mutableStateOf(initial?.surnames ?: "") }
    var sex by remember { mutableStateOf(initial?.sex ?: SexType.MALE.name) }
    var isLiving by remember { mutableStateOf(initial?.isLiving ?: false) }
    var birthDate by remember { mutableStateOf(initial?.birthDateDisplay ?: "") }
    var isBirthApprox by remember { mutableStateOf(initial?.isBirthApprox ?: false) }
    var birthPlace by remember { mutableStateOf(initial?.birthPlace ?: "") }
    var deathDate by remember { mutableStateOf(initial?.deathDateDisplay ?: "") }
    var deathPlace by remember { mutableStateOf(initial?.deathPlace ?: "") }
    var bio by remember { mutableStateOf(initial?.biography ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) "Nueva persona en el árbol" else "Editar perfil",
                style = MaterialTheme.typography.headlineMedium
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = given,
                    onValueChange = { given = it },
                    label = { Text("Nombres") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("editor_given_input")
                )
                OutlinedTextField(
                    value = surnames,
                    onValueChange = { surnames = it },
                    label = { Text("Apellidos") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("editor_surname_input")
                )
                Text("Sexo", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(SexType.MALE, SexType.FEMALE, SexType.OTHER).forEach { s ->
                        FilterChip(
                            selected = sex == s.name,
                            onClick = { sex = s.name },
                            label = { Text(s.labelEs) }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Persona viva (privacidad automática)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isLiving, onCheckedChange = { isLiving = it })
                }
                OutlinedTextField(
                    value = birthDate,
                    onValueChange = { birthDate = it },
                    label = { Text("Fecha o año de nacimiento (ej. abt. 1920)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = isBirthApprox, onCheckedChange = { isBirthApprox = it })
                    Spacer(Modifier.width(8.dp))
                    Text("Fecha aproximada (abt.)", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = birthPlace,
                    onValueChange = { birthPlace = it },
                    label = { Text("Lugar de nacimiento") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!isLiving) {
                    OutlinedTextField(
                        value = deathDate,
                        onValueChange = { deathDate = it },
                        label = { Text("Fecha o año de defunción") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = deathPlace,
                        onValueChange = { deathPlace = it },
                        label = { Text("Lugar de defunción") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Notas biográficas") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bYear = Regex("\\b(1[0-9]{3}|20[0-2][0-9])\\b").find(birthDate)?.value?.toIntOrNull()
                    val dYear = Regex("\\b(1[0-9]{3}|20[0-2][0-9])\\b").find(deathDate)?.value?.toIntOrNull()
                    val entity = (initial ?: PersonEntity(
                        id = "p_${UUID.randomUUID().toString().take(8)}",
                        givenNames = "",
                        surnames = ""
                    )).copy(
                        givenNames = given.trim().ifBlank { "Sin nombre" },
                        surnames = surnames.trim().ifBlank { "Sin apellido" },
                        sex = sex,
                        isLiving = isLiving,
                        privacyLevel = if (isLiving) PrivacyLevel.PRIVATE_LIVING.name else PrivacyLevel.PUBLIC.name,
                        birthDateDisplay = birthDate.trim(),
                        birthYear = bYear,
                        isBirthApprox = isBirthApprox,
                        birthPlace = birthPlace.trim(),
                        deathDateDisplay = if (isLiving) "" else deathDate.trim(),
                        deathYear = if (isLiving) null else dYear,
                        deathPlace = if (isLiving) "" else deathPlace.trim(),
                        biography = bio.trim()
                    )
                    onSave(entity, initial == null)
                },
                enabled = given.isNotBlank() || surnames.isNotBlank(),
                modifier = Modifier.testTag("editor_save_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun AddRelativeDialog(
    anchorPerson: PersonEntity,
    relationKind: RelativeAddKind,
    onDismiss: () -> Unit,
    onConfirm: (
        givenNames: String,
        surnames: String,
        sex: String,
        isLiving: Boolean,
        birthYearStr: String,
        birthPlace: String,
        childRelationType: ChildRelationType,
        unionType: UnionType
    ) -> Unit
) {
    BackHandler { onDismiss() }
    var given by remember { mutableStateOf("") }
    var surnames by remember {
        mutableStateOf(if (relationKind == RelativeAddKind.SPOUSE) "" else anchorPerson.surnames)
    }
    var sex by remember { mutableStateOf(SexType.FEMALE.name) }
    var isLiving by remember { mutableStateOf(relationKind == RelativeAddKind.CHILD) }
    var birthYear by remember { mutableStateOf("") }
    var birthPlace by remember { mutableStateOf("") }
    var childRel by remember { mutableStateOf(ChildRelationType.BIOLOGICAL) }
    var unionType by remember { mutableStateOf(UnionType.MARRIAGE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir ${relationKind.labelEs}", style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text("Vinculado a: ${anchorPerson.fullName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                OutlinedTextField(
                    value = given,
                    onValueChange = { given = it },
                    label = { Text("Nombres") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("relative_given_input")
                )
                OutlinedTextField(
                    value = surnames,
                    onValueChange = { surnames = it },
                    label = { Text("Apellidos") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(SexType.MALE, SexType.FEMALE).forEach { s ->
                        FilterChip(selected = sex == s.name, onClick = { sex = s.name }, label = { Text(s.labelEs) })
                    }
                }
                if (relationKind == RelativeAddKind.SPOUSE) {
                    Text("Tipo de unión", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(UnionType.MARRIAGE, UnionType.COMMON_LAW, UnionType.DIVORCED).forEach { u ->
                            FilterChip(selected = unionType == u, onClick = { unionType = u }, label = { Text(u.labelEs) })
                        }
                    }
                } else {
                    Text("Vínculo filial", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(ChildRelationType.BIOLOGICAL, ChildRelationType.ADOPTED, ChildRelationType.FOSTER).forEach { cr ->
                            FilterChip(selected = childRel == cr, onClick = { childRel = cr }, label = { Text(cr.labelEs) })
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Persona viva", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isLiving, onCheckedChange = { isLiving = it })
                }
                OutlinedTextField(
                    value = birthYear,
                    onValueChange = { birthYear = it },
                    label = { Text("Año de nacimiento (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = birthPlace,
                    onValueChange = { birthPlace = it },
                    label = { Text("Lugar de nacimiento") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(given, surnames, sex, isLiving, birthYear, birthPlace, childRel, unionType)
                },
                enabled = given.isNotBlank(),
                modifier = Modifier.testTag("relative_confirm_button")
            ) { Text("Vincular") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun AddEventDialog(
    onDismiss: () -> Unit,
    onSave: (type: String, date: String, approx: Boolean, place: String, desc: String) -> Unit
) {
    BackHandler { onDismiss() }
    var selectedType by remember { mutableStateOf(EventType.MIGRATION) }
    var date by remember { mutableStateOf("") }
    var approx by remember { mutableStateOf(false) }
    var place by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuevo evento histórico") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(EventType.MIGRATION, EventType.BAPTISM, EventType.CENSUS).forEach { t ->
                        FilterChip(selected = selectedType == t, onClick = { selectedType = t }, label = { Text(t.labelEs) })
                    }
                }
                OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Fecha (ej. 1914 o abt. 1920)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = approx, onCheckedChange = { approx = it })
                    Spacer(Modifier.width(8.dp))
                    Text("Aproximada", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(value = place, onValueChange = { place = it }, label = { Text("Lugar normalizado") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Descripción") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selectedType.name, date, approx, place, desc) },
                enabled = place.isNotBlank() || date.isNotBlank()
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KinshipCalculatorDialog(
    persons: List<PersonEntity>,
    personAId: String?,
    personBId: String?,
    result: KinshipResult?,
    maskLiving: Boolean,
    onSelectPersons: (String?, String?) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    val visiblePersons = persons.filter { !(maskLiving && it.isLiving) }
    var expandA by remember { mutableStateOf(false) }
    var expandB by remember { mutableStateOf(false) }
    val personA = visiblePersons.firstOrNull { it.id == personAId }
    val personB = visiblePersons.firstOrNull { it.id == personBId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Calculadora de Parentesco (Grafo)", style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Recorre las relaciones padre/hijo, adopciones y matrimonios usando búsqueda BFS en grafo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ExposedDropdownMenuBox(expanded = expandA, onExpandedChange = { expandA = it }) {
                    OutlinedTextField(
                        value = personA?.fullName ?: "Seleccionar Persona A",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Persona A") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandA) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expandA, onDismissRequest = { expandA = false }) {
                        visiblePersons.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p.fullName) },
                                onClick = {
                                    onSelectPersons(p.id, personBId)
                                    expandA = false
                                }
                            )
                        }
                    }
                }
                ExposedDropdownMenuBox(expanded = expandB, onExpandedChange = { expandB = it }) {
                    OutlinedTextField(
                        value = personB?.fullName ?: "Seleccionar Persona B",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Persona B") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandB) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expandB, onDismissRequest = { expandB = false }) {
                        visiblePersons.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p.fullName) },
                                onClick = {
                                    onSelectPersons(personAId, p.id)
                                    expandB = false
                                }
                            )
                        }
                    }
                }
                if (result != null) {
                    HorizontalDivider()
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = result.relationshipLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            result.pathSteps.forEachIndexed { idx, step ->
                                Text(
                                    text = "${idx + 1}. $step",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}
