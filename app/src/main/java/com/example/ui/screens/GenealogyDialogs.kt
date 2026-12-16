package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ChildRelationType
import com.example.data.local.EventType
import com.example.data.local.FamilyEntity
import com.example.data.local.PersonEntity
import com.example.data.local.PrivacyLevel
import com.example.data.local.SexType
import com.example.data.local.UnionType
import com.example.data.repository.RelativeAddKind
import com.example.domain.genealogy.KinshipResult
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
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
    var nationality by remember { mutableStateOf(initial?.nationality ?: "") }
    var currentAddress by remember { mutableStateOf(initial?.currentAddress ?: "") }
    var residenceLocation by remember { mutableStateOf(initial?.residenceLocation ?: "") }
    var socialLinks by remember { mutableStateOf(initial?.socialLinks ?: "") }
    var treeOrigin by remember { mutableStateOf(initial?.treeOrigin ?: "Linaje Local") }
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
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                OutlinedTextField(
                    value = nationality,
                    onValueChange = { nationality = it },
                    label = { Text("Nacionalidad") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = currentAddress,
                    onValueChange = { currentAddress = it },
                    label = { Text("Dirección física") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = residenceLocation,
                    onValueChange = { residenceLocation = it },
                    label = { Text("Ubicación / Ciudad y país") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = socialLinks,
                    onValueChange = { socialLinks = it },
                    label = { Text("Enlaces redes / fotos o videos (uno por línea)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = treeOrigin,
                    onValueChange = { treeOrigin = it },
                    label = { Text("Rama / Árbol de origen") },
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
                    label = { Text("Notas biográficas e historia") },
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
                        nationality = nationality.trim(),
                        currentAddress = currentAddress.trim(),
                        residenceLocation = residenceLocation.trim(),
                        socialLinks = socialLinks.trim(),
                        treeOrigin = treeOrigin.trim().ifBlank { "Linaje Local" },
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

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AddRelativeDialog(
    anchorPerson: PersonEntity,
    relationKind: RelativeAddKind,
    anchorFamilies: List<FamilyEntity>,
    allPersons: List<PersonEntity>,
    onDismiss: () -> Unit,
    onConfirm: (
        givenNames: String,
        surnames: String,
        sex: String,
        isLiving: Boolean,
        birthYearStr: String,
        birthPlace: String,
        childRelationType: ChildRelationType,
        unionType: UnionType,
        targetFamilyId: String?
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
    var selectedFamilyId by remember(anchorFamilies) {
        mutableStateOf(anchorFamilies.firstOrNull()?.id)
    }
    var expandFam by remember { mutableStateOf(false) }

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
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(UnionType.MARRIAGE, UnionType.COMMON_LAW, UnionType.CIVIL_UNION, UnionType.DIVORCED).forEach { u ->
                            FilterChip(selected = unionType == u, onClick = { unionType = u }, label = { Text(u.labelEs) })
                        }
                    }
                } else {
                    if (relationKind == RelativeAddKind.CHILD && anchorFamilies.size > 1) {
                        ExposedDropdownMenuBox(expanded = expandFam, onExpandedChange = { expandFam = it }) {
                            val activeFam = anchorFamilies.firstOrNull { it.id == selectedFamilyId }
                            val partnerId = if (activeFam?.partner1Id == anchorPerson.id) activeFam.partner2Id else activeFam?.partner1Id
                            val partnerName = allPersons.firstOrNull { it.id == partnerId }?.fullName ?: "Solo ${anchorPerson.givenNames}"
                            OutlinedTextField(
                                value = "Con $partnerName (${activeFam?.marriageDate?.ifBlank { "unión" } ?: ""})",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Con qué pareja / unión") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandFam) },
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                            )
                            ExposedDropdownMenu(expanded = expandFam, onDismissRequest = { expandFam = false }) {
                                anchorFamilies.forEach { fam ->
                                    val pid = if (fam.partner1Id == anchorPerson.id) fam.partner2Id else fam.partner1Id
                                    val pName = allPersons.firstOrNull { it.id == pid }?.fullName ?: "Sin segundo cónyuge"
                                    DropdownMenuItem(
                                        text = { Text("Con $pName (${fam.marriageDate.ifBlank { fam.unionType }})") },
                                        onClick = {
                                            selectedFamilyId = fam.id
                                            expandFam = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                    Text("Vínculo filial", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(ChildRelationType.BIOLOGICAL, ChildRelationType.ADOPTED, ChildRelationType.FOSTER, ChildRelationType.STEP).forEach { cr ->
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
                    onConfirm(given, surnames, sex, isLiving, birthYear, birthPlace, childRel, unionType, selectedFamilyId)
                },
                enabled = given.isNotBlank(),
                modifier = Modifier.testTag("relative_confirm_button")
            ) { Text("Vincular") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ConnectExistingRelativeDialog(
    anchorPerson: PersonEntity,
    allPersons: List<PersonEntity>,
    anchorFamilies: List<FamilyEntity>,
    onDismiss: () -> Unit,
    onConfirm: (
        targetPersonId: String,
        relationKind: RelativeAddKind,
        targetFamilyId: String?,
        childRelationType: ChildRelationType,
        unionType: UnionType,
        marriageDate: String,
        marriagePlace: String
    ) -> Unit
) {
    BackHandler { onDismiss() }
    val candidates = remember(allPersons, anchorPerson.id) {
        allPersons.filter { it.id != anchorPerson.id }
    }
    var selectedTargetId by remember(candidates) { mutableStateOf(candidates.firstOrNull()?.id ?: "") }
    var expandTarget by remember { mutableStateOf(false) }
    var relationKind by remember { mutableStateOf(RelativeAddKind.SPOUSE) }
    var unionType by remember { mutableStateOf(UnionType.MARRIAGE) }
    var childRelationType by remember { mutableStateOf(ChildRelationType.BIOLOGICAL) }
    var selectedFamilyId by remember(anchorFamilies) { mutableStateOf(anchorFamilies.firstOrNull()?.id) }
    var marriageDate by remember { mutableStateOf("") }
    var marriagePlace by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Conectar persona existente", style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    "Permite añadir otra esposa o esposo para ${anchorPerson.givenNames}, o conectar hijos/padres existentes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RelativeAddKind.entries.forEach { k ->
                        FilterChip(
                            selected = relationKind == k,
                            onClick = { relationKind = k },
                            label = { Text(k.labelEs.substringBefore(" /")) }
                        )
                    }
                }
                ExposedDropdownMenuBox(expanded = expandTarget, onExpandedChange = { expandTarget = it }) {
                    val chosen = candidates.firstOrNull { it.id == selectedTargetId }
                    OutlinedTextField(
                        value = chosen?.let { "${it.fullName} (${it.treeOrigin})" } ?: "Sin personas disponibles",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Persona a conectar") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandTarget) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expandTarget, onDismissRequest = { expandTarget = false }) {
                        candidates.forEach { p ->
                            DropdownMenuItem(
                                text = { Text("${p.fullName} · ${p.treeOrigin}") },
                                onClick = {
                                    selectedTargetId = p.id
                                    expandTarget = false
                                }
                            )
                        }
                    }
                }
                if (relationKind == RelativeAddKind.SPOUSE) {
                    Text("Tipo de unión", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(UnionType.MARRIAGE, UnionType.COMMON_LAW, UnionType.CIVIL_UNION, UnionType.DIVORCED).forEach { u ->
                            FilterChip(selected = unionType == u, onClick = { unionType = u }, label = { Text(u.labelEs) })
                        }
                    }
                    OutlinedTextField(
                        value = marriageDate,
                        onValueChange = { marriageDate = it },
                        label = { Text("Fecha de unión (opcional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = marriagePlace,
                        onValueChange = { marriagePlace = it },
                        label = { Text("Lugar de unión (opcional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    if (relationKind == RelativeAddKind.CHILD && anchorFamilies.size > 1) {
                        Text("Asignar a unión:", style = MaterialTheme.typography.labelLarge)
                        anchorFamilies.forEach { fam ->
                            val pid = if (fam.partner1Id == anchorPerson.id) fam.partner2Id else fam.partner1Id
                            val pName = allPersons.firstOrNull { it.id == pid }?.fullName ?: "Solo ${anchorPerson.givenNames}"
                            FilterChip(
                                selected = selectedFamilyId == fam.id,
                                onClick = { selectedFamilyId = fam.id },
                                label = { Text("Con $pName") }
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(ChildRelationType.BIOLOGICAL, ChildRelationType.ADOPTED, ChildRelationType.STEP).forEach { cr ->
                            FilterChip(selected = childRelationType == cr, onClick = { childRelationType = cr }, label = { Text(cr.labelEs) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        selectedTargetId,
                        relationKind,
                        selectedFamilyId,
                        childRelationType,
                        unionType,
                        marriageDate,
                        marriagePlace
                    )
                },
                enabled = selectedTargetId.isNotBlank(),
                modifier = Modifier.testTag("connect_existing_confirm_btn")
            ) { Text("Conectar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditUnionDialog(
    family: FamilyEntity,
    partnerName: String,
    onDismiss: () -> Unit,
    onConfirm: (unionType: UnionType, marriageDate: String, marriagePlace: String) -> Unit
) {
    BackHandler { onDismiss() }
    var unionType by remember(family) {
        mutableStateOf(UnionType.entries.firstOrNull { it.name == family.unionType } ?: UnionType.MARRIAGE)
    }
    var date by remember(family) { mutableStateOf(family.marriageDate) }
    var place by remember(family) { mutableStateOf(family.marriagePlace) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar unión con $partnerName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UnionType.entries.forEach { u ->
                        FilterChip(selected = unionType == u, onClick = { unionType = u }, label = { Text(u.labelEs) })
                    }
                }
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Fecha de matrimonio o unión") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = place,
                    onValueChange = { place = it },
                    label = { Text("Lugar de la unión") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(unionType, date, place) }) { Text("Guardar unión") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun CreateBranchDialog(
    onDismiss: () -> Unit,
    onConfirm: (
        branchTitle: String,
        givenNames: String,
        surnames: String,
        sex: String,
        isLiving: Boolean,
        birthYearStr: String,
        birthPlace: String,
        nationality: String
    ) -> Unit
) {
    BackHandler { onDismiss() }
    var branchTitle by remember { mutableStateOf("") }
    var givenNames by remember { mutableStateOf("") }
    var surnames by remember { mutableStateOf("") }
    var sex by remember { mutableStateOf(SexType.MALE.name) }
    var isLiving by remember { mutableStateOf(false) }
    var birthYear by remember { mutableStateOf("") }
    var birthPlace by remember { mutableStateOf("") }
    var nationality by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Crear nueva rama o árbol", style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = branchTitle,
                    onValueChange = { branchTitle = it },
                    label = { Text("Nombre de la rama (ej. Rama Peña Moca)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("branch_title_input")
                )
                OutlinedTextField(
                    value = givenNames,
                    onValueChange = { givenNames = it },
                    label = { Text("Nombres de la persona raíz") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("branch_given_input")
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
                    label = { Text("Año de nacimiento") },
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
                OutlinedTextField(
                    value = nationality,
                    onValueChange = { nationality = it },
                    label = { Text("Nacionalidad") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(branchTitle, givenNames, surnames, sex, isLiving, birthYear, birthPlace, nationality)
                },
                enabled = branchTitle.isNotBlank() && givenNames.isNotBlank(),
                modifier = Modifier.testTag("create_branch_confirm_btn")
            ) { Text("Crear rama") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun AddEventDialog(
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
