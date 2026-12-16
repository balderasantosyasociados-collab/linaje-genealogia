package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.EventEntity
import com.example.data.local.MediaKind
import com.example.data.local.PersonEntity
import com.example.data.local.SourceEntity

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun EditSourceStoryDialog(
    source: SourceEntity,
    persons: List<PersonEntity>,
    onDismiss: () -> Unit,
    onSave: (SourceEntity) -> Unit
) {
    BackHandler { onDismiss() }
    var title by remember(source) { mutableStateOf(source.title) }
    var repo by remember(source) { mutableStateOf(source.repositoryName) }
    var citation by remember(source) { mutableStateOf(source.citationText) }
    var externalUrl by remember(source) { mutableStateOf(source.externalUrl) }
    var storyText by remember(source) { mutableStateOf(source.storyText) }
    var mediaKind by remember(source) {
        mutableStateOf(MediaKind.entries.firstOrNull { it.name == source.mediaKind } ?: MediaKind.DOCUMENT)
    }
    var personId by remember(source) { mutableStateOf(source.personId) }
    var personExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar historia, medio o cita") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                ExposedDropdownMenuBox(expanded = personExpanded, onExpandedChange = { personExpanded = it }) {
                    val current = persons.firstOrNull { it.id == personId }
                    OutlinedTextField(
                        value = current?.fullName ?: "Seleccionar persona",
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
                                    personId = p.id
                                    personExpanded = false
                                }
                            )
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MediaKind.entries.forEach { mk ->
                        FilterChip(
                            selected = mediaKind == mk,
                            onClick = { mediaKind = mk },
                            label = { Text(mk.labelEs) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_source_title_input")
                )
                OutlinedTextField(
                    value = storyText,
                    onValueChange = { storyText = it },
                    label = { Text("Historia o crónica familiar") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = externalUrl,
                    onValueChange = { externalUrl = it },
                    label = { Text("Enlace social / video (Instagram, YouTube...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = repo,
                    onValueChange = { repo = it },
                    label = { Text("Repositorio / Red") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = citation,
                    onValueChange = { citation = it },
                    label = { Text("Cita o folio") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        source.copy(
                            personId = personId,
                            title = title.trim(),
                            repositoryName = repo.trim(),
                            citationText = citation.trim(),
                            mediaKind = mediaKind.name,
                            externalUrl = externalUrl.trim(),
                            storyText = storyText.trim()
                        )
                    )
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("save_edited_source_btn")
            ) { Text("Guardar cambios") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun MigrationWorldMapCard(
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
                "Trazado cronológico de nacimientos y migraciones (${geoEvents.size} hitos geolocalizados · ${persons.size} perfiles).",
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
                    fun project(lat: Double, lon: Double): Offset {
                        val nx = ((lon - (-90.0)) / (15.0 - (-90.0))).toFloat().coerceIn(0.05f, 0.95f)
                        val ny = (1.0 - (lat - 5.0) / (52.0 - 5.0)).toFloat().coerceIn(0.08f, 0.92f)
                        return Offset(nx * size.width, ny * size.height)
                    }

                    for (i in 1..4) {
                        val x = size.width * i / 5f
                        drawLine(outline.copy(alpha = 0.2f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
                        val y = size.height * i / 5f
                        drawLine(outline.copy(alpha = 0.2f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }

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
