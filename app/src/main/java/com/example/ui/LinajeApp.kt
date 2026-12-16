package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.ArchiveMediaScreen
import com.example.ui.screens.AuditPrivacyScreen
import com.example.ui.screens.MigrationAndSchemaScreen
import com.example.ui.screens.SearchMatchesScreen
import com.example.ui.screens.TreeScreen

private fun AppTab.icon(selected: Boolean): ImageVector = when (this) {
    AppTab.TREE -> if (selected) Icons.Filled.AccountTree else Icons.Outlined.AccountTree
    AppTab.SEARCH -> if (selected) Icons.Filled.Search else Icons.Outlined.Search
    AppTab.MIGRATION -> if (selected) Icons.Filled.SwapHoriz else Icons.Outlined.SwapHoriz
    AppTab.ARCHIVE -> if (selected) Icons.Filled.FolderSpecial else Icons.Outlined.FolderSpecial
    AppTab.AUDIT -> if (selected) Icons.Filled.History else Icons.Outlined.History
}

@Composable
fun LinajeApp(viewModel: LinajeViewModel) {
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val treeState by viewModel.treeState.collectAsStateWithLifecycle()
    val searchFilter by viewModel.searchFilter.collectAsStateWithLifecycle()
    val fuzzyMatches by viewModel.fuzzyMatches.collectAsStateWithLifecycle()
    val smartMatches by viewModel.smartMatches.collectAsStateWithLifecycle()
    val treeBranches by viewModel.treeBranches.collectAsStateWithLifecycle()
    val autonomousLinks by viewModel.autonomousLinks.collectAsStateWithLifecycle()
    val kinshipPersonAId by viewModel.kinshipPersonAId.collectAsStateWithLifecycle()
    val kinshipPersonBId by viewModel.kinshipPersonBId.collectAsStateWithLifecycle()
    val kinshipResult by viewModel.kinshipResult.collectAsStateWithLifecycle()
    val pendingGedcom by viewModel.pendingGedcomImport.collectAsStateWithLifecycle()
    val postgresSchema by viewModel.postgresSchema.collectAsStateWithLifecycle()
    val neo4jSchema by viewModel.neo4jSchema.collectAsStateWithLifecycle()
    val aiOcrResult by viewModel.aiOcrResult.collectAsStateWithLifecycle()
    val aiPhotoResult by viewModel.aiPhotoResult.collectAsStateWithLifecycle()
    val aiMatchInsight by viewModel.aiMatchInsight.collectAsStateWithLifecycle()
    val aiEnrichmentResult by viewModel.aiEnrichmentResult.collectAsStateWithLifecycle()
    val aiChronicleResult by viewModel.aiChronicleResult.collectAsStateWithLifecycle()
    val isAiLoading by viewModel.isAiLoading.collectAsStateWithLifecycle()
    val dnaCmInput by viewModel.dnaCmInput.collectAsStateWithLifecycle()
    val dnaEstimates by viewModel.dnaEstimates.collectAsStateWithLifecycle()
    val rawDnaSummary by viewModel.rawDnaSummary.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessage()
        }
    }

    if (activeTab != AppTab.TREE) {
        BackHandler { viewModel.selectTab(AppTab.TREE) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon(selected),
                                        contentDescription = tab.labelEs
                                    )
                                },
                                label = { Text(tab.labelEs, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { Icon(tab.icon(selected), contentDescription = tab.labelEs) },
                                label = { Text(tab.labelEs) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                when (activeTab) {
                    AppTab.TREE -> TreeScreen(
                        state = treeState,
                        branches = treeBranches,
                        kinshipPersonAId = kinshipPersonAId,
                        kinshipPersonBId = kinshipPersonBId,
                        kinshipResult = kinshipResult,
                        aiEnrichmentResult = aiEnrichmentResult,
                        onSelectPerson = viewModel::selectPerson,
                        onSetRootPerson = viewModel::setRootPerson,
                        onSetViewMode = viewModel::setViewMode,
                        onTogglePrivacy = viewModel::togglePublicPrivacyMode,
                        onSavePerson = viewModel::savePerson,
                        onDeletePerson = viewModel::deletePerson,
                        onAddRelative = viewModel::addRelative,
                        onConnectExistingRelative = viewModel::connectExistingRelative,
                        onUpdateFamilyUnion = viewModel::updateFamilyUnion,
                        onCreateBranch = viewModel::createBranch,
                        onRunAiEnrichment = viewModel::runTreeEnrichmentAi,
                        onAddEvent = viewModel::addEvent,
                        onSelectKinshipPersons = viewModel::setKinshipPersons,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    AppTab.SEARCH -> SearchMatchesScreen(
                        searchFilter = searchFilter,
                        fuzzyMatches = fuzzyMatches,
                        smartMatches = smartMatches,
                        treeBranches = treeBranches,
                        autonomousLinks = autonomousLinks,
                        aiInsight = aiMatchInsight,
                        isAiLoading = isAiLoading,
                        maskLiving = treeState.publicPrivacyMode,
                        onUpdateFilter = viewModel::updateSearchFilter,
                        onClearFilters = viewModel::clearSearchFilters,
                        onFocusInTree = { person ->
                            viewModel.setRootPerson(person.id)
                            viewModel.selectPerson(person.id)
                            viewModel.selectTab(AppTab.TREE)
                        },
                        onFocusBranchAnchor = { anchorId ->
                            viewModel.setRootPerson(anchorId)
                            viewModel.selectPerson(anchorId)
                            viewModel.selectTab(AppTab.TREE)
                        },
                        onImportExternalTree = viewModel::importExternalTreeAndAutoScan,
                        onApplyAutonomousLink = viewModel::applyAutonomousLink,
                        onAutoConnectAll = viewModel::autoConnectAllSafeLinks,
                        onMergeDuplicate = viewModel::mergeDuplicate,
                        onDismissMatch = viewModel::dismissMatch,
                        onRequestAiInsight = viewModel::runSmartMatchInsight,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    AppTab.MIGRATION -> MigrationAndSchemaScreen(
                        pendingGedcom = pendingGedcom,
                        postgresSchema = postgresSchema,
                        neo4jSchema = neo4jSchema,
                        onParseGedcom = viewModel::parseGedcomPreview,
                        onClearPending = viewModel::clearPendingGedcom,
                        onCommitImport = viewModel::commitGedcomImport,
                        onBuildExportGedcom = viewModel::buildExportGedcom,
                        onBuildPostgresDataExport = viewModel::buildPostgresDataExport,
                        onBuildNeo4jDataExport = viewModel::buildNeo4jDataExport,
                        onShowMessage = viewModel::showMessage,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    AppTab.ARCHIVE -> ArchiveMediaScreen(
                        persons = treeState.persons,
                        events = treeState.events,
                        sources = treeState.sources,
                        aiOcrResult = aiOcrResult,
                        aiPhotoResult = aiPhotoResult,
                        aiChronicleResult = aiChronicleResult,
                        isAiLoading = isAiLoading,
                        dnaCmInput = dnaCmInput,
                        dnaEstimates = dnaEstimates,
                        rawDnaSummary = rawDnaSummary,
                        onAddSource = viewModel::addSource,
                        onUpdateSource = viewModel::updateSource,
                        onDeleteSource = viewModel::deleteSource,
                        onRunOcr = viewModel::runOcrAnalysis,
                        onRunPhotoRestore = viewModel::runPhotoRestoration,
                        onBuildStoryChronicle = viewModel::buildStoryChronicleAi,
                        onUpdateDnaCm = viewModel::updateDnaCmInput,
                        onParseRawDna = viewModel::parseRawDna,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    AppTab.AUDIT -> AuditPrivacyScreen(
                        auditLogs = treeState.auditLogs,
                        publicPrivacyMode = treeState.publicPrivacyMode,
                        livingCount = treeState.persons.count { it.isLiving },
                        deceasedCount = treeState.persons.count { !it.isLiving },
                        onTogglePrivacy = viewModel::togglePublicPrivacyMode,
                        onRevertLog = viewModel::revertAudit,
                        onResetStarterTree = viewModel::resetStarterTree,
                        onClearAll = viewModel::clearTreeData,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }
        }
    }
}
