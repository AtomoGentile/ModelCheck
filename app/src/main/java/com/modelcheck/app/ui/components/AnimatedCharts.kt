package com.modelcheck.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.modelcheck.app.data.ScoringEngine
import com.modelcheck.app.model.MetricDuel
import com.modelcheck.app.model.RankedModel
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sin

/**
 * Spring-animated Material 3 radial score gauge tuned for 120Hz displays.
 */
@Composable
fun AnimatedScoreGauge(
    score: Double,
    size: Dp = 94.dp,
    strokeWidth: Dp = 9.dp,
    label: String = "SCORE",
    modifier: Modifier = Modifier
) {
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }

    val target = if (appeared) (score.toFloat() / 100f).coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = target,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "gauge_progress"
    )
    val animatedNumber by animateFloatAsState(
        targetValue = if (appeared) score.toFloat() else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "gauge_number"
    )

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val track = MaterialTheme.colorScheme.surfaceContainerHighest

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)

            drawArc(
                color = track,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            drawArc(
                brush = Brush.sweepGradient(
                    0.0f to primary,
                    0.5f to secondary,
                    1.0f to primary
                ),
                startAngle = 135f,
                sweepAngle = 270f * animatedProgress,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = String.format(Locale.US, "%.1f", animatedNumber),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (size >= 90.dp) 22.sp else 17.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Interactive Pareto Frontier Scatter Plot:
 * X-axis = Log Cost ($/1M blended, left = cheaper, right = pricier)
 * Y-axis = Selected Benchmark Intelligence Score (0..100)
 * Bubble size = Output speed (tok/s)
 */
@Composable
fun ParetoFrontierChart(
    rankedModels: List<RankedModel>,
    onModelSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (rankedModels.isEmpty()) return

    var selectedId by remember(rankedModels) { mutableStateOf(rankedModels.first().model.id) }
    val selected = rankedModels.firstOrNull { it.model.id == selectedId } ?: rankedModels.first()

    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val paretoLineColor = MaterialTheme.colorScheme.secondary
    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLow

    val minPrice = 0.08
    val maxPrice = max(20.0, rankedModels.maxOf { it.model.blendedPricePer1M } * 1.2)
    val minScore = (rankedModels.minOf { it.benchmarkScore } - 6.0).coerceAtLeast(0.0)
    val maxScore = (rankedModels.maxOf { it.benchmarkScore } + 4.0).coerceAtMost(100.0)
    val scoreSpan = max(10.0, maxScore - minScore)

    var bubblePoints by remember { mutableStateOf<List<Pair<RankedModel, Offset>>>(emptyList()) }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(215.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(surfaceColor)
                .pointerInput(rankedModels) {
                    detectTapGestures { tapOffset ->
                        val nearest = bubblePoints.minByOrNull { (_, pt) ->
                            hypot((pt.x - tapOffset.x).toDouble(), (pt.y - tapOffset.y).toDouble())
                        }
                        if (nearest != null) {
                            val dist = hypot(
                                (nearest.second.x - tapOffset.x).toDouble(),
                                (nearest.second.y - tapOffset.y).toDouble()
                            )
                            if (dist < 72.0) {
                                selectedId = nearest.first.model.id
                            }
                        }
                    }
                }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(215.dp)
                    .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 24.dp)
            ) {
                val w = size.width
                val h = size.height

                // Grid lines
                for (i in 0..3) {
                    val y = h * (i / 3f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                for (i in 0..3) {
                    val x = w * (i / 3f)
                    drawLine(
                        color = gridColor,
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                fun toOffset(rm: RankedModel): Offset {
                    val safeP = rm.model.blendedPricePer1M.coerceIn(minPrice, maxPrice)
                    val xNorm = (ln(safeP / minPrice) / ln(maxPrice / minPrice)).toFloat().coerceIn(0.03f, 0.97f)
                    val yNorm = ((rm.benchmarkScore - minScore) / scoreSpan).toFloat().coerceIn(0.05f, 0.95f)
                    return Offset(x = xNorm * w, y = h - yNorm * h)
                }

                val computed = rankedModels.map { it to toOffset(it) }
                bubblePoints = computed.map { (rm, off) ->
                    rm to Offset(off.x + 18.dp.toPx(), off.y + 16.dp.toPx())
                }

                // Draw Pareto curve sorted by price ascending
                val paretoPoints = computed
                    .filter { it.first.isParetoOptimal }
                    .sortedBy { it.first.model.blendedPricePer1M }
                    .map { it.second }

                if (paretoPoints.size >= 2) {
                    val path = Path().apply {
                        moveTo(paretoPoints.first().x, paretoPoints.first().y)
                        for (i in 1 until paretoPoints.size) {
                            lineTo(paretoPoints[i].x, paretoPoints[i].y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = paretoLineColor.copy(alpha = 0.75f),
                        style = Stroke(
                            width = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        )
                    )
                }

                // Draw model bubbles (size encodes speed!)
                for ((rm, pt) in computed) {
                    val isSelected = rm.model.id == selected.model.id
                    val speedRadius = (6.5f + (rm.model.outputTokensPerSec / 65f).toFloat().coerceIn(0f, 7.5f)).dp.toPx()
                    val accent = Color(rm.model.accentHex)

                    if (isSelected) {
                        drawCircle(
                            color = primaryColor.copy(alpha = 0.22f),
                            radius = speedRadius + 8.dp.toPx(),
                            center = pt
                        )
                    }
                    if (rm.isParetoOptimal) {
                        drawCircle(
                            color = paretoLineColor,
                            radius = speedRadius + 2.5.dp.toPx(),
                            center = pt,
                            style = Stroke(width = 1.8.dp.toPx())
                        )
                    }
                    drawCircle(
                        color = if (isSelected) accent else accent.copy(alpha = 0.80f),
                        radius = speedRadius,
                        center = pt
                    )
                }
            }

            // Axis hint labels
            Text(
                text = "Più intelligente ↑",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
            Text(
                text = "Economico ←  Costo $/1M (log)  → Premium",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Interactive selected bubble readout
        Surface(
            onClick = { onModelSelected(selected.model.id) },
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(selected.model.accentHex))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "#${selected.rank} ${selected.model.name}",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Bench ${String.format(Locale.US, "%.1f", selected.benchmarkScore)} · ${ScoringEngine.formatPrice(selected.model.blendedPricePer1M)}/1M · ${selected.model.outputTokensPerSec.toInt()} tok/s",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = if (selected.isParetoOptimal) "Pareto ★" else "Dettagli →",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected.isParetoOptimal) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/**
 * 6-axis animated Radar / Spider Chart comparing Model A vs Model B in 1v1.
 */
@Composable
fun DuelRadarChart(
    rankedA: RankedModel,
    rankedB: RankedModel,
    modifier: Modifier = Modifier
) {
    val axes = listOf(
        "AA Index",
        "Vals AI",
        "LMArena",
        "Coding/LB",
        "Velocità",
        "Valore $"
    )

    fun extractAxes(rm: RankedModel): List<Float> {
        val aa = rm.model.scores["aa_intel"]?.let { (it - 25.0) / 45.0 } ?: 0.15
        val vals = rm.model.scores["vals_index"]?.let { (it - 40.0) / 40.0 } ?: 0.15
        val arena = rm.model.scores["lmarena"]?.let { (it - 1280.0) / 170.0 } ?: 0.15
        val codingParts = listOfNotNull(
            rm.model.scores["swe_pro"]?.let { (it - 45.0) / 55.0 },
            rm.model.scores["livebench"]?.let { (it - 50.0) / 45.0 }
        )
        val coding = if (codingParts.isNotEmpty()) codingParts.average() else 0.15
        val speed = rm.speedScore / 100.0
        val value = rm.valueScore / 100.0
        return listOf(aa, vals, arena, coding, speed, value).map { it.toFloat().coerceIn(0.10f, 1.0f) }
    }

    val targetA = remember(rankedA.model.id, rankedA.compositeScore) { extractAxes(rankedA) }
    val targetB = remember(rankedB.model.id, rankedB.compositeScore) { extractAxes(rankedB) }

    val animA = targetA.mapIndexed { idx, v ->
        animateFloatAsState(
            targetValue = v,
            animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow),
            label = "radarA_$idx"
        ).value
    }
    val animB = targetB.mapIndexed { idx, v ->
        animateFloatAsState(
            targetValue = v,
            animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow),
            label = "radarB_$idx"
        ).value
    }

    val colorA = MaterialTheme.colorScheme.primary
    val colorB = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(235.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(205.dp)
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension * 0.40f
                val count = axes.size

                fun pointAt(axisIdx: Int, fraction: Float): Offset {
                    val angle = -PI / 2.0 + (2.0 * PI * axisIdx / count)
                    return Offset(
                        x = center.x + (radius * fraction * cos(angle)).toFloat(),
                        y = center.y + (radius * fraction * sin(angle)).toFloat()
                    )
                }

                // Concentric hexagonal rings
                listOf(0.33f, 0.66f, 1.0f).forEach { ring ->
                    val path = Path().apply {
                        for (i in 0 until count) {
                            val pt = pointAt(i, ring)
                            if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                        }
                        close()
                    }
                    drawPath(path, color = gridColor, style = Stroke(width = 1.dp.toPx()))
                }

                // Spokes
                for (i in 0 until count) {
                    drawLine(
                        color = gridColor,
                        start = center,
                        end = pointAt(i, 1f),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                fun drawPolygon(values: List<Float>, color: Color) {
                    val path = Path().apply {
                        values.forEachIndexed { idx, v ->
                            val pt = pointAt(idx, v)
                            if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                        }
                        close()
                    }
                    drawPath(path, color = color.copy(alpha = 0.22f))
                    drawPath(path, color = color, style = Stroke(width = 2.4.dp.toPx()))
                    values.forEachIndexed { idx, v ->
                        drawCircle(color = color, radius = 3.5.dp.toPx(), center = pointAt(idx, v))
                    }
                }

                drawPolygon(animA, colorA)
                drawPolygon(animB, colorB)
            }

            // Crisp axis labels positioned around the hexagon
            Text(
                text = axes[0],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.TopCenter)
            )
            Text(
                text = axes[1],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 52.dp, end = 12.dp)
            )
            Text(
                text = axes[2],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 52.dp, end = 10.dp)
            )
            Text(
                text = axes[3],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
            Text(
                text = axes[4],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 52.dp, start = 10.dp)
            )
            Text(
                text = axes[5],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 52.dp, start = 14.dp)
            )
        }

        // Legend
        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = colorA, label = rankedA.model.name)
            LegendDot(color = colorB, label = rankedB.model.name)
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Dual-sided animated comparison bar for 1v1 duels.
 */
@Composable
fun TugOfWarMetricRow(
    duel: MetricDuel,
    modifier: Modifier = Modifier
) {
    val animA by animateFloatAsState(
        targetValue = (duel.normalizedA / 100.0).toFloat().coerceIn(0.05f, 1f),
        animationSpec = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow),
        label = "barA_${duel.id}"
    )
    val animB by animateFloatAsState(
        targetValue = (duel.normalizedB / 100.0).toFloat().coerceIn(0.05f, 1f),
        animationSpec = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow),
        label = "barB_${duel.id}"
    )

    val colorA = MaterialTheme.colorScheme.primary
    val colorB = MaterialTheme.colorScheme.tertiary
    val mutedBar = MaterialTheme.colorScheme.surfaceContainerHighest

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = duel.formattedA,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (duel.winnerSide == -1) FontWeight.ExtraBold else FontWeight.Medium
                ),
                color = if (duel.winnerSide == -1) colorA else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(78.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = duel.label,
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = duel.evaluator,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = duel.formattedB,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (duel.winnerSide == 1) FontWeight.ExtraBold else FontWeight.Medium
                ),
                color = if (duel.winnerSide == 1) colorB else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.width(78.dp)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left bar grows right-to-left from center
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(topStart = 99.dp, bottomStart = 99.dp))
                    .background(mutedBar),
                contentAlignment = Alignment.CenterEnd
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animA)
                        .height(8.dp)
                        .clip(RoundedCornerShape(topStart = 99.dp, bottomStart = 99.dp))
                        .background(if (duel.winnerSide == -1) colorA else colorA.copy(alpha = 0.45f))
                )
            }
            // Right bar grows left-to-right from center
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(topEnd = 99.dp, bottomEnd = 99.dp))
                    .background(mutedBar),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animB)
                        .height(8.dp)
                        .clip(RoundedCornerShape(topEnd = 99.dp, bottomEnd = 99.dp))
                        .background(if (duel.winnerSide == 1) colorB else colorB.copy(alpha = 0.45f))
                )
            }
        }
    }
}
