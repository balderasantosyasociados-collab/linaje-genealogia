package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.ChildRelationType
import com.example.data.local.FamilyEntity
import com.example.data.local.PersonEntity
import com.example.data.local.UnionType
import com.example.data.repository.AiAnalysisResult
import com.example.data.repository.RelativeAddKind
import com.example.domain.genealogy.KinshipResult
import com.example.domain.genealogy.TreeBranchSummary
import com.example.ui.TreeGraphState
import com.example.ui.TreeViewMode
import com.example.ui.components.InteractiveFamilyTreeCanvas

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TreeScreen(
    state: TreeGraphState,
    branches: List<TreeBranchSummary>,
    kinshipPersonAId: String?,
    kinshipPersonBId: String?,
    kinshipResult: KinshipResult?,
    aiEnrichmentResult: AiAnalysisResult?,
    onSelectPerson: (String?) -> Unit,
    onSetRootPerson: (String) -> Unit,
    onSetViewMode: (TreeViewMode) -> Unit,
    onTogglePrivacy: () -> Unit,
    onSavePerson: (PersonEntity, Boolean) -> Unit,
    onDeletePerson: (PersonEntity) -> Unit,
    onAddRelative: (
        anchorPersonId: String,
        relationKind: RelativeAddKind,
        givenNames: String,
        surnames: String,
        sex: String,
        isLiving: Boolean,
        birthYearStr: String,
        birthPlace: String,
        childRelationType: ChildRelationType,
        unionType: UnionType,
        targetFamilyId: String?
    ) -> Unit,
    onConnectExistingRelative: (
        anchorPersonId: String,
        targetPersonId: String,
        relationKind: RelativeAddKind,
        targetFamilyId: String?,
        childRelationType: ChildRelationType,
        unionType: UnionType,
        marriageDate: String,
        marriagePlace: String
    ) -> Unit,
    onUpdateFamilyUnion: (familyId: String, unionType: UnionType, date: String, place: String) -> Unit,
    onCreateBranch: (
        branchTitle: String,
        givenNames: String,
        surnames: String,
        sex: String,
        isLiving: Boolean,
        birthYearStr: String,
        birthPlace: String,
        nationality: String
    ) -> Unit,
    onRunAiEnrichment: (PersonEntity) -> Unit,
    onAddEvent: (personId: String, type: String, date: String, approx: Boolean, place: String, desc: String) -> Unit,
    onSelectKinshipPersons: (String?, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var detailSheetPerson by remember { mutableStateOf<PersonEntity?>(null) }
    var editingPerson by remember { mutableStateOf<PersonEntity?>(null) }
    var showCreateNewDialog by remember { mutableStateOf(false) }
    var showCreateBranchDialog by remember { mutableStateOf(false) }
    var addRelativeContext by remember { mutableStateOf<Pair<PersonEntity, RelativeAddKind>?>(null) }
    var connectExistingAnchor by remember { mutableStateOf<PersonEntity?>(null) }
    var editingUnion by remember { mutableStateOf<Pair<FamilyEntity, String>?>(null) }
    var showKinshipDialog by remember { mutableStateOf(false) }

    val activeDetailPerson = detailSheetPerson?.let { d ->
        state.persons.firstOrNull { it.id == d.id }
    }

    if (activeDetailPerson != null) {
        BackHandler { detailSheetPerson = null }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Linaje · Árbol Familiar",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${state.persons.size} individuos · ${state.families.size} uniones · ${branches.size} ramas",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showCreateBranchDialog = true },
                            modifier = Modifier.testTag("create_branch_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.CallSplit,
                                contentDescription = "Crear nueva rama o árbol",
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        IconButton(
                            onClick = { showKinshipDialog = true },
                            modifier = Modifier.testTag("open_kinship_calculator")
                        ) {
                            Icon(
                                Icons.Default.Hub,
                                contentDescription = "Calcular parentesco",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onTogglePrivacy,
                            modifier = Modifier.testTag("toggle_privacy_mode")
                        ) {
                            Icon(
                                imageVector = if (state.publicPrivacyMode) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = if (state.publicPrivacyMode) "Modo Público activo" else "Modo Editor activo",
                                tint = if (state.publicPrivacyMode) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    items(TreeViewMode.entries) { mode ->
                        FilterChip(
                            selected = state.viewMode == mode,
                            onClick = { onSetViewMode(mode) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (mode == TreeViewMode.FAN_CHART) Icons.Default.Visibility else Icons.Default.AccountTree,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(mode.labelEs) },
                            modifier = Modifier.testTag("tree_mode_${mode.name.lowercase()}")
                        )
                    }
                    items(branches, key = { it.branchName }) { branch ->
                        val isRootInBranch = state.persons.firstOrNull { it.id == state.rootPersonId }?.treeOrigin == branch.branchName
                        FilterChip(
                            selected = isRootInBranch,
                            onClick = {
                                branch.anchorPersonId?.let { onSetRootPerson(it) }
                            },
                            label = { Text("${branch.branchName} (${branch.personCount})") }
                        )
                    }
                    if (state.publicPrivacyMode) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "Vivos ocultos",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isExpanded = maxWidth >= 840.dp
            Row(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    InteractiveFamilyTreeCanvas(
                        persons = state.persons,
                        families = state.families,
                        children = state.children,
                        rootPersonId = state.rootPersonId,
                        selectedPersonId = state.selectedPersonId,
                        viewMode = state.viewMode,
                        maskLiving = state.publicPrivacyMode,
                        onSelectPerson = { person ->
                            onSelectPerson(if (state.selectedPersonId == person.id) null else person.id)
                            if (isExpanded) {
                                detailSheetPerson = person
                            }
                        },
                        onOpenDetails = { person -> detailSheetPerson = person },
                        onQuickAddRelative = { person, kind -> addRelativeContext = person to kind }
                    )

                    FloatingActionButton(
                        onClick = { showCreateNewDialog = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                            .testTag("add_person_fab")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Añadir persona al árbol")
                    }
                }

                if (isExpanded && activeDetailPerson != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.width(370.dp).fillMaxHeight()
                    ) {
                        PersonDetailContent(
                            person = activeDetailPerson,
                            allPersons = state.persons,
                            families = state.families,
                            familyChildren = state.children,
                            events = state.events.filter { it.personId == activeDetailPerson.id },
                            sources = state.sources.filter { it.personId == activeDetailPerson.id },
                            maskLiving = state.publicPrivacyMode,
                            isRoot = state.rootPersonId == activeDetailPerson.id,
                            aiEnrichmentResult = aiEnrichmentResult,
                            onClose = { detailSheetPerson = null },
                            onSetAsRoot = { onSetRootPerson(activeDetailPerson.id) },
                            onEdit = { editingPerson = activeDetailPerson },
                            onDelete = {
                                onDeletePerson(activeDetailPerson)
                                detailSheetPerson = null
                            },
                            onNavigateToPerson = { target ->
                                detailSheetPerson = target
                                onSelectPerson(target.id)
                            },
                            onQuickAddRelative = { kind -> addRelativeContext = activeDetailPerson to kind },
                            onOpenConnectExisting = { connectExistingAnchor = activeDetailPerson },
                            onEditUnion = { fam, pName -> editingUnion = fam to pName },
                            onRunAiEnrichment = { onRunAiEnrichment(activeDetailPerson) },
                            onUpdatePhotoUri = { uri -> onSavePerson(activeDetailPerson.copy(photoUri = uri), false) },
                            onAddEvent = { type, date, approx, place, desc ->
                                onAddEvent(activeDetailPerson.id, type, date, approx, place, desc)
                            }
                        )
                    }
                }
            }

            if (!isExpanded && activeDetailPerson != null) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ModalBottomSheet(
                    onDismissRequest = { detailSheetPerson = null },
                    sheetState = sheetState,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    PersonDetailContent(
                        person = activeDetailPerson,
                        allPersons = state.persons,
                        families = state.families,
                        familyChildren = state.children,
                        events = state.events.filter { it.personId == activeDetailPerson.id },
                        sources = state.sources.filter { it.personId == activeDetailPerson.id },
                        maskLiving = state.publicPrivacyMode,
                        isRoot = state.rootPersonId == activeDetailPerson.id,
                        aiEnrichmentResult = aiEnrichmentResult,
                        onClose = { detailSheetPerson = null },
                        onSetAsRoot = { onSetRootPerson(activeDetailPerson.id) },
                        onEdit = { editingPerson = activeDetailPerson },
                        onDelete = {
                            onDeletePerson(activeDetailPerson)
                            detailSheetPerson = null
                        },
                        onNavigateToPerson = { target ->
                            detailSheetPerson = target
                            onSelectPerson(target.id)
                        },
                        onQuickAddRelative = { kind -> addRelativeContext = activeDetailPerson to kind },
                        onOpenConnectExisting = { connectExistingAnchor = activeDetailPerson },
                        onEditUnion = { fam, pName -> editingUnion = fam to pName },
                        onRunAiEnrichment = { onRunAiEnrichment(activeDetailPerson) },
                        onUpdatePhotoUri = { uri -> onSavePerson(activeDetailPerson.copy(photoUri = uri), false) },
                        onAddEvent = { type, date, approx, place, desc ->
                            onAddEvent(activeDetailPerson.id, type, date, approx, place, desc)
                        }
                    )
                }
            }
        }
    }

    if (showCreateNewDialog || editingPerson != null) {
        PersonEditorDialog(
            initial = editingPerson,
            onDismiss = {
                showCreateNewDialog = false
                editingPerson = null
            },
            onSave = { entity, isNew ->
                onSavePerson(entity, isNew)
                showCreateNewDialog = false
                editingPerson = null
            }
        )
    }

    if (showCreateBranchDialog) {
        CreateBranchDialog(
            onDismiss = { showCreateBranchDialog = false },
            onConfirm = { branchTitle, given, surnames, sex, isLiving, bYear, bPlace, nat ->
                onCreateBranch(branchTitle, given, surnames, sex, isLiving, bYear, bPlace, nat)
                showCreateBranchDialog = false
            }
        )
    }

    addRelativeContext?.let { (anchor, kind) ->
        val anchorFamilies = state.families.filter { it.partner1Id == anchor.id || it.partner2Id == anchor.id }
        AddRelativeDialog(
            anchorPerson = anchor,
            relationKind = kind,
            anchorFamilies = anchorFamilies,
            allPersons = state.persons,
            onDismiss = { addRelativeContext = null },
            onConfirm = { given, surnames, sex, isLiving, birthYearStr, birthPlace, childRel, unionType, targetFamId ->
                onAddRelative(
                    anchor.id, kind, given, surnames, sex, isLiving, birthYearStr, birthPlace, childRel, unionType, targetFamId
                )
                addRelativeContext = null
            }
        )
    }

    connectExistingAnchor?.let { anchor ->
        val anchorFamilies = state.families.filter { it.partner1Id == anchor.id || it.partner2Id == anchor.id }
        ConnectExistingRelativeDialog(
            anchorPerson = anchor,
            allPersons = state.persons,
            anchorFamilies = anchorFamilies,
            onDismiss = { connectExistingAnchor = null },
            onConfirm = { targetId, kind, targetFamId, childRel, unionType, mDate, mPlace ->
                onConnectExistingRelative(anchor.id, targetId, kind, targetFamId, childRel, unionType, mDate, mPlace)
                connectExistingAnchor = null
            }
        )
    }

    editingUnion?.let { (fam, pName) ->
        EditUnionDialog(
            family = fam,
            partnerName = pName,
            onDismiss = { editingUnion = null },
            onConfirm = { unionType, mDate, mPlace ->
                onUpdateFamilyUnion(fam.id, unionType, mDate, mPlace)
                editingUnion = null
            }
        )
    }

    if (showKinshipDialog) {
        KinshipCalculatorDialog(
            persons = state.persons,
            personAId = kinshipPersonAId,
            personBId = kinshipPersonBId,
            result = kinshipResult,
            maskLiving = state.publicPrivacyMode,
            onSelectPersons = onSelectKinshipPersons,
            onDismiss = { showKinshipDialog = false }
        )
    }
}
