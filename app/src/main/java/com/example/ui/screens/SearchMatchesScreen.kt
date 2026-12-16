package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.R
import com.example.data.local.PersonEntity
import com.example.data.repository.AiAnalysisResult
import com.example.domain.genealogy.AdvancedSearchFilter
import com.example.domain.genealogy.AutonomousLinkProposal
import com.example.domain.genealogy.AutonomousTreeLinkerEngine
import com.example.domain.genealogy.ExternalTreeCatalogItem
import com.example.domain.genealogy.FuzzySearchMatch
import com.example.domain.genealogy.SmartMatchCandidate
import com.example.domain.genealogy.TreeBranchSummary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchMatchesScreen(
    searchFilter: AdvancedSearchFilter,
    fuzzyMatches: List<FuzzySearchMatch>,
    smartMatches: List<SmartMatchCandidate>,
    treeBranches: List<TreeBranchSummary>,
    autonomousLinks: List<AutonomousLinkProposal>,
    aiInsight: AiAnalysisResult?,
    isAiLoading: Boolean,
    maskLiving: Boolean,
    onUpdateFilter: ((AdvancedSearchFilter) -> AdvancedSearchFilter) -> Unit,
    onClearFilters: () -> Unit,
    onFocusInTree: (PersonEntity) -> Unit,
    onFocusBranchAnchor: (String) -> Unit,
    onImportExternalTree: (ExternalTreeCatalogItem) -> Unit,
    onApplyAutonomousLink: (AutonomousLinkProposal) -> Unit,
    onAutoConnectAll: () -> Unit,
    onMergeDuplicate: (SmartMatchCandidate) -> Unit,
    onDismissMatch: (String) -> Unit,
    onRequestAiInsight: (SmartMatchCandidate) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSection by remember { mutableIntStateOf(0) } // 0 = Search, 1 = SmartMatches, 2 = Branches & AutoLink
    var showAdvancedFilters by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("search_matches_screen")
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Búsqueda Multicriterio y Enlace Autónomo",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Busca por apellidos, lugar de nacimiento, nacionalidad, dirección o familiares (padres, hermanos, tíos), y conecta otras ramas automáticamente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = searchFilter.query,
                    onValueChange = { q -> onUpdateFilter { it.copy(query = q) } },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchFilter.query.isNotBlank()) {
                            IconButton(onClick = { onUpdateFilter { it.copy(query = "") } }) {
                                Icon(Icons.Default.Close, contentDescription = "Limpiar búsqueda")
                            }
                        }
                    },
                    placeholder = { Text("Ej. Valdera, Dominicana, Sevilla, tío o padre...") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fuzzy_search_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedSection == 0,
                        onClick = { selectedSection = 0 },
                        label = { Text("Resultados (${fuzzyMatches.size})") }
                    )
                    FilterChip(
                        selected = selectedSection == 2,
                        onClick = { selectedSection = 2 },
                        leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Ramas y Autónomo (${autonomousLinks.size})") },
                        modifier = Modifier.testTag("tab_autonomous_links")
                    )
                    FilterChip(
                        selected = selectedSection == 1,
                        onClick = { selectedSection = 1 },
                        label = { Text("Duplicados (${smartMatches.size})") }
                    )
                    FilterChip(
                        selected = showAdvancedFilters,
                        onClick = { showAdvancedFilters = !showAdvancedFilters },
                        leadingIcon = { Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Filtros avanzados") },
                        modifier = Modifier.testTag("toggle_advanced_search")
                    )
                }

                AnimatedVisibility(visible = showAdvancedFilters) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = searchFilter.surname,
                                onValueChange = { v -> onUpdateFilter { it.copy(surname = v) } },
                                label = { Text("Apellidos (fonética / difusa)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("filter_surname_input")
                            )
                            OutlinedTextField(
                                value = searchFilter.birthPlace,
                                onValueChange = { v -> onUpdateFilter { it.copy(birthPlace = v) } },
                                label = { Text("Lugar de nacimiento") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("filter_birthplace_input")
                            )
                            OutlinedTextField(
                                value = searchFilter.nationality,
                                onValueChange = { v -> onUpdateFilter { it.copy(nationality = v) } },
                                label = { Text("Nacionalidad") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("filter_nationality_input")
                            )
                            OutlinedTextField(
                                value = searchFilter.addressOrLocation,
                                onValueChange = { v -> onUpdateFilter { it.copy(addressOrLocation = v) } },
                                label = { Text("Dirección o ubicación") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("filter_address_input")
                            )
                            OutlinedTextField(
                                value = searchFilter.relativeNameQuery,
                                onValueChange = { v -> onUpdateFilter { it.copy(relativeNameQuery = v) } },
                                label = { Text("Familiar (padre, hermano, tío, cónyuge)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("filter_relative_input")
                            )
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                TextButton(onClick = onClearFilters) {
                                    Text("Limpiar filtros")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isAiLoading) {
            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
        }

        if (aiInsight != null) {
            item { AiResultNoticeCard(result = aiInsight) }
        }

        when (selectedSection) {
            0 -> {
                if (fuzzyMatches.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_empty_archive),
                                    contentDescription = "Sin resultados",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(160.dp, 110.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                Spacer(Modifier.height(10.dp))
                                Text("Sin coincidencias con los criterios activos", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Ajusta los filtros o busca otros árboles en la pestaña 'Ramas y Autónomo'.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(fuzzyMatches, key = { it.person.id }) { match ->
                        FuzzyMatchCard(
                            match = match,
                            maskLiving = maskLiving,
                            onFocusInTree = { onFocusInTree(match.person) }
                        )
                    }
                }
            }

            1 -> {
                if (smartMatches.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Icon(Icons.Default.PersonSearch, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    "No se detectaron duplicados activos. Importa otros árboles o crea ramas para comparar.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                } else {
                    items(smartMatches, key = { it.id }) { candidate ->
                        SmartMatchCard(
                            candidate = candidate,
                            onMerge = { onMergeDuplicate(candidate) },
                            onDismiss = { onDismissMatch(candidate.id) },
                            onAskAi = { onRequestAiInsight(candidate) }
                        )
                    }
                }
            }

            2 -> {
                item {
                    Text(
                        "Ramas Activas en tu Árbol (${treeBranches.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(treeBranches, key = { it.branchName }) { branch ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(Icons.Default.AccountTree, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${branch.branchName} (${branch.personCount} personas)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(branch.sampleMembers.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            branch.anchorPersonId?.let { aid ->
                                OutlinedButton(onClick = { onFocusBranchAnchor(aid) }) {
                                    Text("Abrir")
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Buscar e Importar Otros Árboles Externos",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(AutonomousTreeLinkerEngine.SAMPLE_EXTERNAL_TREES, key = { it.id }) { extTree ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(extTree.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(extTree.region, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(extTree.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedButton(
                                onClick = { onImportExternalTree(extTree) },
                                modifier = Modifier.testTag("import_external_${extTree.id}")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Buscar en este árbol y escanear")
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Enlace Autónomo (${autonomousLinks.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (autonomousLinks.isNotEmpty()) {
                            Button(
                                onClick = onAutoConnectAll,
                                modifier = Modifier.testTag("auto_connect_all_btn")
                            ) {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Auto-conectar todo")
                            }
                        }
                    }
                }

                if (autonomousLinks.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Todas las ramas visibles ya están conectadas. Importa otro árbol arriba o crea una nueva rama para detectar vínculos automáticos.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(autonomousLinks, key = { it.id }) { proposal ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        proposal.kind.labelEs,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text("${proposal.confidence}%", style = MaterialTheme.typography.labelLarge)
                                }
                                Text(
                                    "${proposal.personA.fullName} (${proposal.branchA}) ↔ ${proposal.personB.fullName} (${proposal.branchB})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(proposal.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Button(onClick = { onApplyAutonomousLink(proposal) }) {
                                    Text("Conectar automáticamente")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FuzzyMatchCard(
    match: FuzzySearchMatch,
    maskLiving: Boolean,
    onFocusInTree: () -> Unit
) {
    val isMasked = maskLiving && match.person.isLiving
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = match.person.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    val meta = listOfNotNull(
                        match.person.lifeSpanLabel(maskLiving),
                        match.person.birthPlace.takeIf { it.isNotBlank() },
                        match.person.nationality.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isMasked && (match.person.currentAddress.isNotBlank() || match.person.residenceLocation.isNotBlank())) {
                        Text(
                            text = "Dirección: ${listOf(match.person.currentAddress, match.person.residenceLocation).filter { it.isNotBlank() }.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${(match.score * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Text(
                        text = "Soundex: ${match.soundexCode}",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
                    Text(
                        text = match.matchReason,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                OutlinedButton(onClick = onFocusInTree) {
                    Text("Ver en árbol")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartMatchCard(
    candidate: SmartMatchCandidate,
    onMerge: () -> Unit,
    onDismiss: () -> Unit,
    onAskAi: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Posible duplicado (${candidate.confidence}%)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${candidate.personA.treeOrigin} ↔ ${candidate.personB.treeOrigin}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "• ${candidate.personA.fullName} (${candidate.personA.birthYear ?: "?"})\n• ${candidate.personB.fullName} (${candidate.personB.birthYear ?: "?"})",
                style = MaterialTheme.typography.bodyMedium
            )
            candidate.reasons.forEach { reason ->
                Text(
                    text = "↳ $reason",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(onClick = onMerge) {
                    Icon(Icons.AutoMirrored.Filled.MergeType, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Fusionar")
                }
                OutlinedButton(onClick = onAskAi) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("IA")
                }
                OutlinedButton(onClick = onDismiss) {
                    Text("Descartar")
                }
            }
        }
    }
}

@Composable
fun AiResultNoticeCard(result: AiAnalysisResult, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(result.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Text(result.content, style = MaterialTheme.typography.bodySmall)
            result.extractedFields.forEach { (k, v) ->
                Text("$k: $v", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
            }
            if (result.isPlaceholder) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(8.dp)
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = result.notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
    }
}
