package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Schema
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.genealogy.GedcomEngine
import com.example.domain.genealogy.GedcomImportResult

private enum class MigrationSubTab(val label: String) {
    GEDCOM("MyHeritage GEDCOM"),
    POSTGRES("PostgreSQL DDL"),
    NEO4J("Neo4j Cypher")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MigrationAndSchemaScreen(
    pendingGedcom: GedcomImportResult?,
    postgresSchema: String,
    neo4jSchema: String,
    onParseGedcom: (String, String) -> Unit,
    onClearPending: () -> Unit,
    onCommitImport: (Boolean) -> Unit,
    onBuildExportGedcom: () -> String,
    onBuildPostgresDataExport: () -> String,
    onBuildNeo4jDataExport: () -> String,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var subTab by remember { mutableStateOf(MigrationSubTab.GEDCOM) }
    var showPasteDialog by remember { mutableStateOf(false) }
    var exportPreview by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingSaveContent by remember { mutableStateOf<String?>(null) }

    val openGedLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { text ->
                if (!text.isNullOrBlank()) {
                    onParseGedcom(text, "Archivo .ged")
                } else {
                    onShowMessage("El archivo seleccionado está vacío")
                }
            }.onFailure {
                onShowMessage("No se pudo leer el archivo .ged")
            }
        }
    }

    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            val content = pendingSaveContent ?: onBuildExportGedcom()
            pendingSaveContent = null
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(content) }
            }.onSuccess {
                onShowMessage("Archivo exportado correctamente")
            }.onFailure {
                onShowMessage("Error al guardar el archivo")
            }
        }
    }

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        onShowMessage("$label copiado al portapapeles")
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("migration_screen")
    ) {
        item {
            Image(
                painter = painterResource(id = R.drawable.img_heritage_banner),
                contentDescription = "Banner editorial de migración y esquemas",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(18.dp))
            )
            Spacer(Modifier.height(10.dp))
            Text("Migración MyHeritage y Esquemas DB", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Importa o exporta estándar GEDCOM 5.5.1/7.0 y consulta la migración relacional PostgreSQL + grafo Neo4j.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                MigrationSubTab.entries.forEach { tab ->
                    FilterChip(
                        selected = subTab == tab,
                        onClick = { subTab = tab },
                        label = { Text(tab.label) },
                        modifier = Modifier.testTag("migration_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        when (subTab) {
            MigrationSubTab.GEDCOM -> {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Importar desde MyHeritage / FamilySearch (.ged)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Soporta etiquetas 0 INDI, GIVN, SURN, BIRT/DEAT (ABT/BEF/AFT), FAM, HUSB, WIFE, CHIL, PEDI (adopción) y SOUR.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { openGedLauncher.launch(arrayOf("*/*")) },
                                    modifier = Modifier.weight(1f).testTag("gedcom_pick_file")
                                ) {
                                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Abrir .ged")
                                }
                                OutlinedButton(
                                    onClick = { showPasteDialog = true },
                                    modifier = Modifier.weight(1f).testTag("gedcom_paste_btn")
                                ) {
                                    Text("Pegar texto")
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    onParseGedcom(GedcomEngine.SAMPLE_MYHERITAGE_GEDCOM, "Muestra MyHeritage")
                                },
                                modifier = Modifier.fillMaxWidth().testTag("gedcom_sample_btn")
                            ) {
                                Text("Probar muestra MyHeritage (incluye 'Valdera' y 'Josef')")
                            }
                        }
                    }
                }

                if (pendingGedcom != null) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Vista previa de migración lista", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Detectados: ${pendingGedcom.persons.size} individuos · ${pendingGedcom.families.size} familias · ${pendingGedcom.events.size} eventos · ${pendingGedcom.sources.size} fuentes.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                pendingGedcom.warnings.forEach { w ->
                                    Text("⚠ $w", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Button(
                                        onClick = { onCommitImport(false) },
                                        enabled = pendingGedcom.persons.isNotEmpty(),
                                        modifier = Modifier.testTag("gedcom_merge_commit")
                                    ) {
                                        Text("Combinar")
                                    }
                                    OutlinedButton(
                                        onClick = { onCommitImport(true) },
                                        enabled = pendingGedcom.persons.isNotEmpty(),
                                        modifier = Modifier.testTag("gedcom_replace_commit")
                                    ) {
                                        Text("Reemplazar árbol")
                                    }
                                    TextButton(onClick = onClearPending) { Text("Descartar") }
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
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Exportar árbol actual a GEDCOM 5.5.1 (.ged)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Respeta automáticamente el Modo Público si está activo (enmascarando datos de personas vivas).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        pendingSaveContent = onBuildExportGedcom()
                                        saveFileLauncher.launch("linaje_export.ged")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Guardar .ged")
                                }
                                OutlinedButton(
                                    onClick = {
                                        exportPreview = "Salida GEDCOM UTF-8" to onBuildExportGedcom()
                                    },
                                    modifier = Modifier.weight(1f).testTag("preview_gedcom_btn")
                                ) {
                                    Text("Previsualizar")
                                }
                            }
                        }
                    }
                }
            }

            MigrationSubTab.POSTGRES -> {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Exportar datos actuales -> PostgreSQL 16", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Genera sentencias INSERT ... ON CONFLICT DO NOTHING con los individuos, familias, adopciones, eventos y fuentes actuales.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        exportPreview = "Seed SQL PostgreSQL 16" to onBuildPostgresDataExport()
                                    },
                                    modifier = Modifier.weight(1f).testTag("generate_postgres_data_btn")
                                ) {
                                    Text("Previsualizar SQL")
                                }
                                OutlinedButton(
                                    onClick = {
                                        pendingSaveContent = onBuildPostgresDataExport()
                                        saveFileLauncher.launch("linaje_seed_postgres.sql")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Guardar .sql")
                                }
                            }
                        }
                    }
                }
                item {
                    SchemaCodeCard(
                        title = "Migración Relacional PostgreSQL 16 (GEDCOM + GDPR)",
                        subtitle = "Tablas: trees, persons (Soundex/Metaphone/pg_trgm), families, family_children, events, sources, dna_kits, audit_logs y v_public_persons.",
                        code = postgresSchema,
                        icon = Icons.Default.Storage,
                        onCopy = { copyToClipboard("PostgreSQL DDL", postgresSchema) }
                    )
                }
            }

            MigrationSubTab.NEO4J -> {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Exportar grafo actual -> Neo4j Cypher", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Genera nodos (:Person) y relaciones [:SPOUSE_OF] y [:PARENT_OF] listas para importar en Neo4j 5.x.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        exportPreview = "Seed Cypher Neo4j 5.x" to onBuildNeo4jDataExport()
                                    },
                                    modifier = Modifier.weight(1f).testTag("generate_neo4j_data_btn")
                                ) {
                                    Text("Previsualizar Cypher")
                                }
                                OutlinedButton(
                                    onClick = {
                                        pendingSaveContent = onBuildNeo4jDataExport()
                                        saveFileLauncher.launch("linaje_graph_neo4j.cypher")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Guardar .cypher")
                                }
                            }
                        }
                    }
                }
                item {
                    SchemaCodeCard(
                        title = "Modelo de Grafos Neo4j 5.x (Parentesco y Descendencia)",
                        subtitle = "Nodos :Person, :Family, :Place; relaciones [:PARENT_OF], [:SPOUSE_OF]; consultas Cypher shortestPath y Smart Matches.",
                        code = neo4jSchema,
                        icon = Icons.Default.Schema,
                        onCopy = { copyToClipboard("Neo4j Cypher", neo4jSchema) }
                    )
                }
            }
        }
    }

    if (showPasteDialog) {
        var raw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            title = { Text("Pegar contenido GEDCOM (.ged)") },
            text = {
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    label = { Text("Contenido GEDCOM 5.5.1 / 7.0") },
                    minLines = 6,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onParseGedcom(raw, "GEDCOM Pegado")
                        showPasteDialog = false
                    },
                    enabled = raw.isNotBlank()
                ) { Text("Analizar") }
            },
            dismissButton = { TextButton(onClick = { showPasteDialog = false }) { Text("Cancelar") } }
        )
    }

    if (exportPreview != null) {
        val (previewTitle, previewBody) = exportPreview!!
        AlertDialog(
            onDismissRequest = { exportPreview = null },
            title = { Text(previewTitle) },
            text = {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth().height(280.dp)
                ) {
                    Text(
                        text = previewBody,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .padding(10.dp)
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                    )
                }
            },
            confirmButton = {
                Button(onClick = { copyToClipboard(previewTitle, previewBody) }) {
                    Text("Copiar")
                }
            },
            dismissButton = { TextButton(onClick = { exportPreview = null }) { Text("Cerrar") } }
        )
    }
}

@Composable
private fun SchemaCodeCard(
    title: String,
    subtitle: String,
    code: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onCopy: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onCopy) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copiar script completo")
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = code.ifBlank { "Cargando esquema..." },
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .padding(12.dp)
                        .horizontalScroll(rememberScrollState())
                )
            }
        }
    }
}
