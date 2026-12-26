package com.modelcheck.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
    accentColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.secondary,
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
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "gauge_number"
    )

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
                    0.0f to accentColor,
                    0.5f to secondaryColor,
                    1.0f to accentColor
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
                    fontSize = if (size >= 90.dp) 22.sp else 16.sp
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
 * Chart 1 (Leaderboard): Pure Benchmark Performance Top-7 Horizontal Bar Chart.
 * Zero cost/speed contamination — shows exact capability hierarchy in the active domain.
 */
@Composable
fun PerformanceLeaderboardChart(
    rankedModels: List<RankedModel>,
    onModelSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val topPure = remember(rankedModels) {
        rankedModels.sortedByDescending { it.performanceScore }.take(7)
    }
    if (topPure.isEmpty()) return

    val maxScore = max(100.0, topPure.maxOf { it.performanceScore })

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        topPure.forEachIndexed { idx, item ->
            val targetFrac = (item.performanceScore / maxScore).toFloat().coerceIn(0.08f, 1f)
            val animFrac by animateFloatAsState(
                targetValue = targetFrac,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessLow
                ),
                label = "perf_bar_${item.entryKey}"
            )
            val accent = Color(item.model.accentHex)
            val displayLabel = if (item.isExpandedEffort && item.effortProfile != null) {
                "${item.model.name} (${item.effortProfile.level})"
            } else {
                item.model.name
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onModelSelected(item.entryKey) }
                    .padding(vertical = 2.dp, horizontal = 2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "#${idx + 1}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (idx == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(24.dp)
                        )
                        Text(
                            text = displayLabel,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (idx < 3) FontWeight.Bold else FontWeight.Medium
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = String.format(Locale.US, "%.1f", item.performanceScore),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = accent
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animFrac)
                            .height(10.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(accent.copy(alpha = 0.72f), accent)
                                )
                            )
                    )
                }
            }
        }
    }
}

/**
 * Chart 2 (Leaderboard): Interactive Qualità vs Prezzo (Pareto Frontier) Scatter Plot.
 * X-axis = Log Cost ($/1M blended, left = cheaper, right = pricier)
 * Y-axis = Pure Benchmark Performance Score (0..100)
 * Bubble size = Output speed (tok/s) with animated pulsing highlight on selected model.
 */
@Composable
fun ParetoFrontierChart(
    rankedModels: List<RankedModel>,
    onModelSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (rankedModels.isEmpty()) return

    var selectedKey by remember(rankedModels) {
        mutableStateOf(rankedModels.maxByOrNull { it.valueScore }?.entryKey ?: rankedModels.first().entryKey)
    }
    val selected = rankedModels.firstOrNull { it.entryKey == selectedKey } ?: rankedModels.first()

    val infiniteTransition = rememberInfiniteTransition(label = "pareto_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(1150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val paretoLineColor = MaterialTheme.colorScheme.secondary
    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)

    val minPrice = 0.08
    val maxPrice = max(22.0, rankedModels.maxOf { it.effectiveBlendedPricePer1M } * 1.2)
    val minScore = (rankedModels.minOf { it.performanceScore } - 6.0).coerceAtLeast(0.0)
    val maxScore = (rankedModels.maxOf { it.performanceScore } + 4.0).coerceAtMost(100.0)
    val scoreSpan = max(10.0, maxScore - minScore)

    var bubblePoints by remember { mutableStateOf<List<Pair<RankedModel, Offset>>>(emptyList()) }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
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
                            if (dist < 76.0) {
                                selectedKey = nearest.first.entryKey
                            }
                        }
                    }
                }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 26.dp)
            ) {
                val w = size.width
                val h = size.height

                for (i in 0..3) {
                    val y = h * (i / 3f)
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
                }
                for (i in 0..3) {
                    val x = w * (i / 3f)
                    drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1.dp.toPx())
                }

                fun toOffset(rm: RankedModel): Offset {
                    val safeP = rm.effectiveBlendedPricePer1M.coerceIn(minPrice, maxPrice)
                    val xNorm = (ln(safeP / minPrice) / ln(maxPrice / minPrice)).toFloat().coerceIn(0.04f, 0.96f)
                    val yNorm = ((rm.performanceScore - minScore) / scoreSpan).toFloat().coerceIn(0.06f, 0.94f)
                    return Offset(x = xNorm * w, y = h - yNorm * h)
                }

                val computed = rankedModels.map { it to toOffset(it) }
                bubblePoints = computed.map { (rm, off) ->
                    rm to Offset(off.x + 18.dp.toPx(), off.y + 18.dp.toPx())
                }

                val paretoPoints = computed
                    .filter { it.first.isParetoOptimal }
                    .sortedBy { it.first.effectiveBlendedPricePer1M }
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
                        color = paretoLineColor.copy(alpha = 0.8f),
                        style = Stroke(
                            width = 2.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        )
                    )
                }

                for ((rm, pt) in computed) {
                    val isSelected = rm.entryKey == selected.entryKey
                    val speedRadius = (6.5f + (rm.model.outputTokensPerSec / 65f).toFloat().coerceIn(0f, 7.5f)).dp.toPx()
                    val accent = Color(rm.model.accentHex)

                    if (isSelected) {
                        drawCircle(
                            color = primaryColor.copy(alpha = 0.18f),
                            radius = speedRadius * pulseScale + 6.dp.toPx(),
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

            Text(
                text = "Prestazioni pure ↑",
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
                    .padding(bottom = 5.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        val selectedTitle = if (selected.isExpandedEffort && selected.effortProfile != null) {
            "${selected.model.name} (${selected.effortProfile.level}) · Valore #${selected.valueRank}"
        } else {
            "${selected.model.name} · Valore #${selected.valueRank}"
        }
        val selectedCostText = if (selected.isExpandedEffort && selected.effortProfile?.costPerTaskUsd != null && selected.effortProfile.costPerTaskUsd > 0.0) {
            "${ScoringEngine.formatPrice(selected.effortProfile.costPerTaskUsd)}/task"
        } else {
            "${ScoringEngine.formatPrice(selected.model.blendedPricePer1M)}/1M"
        }

        Surface(
            onClick = { onModelSelected(selected.entryKey) },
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
                            text = selectedTitle,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Prest. ${String.format(Locale.US, "%.1f", selected.performanceScore)} · Valore ${selected.valueScore.toInt()} · $selectedCostText",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = if (selected.isParetoOptimal) "Pareto ★" else "Scheda →",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected.isParetoOptimal) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/**
 * Chart 1 (1v1): 6-Domain Pure Capability Radar Chart (ZERO price/speed mixed in!).
 * Axes: Generale (AA), Coding, Ragionamento, Scienza, Enterprise (Vals), Chat (Arena).
 */
@Composable
fun DuelCapabilityRadarChart(
    rankedA: RankedModel,
    rankedB: RankedModel,
    modifier: Modifier = Modifier
) {
    val axes = listOf(
        "Generale",
        "Enterprise",
        "Chat",
        "Coding",
        "Scienza",
        "Ragion."
    )

    fun extractDomainAxes(rm: RankedModel): List<Float> {
        val s = rm.model.scores
        val gen = s["aa_intel"]?.let { (it - 15.0) / 50.0 }
            ?: s["benchleader"]?.let { (it - 45.0) / 45.0 }
            ?: 0.14
        val ent = s["vals_index"]?.let { (it - 45.0) / 30.0 } ?: 0.14
        val chat = listOfNotNull(
            s["lmarena"]?.let { (it - 1445.0) / 90.0 },
            s["livebench_language"]?.let { (it - 55.0) / 37.0 }
        ).takeIf { it.isNotEmpty() }?.average() ?: 0.14
        val coding = listOfNotNull(
            s["swe_pro"]?.let { (it - 55.0) / 43.0 },
            s["livebench_coding"]?.let { (it - 55.0) / 37.0 },
            s["terminal_bench"]?.let { (it - 35.0) / 37.0 },
            s["aa_coding"]?.let { (it - 10.0) / 60.0 }
        ).takeIf { it.isNotEmpty() }?.average() ?: 0.14
        val sci = listOfNotNull(
            s["vals_science"]?.let { (it - 35.0) / 40.0 },
            s["terminal_bench_science"]?.let { (it - 5.0) / 83.0 }
        ).takeIf { it.isNotEmpty() }?.average() ?: 0.14
        val reas = listOfNotNull(
            s["livebench_reasoning"]?.let { (it - 50.0) / 46.0 },
            s["hle_diamond"]?.let { (it - 10.0) / 75.0 }
        ).takeIf { it.isNotEmpty() }?.average() ?: 0.14

        return listOf(gen, ent, chat, coding, sci, reas).map { it.toFloat().coerceIn(0.10f, 1.0f) }
    }

    val targetA = remember(rankedA.model.id) { extractDomainAxes(rankedA) }
    val targetB = remember(rankedB.model.id) { extractDomainAxes(rankedB) }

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
            Canvas(modifier = Modifier.size(205.dp)) {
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

                for (i in 0 until count) {
                    drawLine(gridColor, center, pointAt(i, 1f), strokeWidth = 1.dp.toPx())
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
                        drawCircle(color = color, radius = 3.8.dp.toPx(), center = pointAt(idx, v))
                    }
                }

                drawPolygon(animA, colorA)
                drawPolygon(animB, colorB)
            }

            Text(axes[0], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.TopCenter))
            Text(axes[1], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.TopEnd).padding(top = 52.dp, end = 8.dp))
            Text(axes[2], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 52.dp, end = 16.dp))
            Text(axes[3], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.BottomCenter))
            Text(axes[4], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 52.dp, start = 10.dp))
            Text(axes[5], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.TopStart).padding(top = 52.dp, start = 10.dp))
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = colorA, label = rankedA.model.name)
            LegendDot(color = colorB, label = rankedB.model.name)
        }
    }
}

/**
 * Multi-model (2-5) pure capability radar chart on the same 6 domains as DuelCapabilityRadarChart.
 */
@Composable
fun MultiModelRadarChart(
    models: List<RankedModel>,
    modifier: Modifier = Modifier
) {
    if (models.isEmpty()) return
    val axes = listOf("AA v5.1", "Coding", "Logica", "Scienza", "Enterprise", "Chat")
    val palette = listOf(
        Color(0xFF2563EB),
        Color(0xFFD97706),
        Color(0xFF10B981),
        Color(0xFF8B5CF6),
        Color(0xFFEC4899)
    )

    fun extractAxes(rm: RankedModel): List<Float> {
        val m = rm.model
        val aa = ((m.scores["aa_intel"] ?: 25.0) / 68.0).coerceIn(0.10, 1.0).toFloat()
        val codingVals = listOfNotNull(m.scores["swe_pro"], m.scores["terminal_bench"], m.scores["livebench_coding"])
        val coding = if (codingVals.isNotEmpty()) (codingVals.average() / 95.0).coerceIn(0.10, 1.0).toFloat() else 0.12f
        val logicVals = listOfNotNull(m.scores["livebench_reasoning"], m.scores["hle_diamond"])
        val logic = if (logicVals.isNotEmpty()) (logicVals.average() / 92.0).coerceIn(0.10, 1.0).toFloat() else 0.12f
        val sciVals = listOfNotNull(m.scores["terminal_bench_science"], m.scores["vals_science"])
        val science = if (sciVals.isNotEmpty()) (sciVals.average() / 85.0).coerceIn(0.10, 1.0).toFloat() else 0.12f
        val ent = ((m.scores["vals_index"] ?: 40.0) / 76.0).coerceIn(0.10, 1.0).toFloat()
        val chat = m.scores["lmarena"]?.let { (((it - 1435.0) / 115.0)).coerceIn(0.10, 1.0).toFloat() } ?: 0.12f
        return listOf(aa, coding, logic, science, ent, chat)
    }

    val series = remember(models) {
        models.take(5).mapIndexed { idx, rm ->
            Triple(rm, extractAxes(rm), palette[idx % palette.size])
        }
    }
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(205.dp)) {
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

                for (i in 0 until count) {
                    drawLine(gridColor, center, pointAt(i, 1f), strokeWidth = 1.dp.toPx())
                }

                series.forEach { (_, values, color) ->
                    val path = Path().apply {
                        values.forEachIndexed { idx, v ->
                            val pt = pointAt(idx, v)
                            if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                        }
                        close()
                    }
                    drawPath(path, color = color.copy(alpha = 0.12f))
                    drawPath(path, color = color, style = Stroke(width = 2.2.dp.toPx()))
                    values.forEachIndexed { idx, v ->
                        drawCircle(color = color, radius = 3.2.dp.toPx(), center = pointAt(idx, v))
                    }
                }
            }

            Text(axes[0], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.TopCenter))
            Text(axes[1], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.TopEnd).padding(top = 52.dp, end = 8.dp))
            Text(axes[2], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 52.dp, end = 16.dp))
            Text(axes[3], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.BottomCenter))
            Text(axes[4], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 52.dp, start = 10.dp))
            Text(axes[5], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.TopStart).padding(top = 52.dp, start = 10.dp))
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            series.chunked(2).forEach { pair ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    pair.forEach { (rm, _, color) ->
                        LegendDot(color = color, label = rm.model.name)
                    }
                }
            }
        }
    }
}

/**
 * Chart 2 (1v1): Dedicated Value (Qualità/Prezzo) & Speed Efficiency Comparison Chart.
 * Keeps cost/speed visuals cleanly separated from pure capability benchmarks!
 */
@Composable
fun DuelValueSpeedChart(
    rankedA: RankedModel,
    rankedB: RankedModel,
    modifier: Modifier = Modifier
) {
    val maxPrice = max(rankedA.model.blendedPricePer1M, rankedB.model.blendedPricePer1M).coerceAtLeast(0.05)
    val costAffordabilityA = ((1.0 - (rankedA.model.blendedPricePer1M / (maxPrice * 1.15))) * 100.0).coerceIn(10.0, 100.0)
    val costAffordabilityB = ((1.0 - (rankedB.model.blendedPricePer1M / (maxPrice * 1.15))) * 100.0).coerceIn(10.0, 100.0)

    val rows = listOf(
        Triple("Indice Qualità / Prezzo", "${rankedA.valueScore.toInt()}/100" to "${rankedB.valueScore.toInt()}/100", rankedA.valueScore to rankedB.valueScore),
        Triple("Convenienza Listino ($/1M)", ScoringEngine.formatPrice(rankedA.model.blendedPricePer1M) to ScoringEngine.formatPrice(rankedB.model.blendedPricePer1M), costAffordabilityA to costAffordabilityB),
        Triple("Indice Velocità & Latenza", "${rankedA.model.outputTokensPerSec.toInt()} tok/s" to "${rankedB.model.outputTokensPerSec.toInt()} tok/s", rankedA.speedScore to rankedB.speedScore)
    )

    val colorA = MaterialTheme.colorScheme.primary
    val colorB = MaterialTheme.colorScheme.tertiary

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        rows.forEachIndexed { idx, (label, formattedPair, scorePair) ->
            val animA by animateFloatAsState(
                targetValue = (scorePair.first / 100.0).toFloat().coerceIn(0.06f, 1f),
                animationSpec = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow),
                label = "val_barA_$idx"
            )
            val animB by animateFloatAsState(
                targetValue = (scorePair.second / 100.0).toFloat().coerceIn(0.06f, 1f),
                animationSpec = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow),
                label = "val_barB_$idx"
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall
                )
                // Model A row
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = rankedA.model.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(96.dp)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(9.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animA)
                                .height(9.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(colorA)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formattedPair.first,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = colorA,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(64.dp)
                    )
                }
                // Model B row
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = rankedB.model.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(96.dp)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(9.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animB)
                                .height(9.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(colorB)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formattedPair.second,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = colorB,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(64.dp)
                    )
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
        targetValue = if (duel.valueA == null) 0f else (duel.normalizedA / 100.0).toFloat().coerceIn(0.05f, 1f),
        animationSpec = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow),
        label = "barA_${duel.id}"
    )
    val animB by animateFloatAsState(
        targetValue = if (duel.valueB == null) 0f else (duel.normalizedB / 100.0).toFloat().coerceIn(0.05f, 1f),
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
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(topStart = 99.dp, bottomStart = 99.dp))
                    .background(mutedBar),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (animA > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animA)
                            .height(8.dp)
                            .clip(RoundedCornerShape(topStart = 99.dp, bottomStart = 99.dp))
                            .background(if (duel.winnerSide == -1) colorA else colorA.copy(alpha = 0.45f))
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(topEnd = 99.dp, bottomEnd = 99.dp))
                    .background(mutedBar),
                contentAlignment = Alignment.CenterStart
            ) {
                if (animB > 0f) {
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
}
