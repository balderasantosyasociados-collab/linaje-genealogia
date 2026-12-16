package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.AuditLogEntity
import com.example.data.local.ChildRelationType
import com.example.data.local.EventEntity
import com.example.data.local.FamilyChildEntity
import com.example.data.local.FamilyEntity
import com.example.data.local.MediaKind
import com.example.data.local.PersonEntity
import com.example.data.local.PrivacyLevel
import com.example.data.local.SourceEntity
import com.example.data.local.UnionType
import com.example.data.repository.AiAnalysisResult
import com.example.data.repository.AiRepository
import com.example.data.repository.GenealogyRepository
import com.example.data.repository.RelativeAddKind
import com.example.domain.genealogy.AdvancedSearchFilter
import com.example.domain.genealogy.AutonomousLinkProposal
import com.example.domain.genealogy.AutonomousTreeLinkerEngine
import com.example.domain.genealogy.DatabaseExportEngine
import com.example.domain.genealogy.DnaCentimorganEngine
import com.example.domain.genealogy.DnaRelationshipEstimate
import com.example.domain.genealogy.ExternalTreeCatalogItem
import com.example.domain.genealogy.FuzzySearchMatch
import com.example.domain.genealogy.GedcomEngine
import com.example.domain.genealogy.GedcomImportResult
import com.example.domain.genealogy.KinshipGraphEngine
import com.example.domain.genealogy.KinshipResult
import com.example.domain.genealogy.PhoneticSearchEngine
import com.example.domain.genealogy.RawDnaSummary
import com.example.domain.genealogy.SmartMatchCandidate
import com.example.domain.genealogy.TreeBranchSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

enum class AppTab(val labelEs: String) {
    TREE("Árbol"),
    SEARCH("Buscar"),
    MIGRATION("Migración"),
    ARCHIVE("Archivo"),
    AUDIT("Auditoría")
}

enum class TreeViewMode(val labelEs: String) {
    COMPLETE("Completo"),
    PEDIGREE("Pedigrí"),
    FAN_CHART("Abanico")
}

data class TreeGraphState(
    val persons: List<PersonEntity> = emptyList(),
    val families: List<FamilyEntity> = emptyList(),
    val children: List<FamilyChildEntity> = emptyList(),
    val events: List<EventEntity> = emptyList(),
    val sources: List<SourceEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val rootPersonId: String? = null,
    val selectedPersonId: String? = null,
    val viewMode: TreeViewMode = TreeViewMode.COMPLETE,
    val publicPrivacyMode: Boolean = false
)

class LinajeViewModel(
    private val repository: GenealogyRepository,
    private val aiRepository: AiRepository
) : ViewModel() {

    private val _activeTab = MutableStateFlow(AppTab.TREE)
    val activeTab: StateFlow<AppTab> = _activeTab.asStateFlow()

    private val _rootPersonId = MutableStateFlow<String?>("p_8")
    private val _selectedPersonId = MutableStateFlow<String?>(null)
    private val _viewMode = MutableStateFlow(TreeViewMode.COMPLETE)
    private val _publicPrivacyMode = MutableStateFlow(false)

    private val _searchFilter = MutableStateFlow(AdvancedSearchFilter())
    val searchFilter: StateFlow<AdvancedSearchFilter> = _searchFilter.asStateFlow()

    private val _dismissedMatchIds = MutableStateFlow<Set<String>>(emptySet())

    private val _kinshipPersonAId = MutableStateFlow<String?>("p_1")
    val kinshipPersonAId: StateFlow<String?> = _kinshipPersonAId.asStateFlow()
    private val _kinshipPersonBId = MutableStateFlow<String?>("p_11")
    val kinshipPersonBId: StateFlow<String?> = _kinshipPersonBId.asStateFlow()

    private val _pendingGedcomImport = MutableStateFlow<GedcomImportResult?>(null)
    val pendingGedcomImport: StateFlow<GedcomImportResult?> = _pendingGedcomImport.asStateFlow()

    private val _postgresSchema = MutableStateFlow("")
    val postgresSchema: StateFlow<String> = _postgresSchema.asStateFlow()
    private val _neo4jSchema = MutableStateFlow("")
    val neo4jSchema: StateFlow<String> = _neo4jSchema.asStateFlow()

    private val _aiOcrResult = MutableStateFlow<AiAnalysisResult?>(null)
    val aiOcrResult: StateFlow<AiAnalysisResult?> = _aiOcrResult.asStateFlow()

    private val _aiPhotoResult = MutableStateFlow<AiAnalysisResult?>(null)
    val aiPhotoResult: StateFlow<AiAnalysisResult?> = _aiPhotoResult.asStateFlow()

    private val _aiMatchInsight = MutableStateFlow<AiAnalysisResult?>(null)
    val aiMatchInsight: StateFlow<AiAnalysisResult?> = _aiMatchInsight.asStateFlow()

    private val _aiEnrichmentResult = MutableStateFlow<AiAnalysisResult?>(null)
    val aiEnrichmentResult: StateFlow<AiAnalysisResult?> = _aiEnrichmentResult.asStateFlow()

    private val _aiChronicleResult = MutableStateFlow<AiAnalysisResult?>(null)
    val aiChronicleResult: StateFlow<AiAnalysisResult?> = _aiChronicleResult.asStateFlow()

    private val _isAiLoading = MutableStateFlow(false)
    val isAiLoading: StateFlow<Boolean> = _isAiLoading.asStateFlow()

    private val _dnaCmInput = MutableStateFlow("865")
    val dnaCmInput: StateFlow<String> = _dnaCmInput.asStateFlow()

    private val _rawDnaSummary = MutableStateFlow<RawDnaSummary?>(
        DnaCentimorganEngine.parseRawDnaText(DnaCentimorganEngine.SAMPLE_RAW_DNA)
    )
    val rawDnaSummary: StateFlow<RawDnaSummary?> = _rawDnaSummary.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val treeState: StateFlow<TreeGraphState> = combine(
        repository.persons,
        repository.families,
        repository.familyChildren,
        repository.events,
        repository.sources,
        repository.auditLogs,
        _rootPersonId,
        _selectedPersonId,
        _viewMode,
        _publicPrivacyMode
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val persons = values[0] as List<PersonEntity>
        @Suppress("UNCHECKED_CAST")
        val families = values[1] as List<FamilyEntity>
        @Suppress("UNCHECKED_CAST")
        val children = values[2] as List<FamilyChildEntity>
        @Suppress("UNCHECKED_CAST")
        val events = values[3] as List<EventEntity>
        @Suppress("UNCHECKED_CAST")
        val sources = values[4] as List<SourceEntity>
        @Suppress("UNCHECKED_CAST")
        val logs = values[5] as List<AuditLogEntity>
        val rootId = values[6] as String?
        val selectedId = values[7] as String?
        val mode = values[8] as TreeViewMode
        val privacy = values[9] as Boolean

        val resolvedRoot = if (rootId != null && persons.any { it.id == rootId }) {
            rootId
        } else {
            persons.firstOrNull()?.id
        }

        TreeGraphState(
            persons = persons,
            families = families,
            children = children,
            events = events,
            sources = sources,
            auditLogs = logs,
            rootPersonId = resolvedRoot,
            selectedPersonId = selectedId?.takeIf { sid -> persons.any { it.id == sid } },
            viewMode = mode,
            publicPrivacyMode = privacy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = TreeGraphState()
    )

    val fuzzyMatches: StateFlow<List<FuzzySearchMatch>> = combine(
        _searchFilter,
        treeState
    ) { filter, state ->
        PhoneticSearchEngine.searchAdvanced(
            filter = filter,
            persons = state.persons,
            families = state.families,
            children = state.children,
            maskLiving = state.publicPrivacyMode
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val smartMatches: StateFlow<List<SmartMatchCandidate>> = combine(
        treeState,
        _dismissedMatchIds
    ) { state, dismissed ->
        PhoneticSearchEngine.detectPotentialDuplicates(state.persons)
            .filter { it.id !in dismissed }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val treeBranches: StateFlow<List<TreeBranchSummary>> = combine(treeState) { (state) ->
        AutonomousTreeLinkerEngine.discoverTreeBranches(state.persons)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val autonomousLinks: StateFlow<List<AutonomousLinkProposal>> = combine(treeState) { (state) ->
        AutonomousTreeLinkerEngine.discoverAutonomousLinks(
            persons = state.persons,
            families = state.families,
            children = state.children
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val kinshipResult: StateFlow<KinshipResult?> = combine(
        _kinshipPersonAId,
        _kinshipPersonBId,
        treeState
    ) { aId, bId, state ->
        if (aId != null && bId != null && state.persons.isNotEmpty()) {
            KinshipGraphEngine.calculateKinship(aId, bId, state.persons, state.families, state.children)
        } else null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val dnaEstimates: StateFlow<List<DnaRelationshipEstimate>> = combine(_dnaCmInput, treeState) { cmText, _ ->
        val value = cmText.toDoubleOrNull() ?: 0.0
        DnaCentimorganEngine.estimateRelationships(value)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DnaCentimorganEngine.estimateRelationships(865.0))

    init {
        viewModelScope.launch {
            repository.ensureSeededIfEmpty()
            _postgresSchema.value = repository.loadSchemaAsset("postgres_migration_v1.sql")
            _neo4jSchema.value = repository.loadSchemaAsset("neo4j_graph_schema.cypher")
        }
    }

    fun selectTab(tab: AppTab) {
        _activeTab.value = tab
    }

    fun selectPerson(personId: String?) {
        _selectedPersonId.value = personId
        _aiEnrichmentResult.value = null
    }

    fun setRootPerson(personId: String) {
        _rootPersonId.value = personId
        _selectedPersonId.value = null
        showMessage("Persona raíz actualizada")
    }

    fun setViewMode(mode: TreeViewMode) {
        _viewMode.value = mode
    }

    fun togglePublicPrivacyMode() {
        _publicPrivacyMode.value = !_publicPrivacyMode.value
        val msg = if (_publicPrivacyMode.value) {
            "Modo Público activo: personas vivas protegidas"
        } else {
            "Modo Editor activo: vista familiar completa"
        }
        showMessage(msg)
    }

    fun updateSearchFilter(transform: (AdvancedSearchFilter) -> AdvancedSearchFilter) {
        _searchFilter.value = transform(_searchFilter.value)
    }

    fun updateSearchQuery(q: String) {
        _searchFilter.value = _searchFilter.value.copy(query = q)
    }

    fun clearSearchFilters() {
        _searchFilter.value = AdvancedSearchFilter()
    }

    fun setKinshipPersons(aId: String?, bId: String?) {
        _kinshipPersonAId.value = aId
        _kinshipPersonBId.value = bId
    }

    fun savePerson(person: PersonEntity, isNew: Boolean) {
        viewModelScope.launch {
            repository.savePerson(person, isNew)
            if (isNew && _rootPersonId.value == null) {
                _rootPersonId.value = person.id
            }
            showMessage(if (isNew) "Perfil creado: ${person.fullName}" else "Perfil guardado")
        }
    }

    fun addRelative(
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
        targetFamilyId: String? = null
    ) {
        viewModelScope.launch {
            val bYear = birthYearStr.toIntOrNull()
            val newPerson = PersonEntity(
                id = "p_${UUID.randomUUID().toString().take(8)}",
                givenNames = givenNames.trim(),
                surnames = surnames.trim(),
                sex = sex,
                isLiving = isLiving,
                privacyLevel = if (isLiving) PrivacyLevel.PRIVATE_LIVING.name else PrivacyLevel.PUBLIC.name,
                birthDateDisplay = birthYearStr.trim(),
                birthYear = bYear,
                birthPlace = birthPlace.trim()
            )
            repository.addRelative(
                anchorPersonId = anchorPersonId,
                relationKind = relationKind,
                newPerson = newPerson,
                childRelationType = childRelationType,
                unionType = unionType,
                targetFamilyId = targetFamilyId
            )
            showMessage("${relationKind.labelEs} vinculado al árbol")
        }
    }

    fun connectExistingRelative(
        anchorPersonId: String,
        targetPersonId: String,
        relationKind: RelativeAddKind,
        targetFamilyId: String? = null,
        childRelationType: ChildRelationType = ChildRelationType.BIOLOGICAL,
        unionType: UnionType = UnionType.MARRIAGE,
        marriageDate: String = "",
        marriagePlace: String = ""
    ) {
        viewModelScope.launch {
            repository.connectExistingRelative(
                anchorPersonId = anchorPersonId,
                targetPersonId = targetPersonId,
                relationKind = relationKind,
                targetFamilyId = targetFamilyId,
                childRelationType = childRelationType,
                unionType = unionType,
                marriageDate = marriageDate,
                marriagePlace = marriagePlace
            )
            showMessage("Conexión familiar registrada")
        }
    }

    fun updateFamilyUnion(
        familyId: String,
        unionType: UnionType,
        marriageDate: String,
        marriagePlace: String
    ) {
        viewModelScope.launch {
            repository.updateFamilyUnion(familyId, unionType, marriageDate, marriagePlace)
            showMessage("Unión actualizada")
        }
    }

    fun createBranch(
        branchTitle: String,
        givenNames: String,
        surnames: String,
        sex: String,
        isLiving: Boolean,
        birthYearStr: String,
        birthPlace: String,
        nationality: String
    ) {
        viewModelScope.launch {
            val id = "p_${UUID.randomUUID().toString().take(8)}"
            val person = PersonEntity(
                id = id,
                givenNames = givenNames.trim().ifBlank { "Raíz" },
                surnames = surnames.trim().ifBlank { branchTitle.trim() },
                sex = sex,
                isLiving = isLiving,
                privacyLevel = if (isLiving) PrivacyLevel.PRIVATE_LIVING.name else PrivacyLevel.PUBLIC.name,
                birthDateDisplay = birthYearStr.trim(),
                birthYear = birthYearStr.toIntOrNull(),
                birthPlace = birthPlace.trim(),
                nationality = nationality.trim(),
                treeOrigin = branchTitle.trim().ifBlank { "Nueva Rama" }
            )
            repository.createBranch(branchTitle, person)
            _rootPersonId.value = id
            _selectedPersonId.value = id
            showMessage("Rama '${person.treeOrigin}' creada")
        }
    }

    fun deletePerson(person: PersonEntity) {
        viewModelScope.launch {
            if (_selectedPersonId.value == person.id) _selectedPersonId.value = null
            repository.deletePerson(person)
            showMessage("Perfil eliminado y registrado en auditoría")
        }
    }

    fun addEvent(
        personId: String,
        eventType: String,
        dateDisplay: String,
        isApprox: Boolean,
        place: String,
        description: String
    ) {
        viewModelScope.launch {
            val year = Regex("\\b(1[0-9]{3}|20[0-2][0-9])\\b").find(dateDisplay)?.value?.toIntOrNull()
            val coords = guessPlaceCoords(place)
            repository.addEvent(
                EventEntity(
                    id = "ev_${UUID.randomUUID().toString().take(8)}",
                    personId = personId,
                    eventType = eventType,
                    dateDisplay = dateDisplay.trim(),
                    yearApprox = year,
                    isApproximate = isApprox,
                    placeNormalized = place.trim(),
                    latitude = coords?.first,
                    longitude = coords?.second,
                    description = description.trim()
                )
            )
            showMessage("Evento añadido al historial")
        }
    }

    fun addSource(
        personId: String,
        title: String,
        repoName: String,
        citationText: String,
        docType: String,
        mediaKind: MediaKind,
        imageUri: String?,
        externalUrl: String,
        storyText: String,
        ocrText: String,
        taggedFaces: String
    ) {
        viewModelScope.launch {
            repository.addSource(
                SourceEntity(
                    id = "src_${UUID.randomUUID().toString().take(8)}",
                    personId = personId,
                    title = title.trim(),
                    repositoryName = repoName.trim(),
                    citationText = citationText.trim(),
                    documentType = docType,
                    mediaKind = mediaKind.name,
                    imageUri = imageUri,
                    externalUrl = externalUrl.trim(),
                    storyText = storyText.trim(),
                    ocrExtractedText = ocrText,
                    taggedFacesSummary = taggedFaces
                )
            )
            showMessage("Archivo / historia guardado")
        }
    }

    fun updateSource(source: SourceEntity) {
        viewModelScope.launch {
            repository.updateSource(source)
            showMessage("Historia / registro actualizado")
        }
    }

    fun deleteSource(source: SourceEntity) {
        viewModelScope.launch {
            repository.deleteSource(source)
            showMessage("Registro eliminado")
        }
    }

    fun parseGedcomPreview(rawText: String, originLabel: String = "MyHeritage GEDCOM") {
        val result = GedcomEngine.parseGedcom(rawText, originLabel)
        _pendingGedcomImport.value = result
    }

    fun clearPendingGedcom() {
        _pendingGedcomImport.value = null
    }

    fun commitGedcomImport(replaceExisting: Boolean) {
        val pending = _pendingGedcomImport.value ?: return
        viewModelScope.launch {
            repository.importGedcomResult(pending, replaceExisting)
            if (replaceExisting && pending.persons.isNotEmpty()) {
                _rootPersonId.value = pending.persons.first().id
            }
            _pendingGedcomImport.value = null
            _activeTab.value = AppTab.TREE
            showMessage("Migración GEDCOM completada (${pending.persons.size} individuos)")
        }
    }

    fun importExternalTreeAndAutoScan(item: ExternalTreeCatalogItem) {
        viewModelScope.launch {
            val parsed = GedcomEngine.parseGedcom(item.gedcomPayload, item.title)
            repository.importGedcomResult(parsed, replaceExisting = false)
            showMessage("Árbol '${item.title}' importado (${parsed.persons.size} registros). Vínculos listos para conectar.")
        }
    }

    fun applyAutonomousLink(proposal: AutonomousLinkProposal) {
        viewModelScope.launch {
            val ok = repository.executeAutonomousLink(proposal)
            showMessage(if (ok) "Conexión automática realizada" else "No se pudo aplicar este enlace")
        }
    }

    fun autoConnectAllSafeLinks() {
        val list = autonomousLinks.value
        if (list.isEmpty()) {
            showMessage("No hay enlaces automáticos pendientes")
            return
        }
        viewModelScope.launch {
            val count = repository.executeAutoConnectBatch(list, minConfidence = 70)
            showMessage("$count enlace(s) entre árboles conectados automáticamente")
        }
    }

    fun buildExportGedcom(): String {
        val s = treeState.value
        return GedcomEngine.exportGedcom(s.persons, s.families, s.children, s.publicPrivacyMode)
    }

    fun buildPostgresDataExport(): String {
        val s = treeState.value
        return DatabaseExportEngine.generatePostgresDataSeed(
            persons = s.persons,
            families = s.families,
            children = s.children,
            events = s.events,
            sources = s.sources,
            maskLiving = s.publicPrivacyMode
        )
    }

    fun buildNeo4jDataExport(): String {
        val s = treeState.value
        return DatabaseExportEngine.generateNeo4jCypherSeed(
            persons = s.persons,
            families = s.families,
            children = s.children,
            maskLiving = s.publicPrivacyMode
        )
    }

    fun mergeDuplicate(candidate: SmartMatchCandidate) {
        viewModelScope.launch {
            repository.mergeDuplicates(candidate.personA, candidate.personB)
            showMessage("Registros fusionados con auditoría")
        }
    }

    fun dismissMatch(candidateId: String) {
        _dismissedMatchIds.value = _dismissedMatchIds.value + candidateId
    }

    fun revertAudit(log: AuditLogEntity) {
        viewModelScope.launch {
            val ok = repository.revertAuditLog(log)
            showMessage(if (ok) "Cambio revertido correctamente" else "Esta entrada no admite reversión directa")
        }
    }

    fun resetStarterTree() {
        viewModelScope.launch {
            repository.resetStarterTree()
            _rootPersonId.value = "p_8"
            showMessage("Árbol de ejemplo restaurado")
        }
    }

    fun clearTreeData() {
        viewModelScope.launch {
            repository.clearAllTreeData()
            _rootPersonId.value = null
            showMessage("Árbol local limpiado")
        }
    }

    fun runOcrAnalysis(documentTitle: String, hasImage: Boolean) {
        viewModelScope.launch {
            _isAiLoading.value = true
            _aiOcrResult.value = aiRepository.extractOcrFromDocument(documentTitle, hasImage)
            _isAiLoading.value = false
        }
    }

    fun runPhotoRestoration(personName: String, hasImage: Boolean) {
        viewModelScope.launch {
            _isAiLoading.value = true
            _aiPhotoResult.value = aiRepository.analyzePhotoRestoration(personName, hasImage)
            _isAiLoading.value = false
        }
    }

    fun runSmartMatchInsight(candidate: SmartMatchCandidate) {
        viewModelScope.launch {
            _isAiLoading.value = true
            _aiMatchInsight.value = aiRepository.generateSmartMatchInsight(
                candidate.personA.fullName,
                candidate.personB.fullName,
                candidate.reasons
            )
            _isAiLoading.value = false
        }
    }

    fun runTreeEnrichmentAi(person: PersonEntity) {
        val state = treeState.value
        val rel = KinshipGraphEngine.resolveExtendedRelatives(person.id, state.persons, state.families, state.children)
        val relSummary = "${rel.parents.size} padres, ${rel.spouses.size} uniones, ${rel.children.size} hijos, ${rel.siblings.size} hermanos, ${rel.auntsUncles.size} tíos"
        val branchesSummary = treeBranches.value.joinToString(", ") { "${it.branchName} (${it.personCount})" }
        viewModelScope.launch {
            _isAiLoading.value = true
            _aiEnrichmentResult.value = aiRepository.suggestTreeEnrichmentAndLinks(
                personName = person.fullName,
                relativesSummary = relSummary,
                branchesSummary = branchesSummary
            )
            _isAiLoading.value = false
        }
    }

    fun buildStoryChronicleAi(personId: String) {
        val state = treeState.value
        val person = state.persons.firstOrNull { it.id == personId } ?: return
        val timeline = state.events.filter { it.personId == personId }
            .joinToString("; ") { "${it.eventType} ${it.dateDisplay} ${it.placeNormalized}" }
        val mediaCount = state.sources.count { it.personId == personId }
        viewModelScope.launch {
            _isAiLoading.value = true
            _aiChronicleResult.value = aiRepository.buildFamilyStoryChronicle(
                personName = person.fullName,
                timelineSummary = timeline,
                mediaCount = mediaCount
            )
            _isAiLoading.value = false
        }
    }

    fun updateDnaCmInput(value: String) {
        _dnaCmInput.value = value.filter { it.isDigit() || it == '.' }
    }

    fun parseRawDna(rawText: String) {
        _rawDnaSummary.value = DnaCentimorganEngine.parseRawDnaText(rawText)
        showMessage("Archivo RAW DNA analizado")
    }

    fun showMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun consumeMessage() {
        _statusMessage.value = null
    }

    private fun guessPlaceCoords(place: String): Pair<Double, Double>? {
        val p = place.lowercase()
        return when {
            "sevilla" in p -> 37.3891 to -5.9845
            "madrid" in p -> 40.4168 to -3.7038
            "tenerife" in p || "canarias" in p -> 28.4636 to -16.2518
            "santo domingo" in p -> 18.4861 to -69.9312
            "santiago" in p -> 19.4517 to -70.6970
            "la vega" in p -> 19.2220 to -70.5296
            "san juan" in p -> 18.4655 to -66.1057
            "nueva york" in p || "new york" in p -> 40.7128 to -74.0060
            "miami" in p -> 25.7617 to -80.1918
            else -> null
        }
    }

    companion object {
        fun provideFactory(
            repository: GenealogyRepository,
            aiRepository: AiRepository
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { LinajeViewModel(repository, aiRepository) }
        }
    }
}
