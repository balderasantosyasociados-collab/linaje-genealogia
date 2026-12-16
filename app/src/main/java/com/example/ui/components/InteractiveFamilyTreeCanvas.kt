package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ChildRelationType
import com.example.data.local.FamilyChildEntity
import com.example.data.local.FamilyEntity
import com.example.data.local.PersonEntity
import com.example.data.local.PrivacyLevel
import com.example.data.local.SexType
import com.example.data.local.UnionType
import com.example.data.repository.RelativeAddKind
import com.example.domain.genealogy.FanChartEntry
import com.example.domain.genealogy.KinshipGraphEngine
import com.example.domain.genealogy.TreeNodeLayout
import com.example.ui.TreeViewMode
import com.example.ui.theme.AdoptedEdgeColor
import com.example.ui.theme.FemaleAccent
import com.example.ui.theme.LivingBadgeColor
import com.example.ui.theme.MaleAccent
import com.example.ui.theme.NeutralAccent
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Interactive Jetpack Compose component for visualizing a genealogy tree as
 * connected node cards (Complete Graph, Pedigree, and Radial Fan Chart modes),
 * featuring pinch-to-zoom, 2D pan gestures, adoption/marriage edge styling,
 * privacy masking, and quick relative creation affordances.
 */
@Composable
fun InteractiveFamilyTreeCanvas(
    persons: List<PersonEntity>,
    families: List<FamilyEntity>,
    children: List<FamilyChildEntity>,
    rootPersonId: String?,
    selectedPersonId: String?,
    viewMode: TreeViewMode,
    maskLiving: Boolean,
    onSelectPerson: (PersonEntity) -> Unit,
    onOpenDetails: (PersonEntity) -> Unit,
    onQuickAddRelative: (PersonEntity, RelativeAddKind) -> Unit,
    modifier: Modifier = Modifier
) {
    if (persons.isEmpty()) {
        EmptyTreeState(modifier = modifier)
        return
    }

    if (viewMode == TreeViewMode.FAN_CHART) {
        val resolvedRootId = rootPersonId ?: persons.first().id
        val entries = remember(resolvedRootId, persons, families, children) {
            KinshipGraphEngine.buildFanChartEntries(resolvedRootId, persons, families, children)
        }
        InteractiveFanChart(
            entries = entries,
            selectedPersonId = selectedPersonId,
            maskLiving = maskLiving,
            onSelectPerson = onSelectPerson,
            onOpenDetails = onOpenDetails,
            modifier = modifier
        )
        return
    }

    val graphLayout = remember(rootPersonId, persons, families, children, viewMode) {
        when (viewMode) {
            TreeViewMode.PEDIGREE -> KinshipGraphEngine.buildPedigreeSubset(
                rootId = rootPersonId ?: persons.first().id,
                persons = persons,
                families = families,
                children = children
            )
            else -> KinshipGraphEngine.buildConnectedTreeLayout(
                rootId = rootPersonId,
                persons = persons,
                families = families,
                children = children
            )
        }
    }

    val density = LocalDensity.current
    var scale by remember { mutableFloatStateOf(0.88f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var hasInitializedCenter by remember { mutableStateOf(false) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val outlineColor = MaterialTheme.colorScheme.outline
    val surfaceColor = MaterialTheme.colorScheme.surface
    val bgTint = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        bgTint
                    )
                )
            )
            .testTag("family_tree_canvas")
    ) {
        val viewportWidthPx = with(density) { maxWidth.toPx() }
        val viewportHeightPx = with(density) { maxHeight.toPx() }
        val cardWidthPx = with(density) { KinshipGraphEngine.CARD_WIDTH_DP.dp.toPx() }
        val cardHeightPx = with(density) { KinshipGraphEngine.CARD_HEIGHT_DP.dp.toPx() }

        fun centerOnRoot(targetScale: Float = 0.9f) {
            val targetNode = graphLayout.nodes.firstOrNull { it.isRoot } ?: graphLayout.nodes.firstOrNull()
            if (targetNode != null) {
                val nx = with(density) { targetNode.xDp.dp.toPx() } + cardWidthPx / 2f
                val ny = with(density) { targetNode.yDp.dp.toPx() } + cardHeightPx / 2f
                scale = targetScale
                offsetX = viewportWidthPx / 2f - nx * targetScale
                offsetY = viewportHeightPx / 2f - ny * targetScale
            }
        }

        LaunchedEffect(graphLayout.nodes.size, viewMode, rootPersonId) {
            if (!hasInitializedCenter || viewMode == TreeViewMode.PEDIGREE) {
                centerOnRoot(0.88f)
                hasInitializedCenter = true
            }
        }

        // Interactive Transform Gesture Canvas
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val oldScale = scale
                        val newScale = (oldScale * zoom).coerceIn(0.42f, 2.0f)
                        val factor = newScale / oldScale
                        offsetX = centroid.x - (centroid.x - offsetX) * factor + pan.x
                        offsetY = centroid.y - (centroid.y - offsetY) * factor + pan.y
                        scale = newScale
                    }
                }
        ) {
            // Subtle dot grid background for spatial orientation
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 34.dp.toPx() * scale.coerceAtLeast(0.5f)
                val startX = ((offsetX % step) + step) % step
                val startY = ((offsetY % step) + step) % step
                var x = startX
                while (x < size.width) {
                    var y = startY
                    while (y < size.height) {
                        drawCircle(
                            color = outlineColor.copy(alpha = 0.22f),
                            radius = 1.4.dp.toPx(),
                            center = Offset(x, y)
                        )
                        y += step
                    }
                    x += step
                }
            }

            // World-space transformed layer (Edges + Cards)
            Box(
                modifier = Modifier
                    .width(graphLayout.canvasWidthDp.dp)
                    .height(graphLayout.canvasHeightDp.dp)
                    .graphicsLayer {
                        translationX = offsetX
                        translationY = offsetY
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                    }
            ) {
                val nodeById = remember(graphLayout) {
                    graphLayout.nodes.associateBy { it.person.id }
                }

                // 1. Connected Graph Edges Layer
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cW = KinshipGraphEngine.CARD_WIDTH_DP.dp.toPx()
                    val cH = KinshipGraphEngine.CARD_HEIGHT_DP.dp.toPx()

                    // Spouse bridges (supports 1->N multiple wives or husbands without crossing cards)
                    graphLayout.spouseEdges.forEach { edge ->
                        val n1 = nodeById[edge.partner1Id] ?: return@forEach
                        val n2 = nodeById[edge.partner2Id] ?: return@forEach
                        val left = if (n1.xDp <= n2.xDp) n1 else n2
                        val right = if (n1.xDp <= n2.xDp) n2 else n1
                        val isNonAdjacent = kotlin.math.abs(right.xDp - left.xDp) > (KinshipGraphEngine.CARD_WIDTH_DP + 65f)
                        val isDivorced = edge.unionType == UnionType.DIVORCED
                        val edgeColor = if (isDivorced) secondaryColor else tertiaryColor
                        val dashEffect = if (isDivorced) PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null

                        if (isNonAdjacent) {
                            val pStart = Offset(left.xDp.dp.toPx() + cW * 0.5f, left.yDp.dp.toPx())
                            val pEnd = Offset(right.xDp.dp.toPx() + cW * 0.5f, right.yDp.dp.toPx())
                            val ctrlY = minOf(pStart.y, pEnd.y) - 34.dp.toPx()
                            val mid = Offset((pStart.x + pEnd.x) / 2f, ctrlY + 14.dp.toPx())
                            val arcPath = Path().apply {
                                moveTo(pStart.x, pStart.y)
                                quadraticTo((pStart.x + pEnd.x) / 2f, ctrlY, pEnd.x, pEnd.y)
                            }
                            drawPath(
                                path = arcPath,
                                color = edgeColor,
                                style = Stroke(width = 2.4.dp.toPx(), pathEffect = dashEffect, cap = StrokeCap.Round)
                            )
                            drawCircle(color = surfaceColor, radius = 6.dp.toPx(), center = mid)
                            drawCircle(color = edgeColor, radius = 6.dp.toPx(), center = mid, style = Stroke(width = 2.dp.toPx()))
                        } else {
                            val pStart = Offset(left.xDp.dp.toPx() + cW, left.yDp.dp.toPx() + cH * 0.5f)
                            val pEnd = Offset(right.xDp.dp.toPx(), right.yDp.dp.toPx() + cH * 0.5f)
                            val mid = Offset((pStart.x + pEnd.x) / 2f, (pStart.y + pEnd.y) / 2f)

                            drawLine(
                                color = edgeColor,
                                start = pStart,
                                end = pEnd,
                                strokeWidth = 2.6.dp.toPx(),
                                pathEffect = dashEffect,
                                cap = StrokeCap.Round
                            )
                            drawCircle(color = surfaceColor, radius = 7.dp.toPx(), center = mid)
                            drawCircle(color = edgeColor, radius = 7.dp.toPx(), center = mid, style = Stroke(width = 2.dp.toPx()))
                        }
                    }

                    // Parent-to-child curved connectors
                    graphLayout.childEdges.forEach { edge ->
                        val childNode = nodeById[edge.childId] ?: return@forEach
                        val p1Node = edge.parent1Id?.let { nodeById[it] }
                        val p2Node = edge.parent2Id?.let { nodeById[it] }

                        val origin = when {
                            p1Node != null && p2Node != null -> {
                                val x1 = p1Node.xDp.dp.toPx() + cW * 0.5f
                                val x2 = p2Node.xDp.dp.toPx() + cW * 0.5f
                                val y = p1Node.yDp.dp.toPx() + cH * 0.5f
                                Offset((x1 + x2) / 2f, y)
                            }
                            p1Node != null -> Offset(p1Node.xDp.dp.toPx() + cW * 0.5f, p1Node.yDp.dp.toPx() + cH)
                            p2Node != null -> Offset(p2Node.xDp.dp.toPx() + cW * 0.5f, p2Node.yDp.dp.toPx() + cH)
                            else -> return@forEach
                        }

                        val target = Offset(
                            childNode.xDp.dp.toPx() + cW * 0.5f,
                            childNode.yDp.dp.toPx()
                        )
                        val midY = origin.y + (target.y - origin.y) * 0.55f

                        val isAdopted = edge.relationType != ChildRelationType.BIOLOGICAL
                        val lineColor = if (isAdopted) AdoptedEdgeColor else primaryColor.copy(alpha = 0.72f)
                        val path = Path().apply {
                            moveTo(origin.x, origin.y)
                            cubicTo(
                                origin.x, midY,
                                target.x, midY,
                                target.x, target.y
                            )
                        }
                        drawPath(
                            path = path,
                            color = lineColor,
                            style = Stroke(
                                width = 2.4.dp.toPx(),
                                cap = StrokeCap.Round,
                                pathEffect = if (isAdopted) PathEffect.dashPathEffect(floatArrayOf(12f, 8f)) else null
                            )
                        )
                        // Small terminal node dot at child entry
                        drawCircle(
                            color = lineColor,
                            radius = 4.dp.toPx(),
                            center = target
                        )
                    }
                }

                // 2. Marriage year mini-pills on spouse edges
                graphLayout.spouseEdges.forEach { edge ->
                    if (edge.marriageDate.isNotBlank()) {
                        val n1 = nodeById[edge.partner1Id]
                        val n2 = nodeById[edge.partner2Id]
                        if (n1 != null && n2 != null) {
                            val midX = ((n1.xDp + n2.xDp) / 2f) + KinshipGraphEngine.CARD_WIDTH_DP / 2f
                            val midY = n1.yDp + KinshipGraphEngine.CARD_HEIGHT_DP / 2f
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            with(density) { (midX - 24f).dp.roundToPx() },
                                            with(density) { (midY + 12f).dp.roundToPx() }
                                        )
                                    }
                            ) {
                                Text(
                                    text = edge.marriageDate.take(10),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }

                // 3. Adopted relationship badges
                graphLayout.childEdges
                    .filter { it.relationType != ChildRelationType.BIOLOGICAL }
                    .forEach { edge ->
                        val childNode = nodeById[edge.childId] ?: return@forEach
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.offset {
                                IntOffset(
                                    with(density) { (childNode.xDp + KinshipGraphEngine.CARD_WIDTH_DP / 2f - 32f).dp.roundToPx() },
                                    with(density) { (childNode.yDp - 24f).dp.roundToPx() }
                                )
                            }
                        ) {
                            Text(
                                text = edge.relationType.labelEs,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                // 4. Connected Person Cards Layer
                graphLayout.nodes.forEach { node ->
                    val isSelected = node.person.id == selectedPersonId
                    TreePersonNodeCard(
                        node = node,
                        isSelected = isSelected,
                        maskLiving = maskLiving,
                        onClick = { onSelectPerson(node.person) },
                        onOpenDetails = { onOpenDetails(node.person) },
                        onQuickAddRelative = { kind -> onQuickAddRelative(node.person, kind) },
                        modifier = Modifier.offset(x = node.xDp.dp, y = node.yDp.dp)
                    )
                }
            }
        }

        // Top-Left Legend Pill
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            tonalElevation = 3.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                LegendDot(color = MaterialTheme.colorScheme.primary, label = "Biológico")
                LegendDot(color = AdoptedEdgeColor, label = "Adoptado")
                LegendDot(color = MaterialTheme.colorScheme.tertiary, label = "Unión")
            }
        }

        // Bottom-Right Zoom & Center Floating Controls
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            tonalElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(4.dp)
            ) {
                FilledTonalIconButton(
                    onClick = { scale = (scale - 0.18f).coerceAtLeast(0.42f) },
                    modifier = Modifier.testTag("tree_zoom_out")
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Alejar árbol", modifier = Modifier.size(18.dp))
                }
                Text(
                    text = "${(scale * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                FilledTonalIconButton(
                    onClick = { scale = (scale + 0.18f).coerceAtMost(2.0f) },
                    modifier = Modifier.testTag("tree_zoom_in")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Acercar árbol", modifier = Modifier.size(18.dp))
                }
                FilledTonalIconButton(
                    onClick = { centerOnRoot(0.88f) },
                    modifier = Modifier.testTag("tree_center_button")
                ) {
                    Icon(Icons.Default.CenterFocusStrong, contentDescription = "Centrar en persona raíz", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TreePersonNodeCard(
    node: TreeNodeLayout,
    isSelected: Boolean,
    maskLiving: Boolean,
    onClick: () -> Unit,
    onOpenDetails: () -> Unit,
    onQuickAddRelative: (RelativeAddKind) -> Unit,
    modifier: Modifier = Modifier
) {
    val person = node.person
    val isMasked = maskLiving && (person.isLiving || person.privacyLevel == PrivacyLevel.PRIVATE_LIVING.name)
    val sexAccent = when (person.sex) {
        SexType.MALE.name -> MaleAccent
        SexType.FEMALE.name -> FemaleAccent
        else -> NeutralAccent
    }
    val elevationScale by animateFloatAsState(
        targetValue = if (isSelected) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.7f),
        label = "nodeScale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.graphicsLayer {
            scaleX = elevationScale
            scaleY = elevationScale
        }
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.96f)
            } else {
                MaterialTheme.colorScheme.surface
            },
            tonalElevation = if (isSelected) 8.dp else 3.dp,
            shadowElevation = if (isSelected) 8.dp else 2.dp,
            border = BorderStroke(
                width = when {
                    isSelected -> 2.2.dp
                    node.isRoot -> 1.8.dp
                    else -> 1.dp
                },
                color = when {
                    isSelected -> MaterialTheme.colorScheme.primary
                    node.isRoot -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.outlineVariant
                }
            ),
            modifier = Modifier
                .width(KinshipGraphEngine.CARD_WIDTH_DP.dp)
                .height(KinshipGraphEngine.CARD_HEIGHT_DP.dp)
                .testTag("tree_node_${person.id}")
                .clickable(onClick = onClick)
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Gender / lineage accent bar
                Box(
                    modifier = Modifier
                        .width(6.dp)
                        .height(KinshipGraphEngine.CARD_HEIGHT_DP.dp)
                        .background(if (isMasked) LivingBadgeColor else sexAccent)
                )

                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Avatar frame
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(sexAccent.copy(alpha = 0.14f))
                                .border(1.2.dp, sexAccent.copy(alpha = 0.55f), CircleShape)
                        ) {
                            when {
                                isMasked -> Icon(
                                    Icons.Default.Lock,
                                    contentDescription = "Perfil privado",
                                    tint = LivingBadgeColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                !person.photoUri.isNullOrBlank() -> AsyncImage(
                                    model = person.photoUri,
                                    contentDescription = person.fullName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                else -> Text(
                                    text = person.initials,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = sexAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isMasked) "Persona Viva" else person.givenNames,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isMasked) "(Protegido)" else person.surnames,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (node.isRoot) {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = "Persona raíz",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = person.lifeSpanLabel(maskLiving),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (!isMasked && person.birthPlace.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = person.birthPlace.substringBefore(",").take(11),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick action toolbar below selected card
        AnimatedVisibility(
            visible = isSelected,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    QuickActionPill("+Padre", "quick_add_parent") {
                        onQuickAddRelative(RelativeAddKind.PARENT)
                    }
                    QuickActionPill("+Pareja", "quick_add_spouse") {
                        onQuickAddRelative(RelativeAddKind.SPOUSE)
                    }
                    QuickActionPill("+Hijo", "quick_add_child") {
                        onQuickAddRelative(RelativeAddKind.CHILD)
                    }
                    QuickActionPill("Ficha", "quick_open_detail") {
                        onOpenDetails()
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(tag)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun InteractiveFanChart(
    entries: List<FanChartEntry>,
    selectedPersonId: String?,
    maskLiving: Boolean,
    onSelectPerson: (PersonEntity) -> Unit,
    onOpenDetails: (PersonEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val rootEntry = entries.firstOrNull { it.ringIndex == 0 }
    val primary = MaterialTheme.colorScheme.primary
    val primaryCont = MaterialTheme.colorScheme.primaryContainer
    val tertiaryCont = MaterialTheme.colorScheme.tertiaryContainer
    val secondaryCont = MaterialTheme.colorScheme.secondaryContainer
    val surface = MaterialTheme.colorScheme.surface
    val outline = MaterialTheme.colorScheme.outline

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("fan_chart_canvas")
    ) {
        Text(
            text = "Vista de Abanico Ancestral (4 Generaciones)",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Toca un sector del abanico para inspeccionar el ancestro",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))

        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val diameter = minOf(maxWidth, maxHeight) * 0.94f
            val density = LocalDensity.current
            val diameterPx = with(density) { diameter.toPx() }
            val center = Offset(diameterPx / 2f, diameterPx * 0.80f)
            val maxRadius = diameterPx * 0.72f

            Box(
                modifier = Modifier
                    .size(diameter)
                    .pointerInput(entries) {
                        detectTapGestures { tap ->
                            val dx = tap.x - center.x
                            val dy = center.y - tap.y // upward is positive
                            val dist = hypot(dx, dy)
                            if (dist < maxRadius * 0.24f) {
                                rootEntry?.person?.let(onSelectPerson)
                                return@detectTapGestures
                            }
                            if (dy >= 0f && dist <= maxRadius) {
                                val ring = when {
                                    dist < maxRadius * 0.48f -> 1
                                    dist < maxRadius * 0.74f -> 2
                                    else -> 3
                                }
                                val angleRad = atan2(dy, -dx) // 0 on left -> PI on right
                                val frac = (angleRad / PI).toFloat().coerceIn(0f, 0.999f)
                                val totalSlots = 1 shl ring
                                val slot = (frac * totalSlots).toInt()
                                val hit = entries.firstOrNull { it.ringIndex == ring && it.slotIndex == slot }
                                if (hit != null) {
                                    onSelectPerson(hit.person)
                                }
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val ringRadii = listOf(0f, maxRadius * 0.24f, maxRadius * 0.48f, maxRadius * 0.74f, maxRadius)
                    for (ring in 1..3) {
                        val innerR = ringRadii[ring]
                        val outerR = ringRadii[ring + 1]
                        val slots = 1 shl ring
                        val sweep = 180f / slots
                        for (slot in 0 until slots) {
                            val entry = entries.firstOrNull { it.ringIndex == ring && it.slotIndex == slot }
                            val startAngle = 180f + slot * sweep
                            val isSelected = entry?.person?.id == selectedPersonId
                            val fillColor = when {
                                entry == null -> surface.copy(alpha = 0.45f)
                                isSelected -> primary
                                ring == 1 -> primaryCont
                                ring == 2 -> tertiaryCont
                                else -> secondaryCont
                            }
                            // Draw annular wedge via thick arc stroke
                            val midR = (innerR + outerR) / 2f
                            val strokeW = outerR - innerR
                            drawArc(
                                color = fillColor,
                                startAngle = startAngle,
                                sweepAngle = sweep - 1.2f,
                                useCenter = false,
                                topLeft = Offset(center.x - midR, center.y - midR),
                                size = Size(midR * 2f, midR * 2f),
                                style = Stroke(width = strokeW)
                            )
                            drawArc(
                                color = outline.copy(alpha = 0.65f),
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(center.x - outerR, center.y - outerR),
                                size = Size(outerR * 2f, outerR * 2f),
                                style = Stroke(width = 1.4.dp.toPx())
                            )
                        }
                    }

                    // Center root semicircle
                    val r0 = maxRadius * 0.24f
                    drawArc(
                        color = if (rootEntry?.person?.id == selectedPersonId) primary else primaryCont,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(center.x - r0, center.y - r0),
                        size = Size(r0 * 2f, r0 * 2f)
                    )
                    drawArc(
                        color = primary,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(center.x - r0, center.y - r0),
                        size = Size(r0 * 2f, r0 * 2f),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }

                // Overlay labels on populated wedges
                val ringRadii = listOf(0f, maxRadius * 0.24f, maxRadius * 0.48f, maxRadius * 0.74f, maxRadius)
                entries.forEach { entry ->
                    val isMasked = maskLiving && entry.person.isLiving
                    val displayName = if (isMasked) "Privado" else entry.person.givenNames.substringBefore(" ")
                    val (lx, ly) = if (entry.ringIndex == 0) {
                        center.x to (center.y - maxRadius * 0.10f)
                    } else {
                        val midR = (ringRadii[entry.ringIndex] + ringRadii[entry.ringIndex + 1]) / 2f
                        val slots = 1 shl entry.ringIndex
                        val angleDeg = 180.0 + (entry.slotIndex + 0.5) * (180.0 / slots)
                        val rad = Math.toRadians(angleDeg)
                        (center.x + midR * cos(rad)).toFloat() to (center.y + midR * sin(rad)).toFloat()
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        modifier = Modifier.offset {
                            IntOffset((lx - 42f).roundToInt(), (ly - 14f).roundToInt())
                        }
                    ) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // Selected Fan entry card at bottom
        val highlighted = entries.firstOrNull { it.person.id == selectedPersonId }?.person ?: rootEntry?.person
        if (highlighted != null) {
            val isMasked = maskLiving && highlighted.isLiving
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenDetails(highlighted) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(14.dp)
                ) {
                    Icon(Icons.Default.AccountTree, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isMasked) "Persona Viva (Privado)" else highlighted.fullName,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = highlighted.lifeSpanLabel(maskLiving),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Ver ficha",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyTreeState(modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxSize()
            .padding(28.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_archive),
            contentDescription = "Archivo genealógico vacío",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(220.dp, 165.dp)
                .clip(RoundedCornerShape(20.dp))
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Tu árbol genealógico está listo para comenzar",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Importa un archivo .ged de MyHeritage desde la pestaña Migración o añade la primera persona con el botón +.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
