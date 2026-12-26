package com.modelcheck.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.modelcheck.app.data.ScoringEngine
import com.modelcheck.app.model.AiCommentaryState
import com.modelcheck.app.model.AiProviderType
import com.modelcheck.app.model.DomainSection
import com.modelcheck.app.model.RankedModel
import com.modelcheck.app.model.RankingViewMode
import java.util.Locale

fun domainIcon(domain: DomainSection): ImageVector = when (domain) {
    DomainSection.OVERALL -> Icons.Rounded.AutoAwesome
    DomainSection.CODING -> Icons.Rounded.Code
    DomainSection.REASONING -> Icons.Rounded.Psychology
    DomainSection.SCIENCE -> Icons.Rounded.Science
    DomainSection.ENTERPRISE -> Icons.Rounded.BusinessCenter
    DomainSection.CHAT -> Icons.Rounded.Forum
}

/**
 * Expressive Material 3 horizontal domain section switcher mirroring official evaluator sections.
 */
@Composable
fun DomainSectionBar(
    activeDomain: DomainSection,
    onSelectDomain: (DomainSection) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(DomainSection.entries, key = { it.id }) { domain ->
            val selected = domain == activeDomain
            val bg by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "domain_bg_${domain.id}"
            )
            val fg by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                label = "domain_fg_${domain.id}"
            )

            Surface(
                onClick = { onSelectDomain(domain) },
                shape = RoundedCornerShape(16.dp),
                color = bg,
                tonalElevation = if (selected) 3.dp else 0.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = domainIcon(domain),
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = domain.titleIt,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = fg
                    )
                }
            }
        }
    }
}

@Composable
fun CreatorAvatar(
    creator: String,
    accentHex: Long,
    size: Dp = 38.dp,
    modifier: Modifier = Modifier
) {
    val accent = Color(accentHex)
    val initials = when (creator.lowercase(Locale.US)) {
        "anthropic" -> "AN"
        "openai" -> "OA"
        "google" -> "GG"
        "deepseek" -> "DS"
        "xai" -> "xA"
        "meta" -> "MT"
        "z.ai" -> "ZA"
        "minimax" -> "MM"
        "moonshot ai" -> "KM"
        else -> creator.take(2).uppercase(Locale.US)
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = accent
        )
    }
}

@Composable
fun EditorialVerdictCard(
    title: String,
    commentary: AiCommentaryState,
    configuredProvider: AiProviderType,
    onRequestAiDeepDive: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (configuredProvider != AiProviderType.LOCAL_ENGINE) {
                    TextButton(
                        onClick = onRequestAiDeepDive,
                        enabled = !commentary.isGenerating
                    ) {
                        if (commentary.isGenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (commentary.isGenerating) "Analisi..." else "Rigenera AI",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = commentary.sourceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            AnimatedContent(
                targetState = commentary.text,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "editorial_text"
            ) { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (commentary.error != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Nota API: ${commentary.error}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
fun RankedModelCard(
    item: RankedModel,
    viewMode: RankingViewMode,
    onClick: () -> Unit,
    onCompareClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeScore = item.scoreFor(viewMode)
    val animScore by animateFloatAsState(
        targetValue = (activeScore / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow),
        label = "row_score_${item.entryKey}_${viewMode.id}"
    )

    val rankBg = when (item.rank) {
        1 -> Color(0xFFFFD54F).copy(alpha = 0.28f)
        2 -> Color(0xFFB0BEC5).copy(alpha = 0.28f)
        3 -> Color(0xFFFFAB91).copy(alpha = 0.28f)
        else -> Color.Transparent
    }
    val rankFg = when (item.rank) {
        1 -> Color(0xFF9A5B00)
        2 -> Color(0xFF37474F)
        3 -> Color(0xFF8C2D12)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val effort = item.effortProfile
    val model = item.model
    val isUnscoredLive = item.performanceScore <= 0.0 && model.isAutoDiscovered
    val scoreColor = when {
        isUnscoredLive -> MaterialTheme.colorScheme.onSurfaceVariant
        viewMode == RankingViewMode.PERFORMANCE -> MaterialTheme.colorScheme.primary
        viewMode == RankingViewMode.VALUE -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.tertiary
    }
    val primaryDisplay = when {
        isUnscoredLive && viewMode != RankingViewMode.SPEED -> "N/D"
        viewMode == RankingViewMode.PERFORMANCE -> String.format(Locale.US, "%.1f", item.performanceScore)
        viewMode == RankingViewMode.VALUE -> "${item.valueScore.toInt()}"
        else -> if (model.outputTokensPerSec > 0.0) "${model.outputTokensPerSec.toInt()}" else "N/D"
    }
    val secondaryRight = when {
        viewMode == RankingViewMode.SPEED -> if (model.ttftSeconds > 0.0) "TTFT ${String.format(Locale.US, "%.2fs", model.ttftSeconds)}" else "Live"
        item.isExpandedEffort && effort?.costPerTaskUsd != null && effort.costPerTaskUsd > 0.0 ->
            "${ScoringEngine.formatPrice(effort.costPerTaskUsd)}/task"
        model.blendedPricePer1M > 0.0 -> "${ScoringEngine.formatPrice(model.blendedPricePer1M)}/M"
        else -> "Free/TBD"
    }

    val metaParts = buildList {
        add(model.creator)
        add(ScoringEngine.formatContext(model.contextWindowTokens))
        if (model.openWeights) add("Open")
        else if (model.isFlashTier) add("Flash")
        if (isUnscoredLive) {
            add("In attesa bench")
        } else if (viewMode == RankingViewMode.PERFORMANCE) {
            if (item.isExpandedEffort && item.effortSourceLabel != null && item.effortSourceScore != null) {
                add("${item.effortSourceLabel} ${String.format(Locale.US, "%.1f", item.effortSourceScore)}")
            } else if (item.coveredBenchmarks == 0) {
                add("Rif.")
            } else if (item.coveredBenchmarks < item.totalSelectedBenchmarks) {
                add("${item.coveredBenchmarks}/${item.totalSelectedBenchmarks}")
            }
        } else if (viewMode == RankingViewMode.VALUE) {
            add("Prest. ${String.format(Locale.US, "%.0f", item.performanceScore)}")
        } else {
            add("tok/s")
        }
    }

    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(rankBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isUnscoredLive) "•" else "${item.rank}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = rankFg
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                CreatorAvatar(
                    creator = model.creator,
                    accentHex = model.accentHex,
                    size = 34.dp
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = model.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (effort != null) {
                            MiniBadge(
                                text = effort.level,
                                bg = effortBadgeBg(effort.level),
                                fg = effortBadgeFg(effort.level)
                            )
                        } else if (model.isAutoDiscovered) {
                            MiniBadge(
                                text = if (model.isCheckpoint) "CKPT" else "NUOVO",
                                bg = MaterialTheme.colorScheme.secondaryContainer,
                                fg = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        } else if (model.isCheckpoint) {
                            MiniBadge(
                                text = "CKPT",
                                bg = MaterialTheme.colorScheme.surfaceContainerHighest,
                                fg = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = primaryDisplay,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = scoreColor
                    )
                    Text(
                        text = secondaryRight,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { animScore },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = when (viewMode) {
                    RankingViewMode.PERFORMANCE -> Color(model.accentHex)
                    RankingViewMode.VALUE -> MaterialTheme.colorScheme.secondary
                    RankingViewMode.SPEED -> MaterialTheme.colorScheme.tertiary
                },
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round
            )

            if (!item.isExpandedEffort && model.reasoningLevels.size >= 2) {
                Spacer(modifier = Modifier.height(7.dp))
                EffortLevelsStrip(levels = model.reasoningLevels)
            }
        }
    }
}

@Composable
fun EffortLevelsStrip(
    levels: List<com.modelcheck.app.model.ReasoningEffortProfile>,
    modifier: Modifier = Modifier
) {
    if (levels.isEmpty()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Effort:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        levels.forEach { lvl ->
            val shortTxt = when (lvl.level.lowercase(Locale.US)) {
                "medium" -> "med"
                "minimal" -> "min"
                "thinking" -> "think"
                else -> lvl.level.lowercase(Locale.US)
            }
            val scoreTxt = lvl.aaIndexV51?.let { String.format(Locale.US, "%.0f", it) }
                ?: lvl.benchLeaderIndex?.let { String.format(Locale.US, "%.0f", it) }
            val label = if (scoreTxt != null) "$shortTxt $scoreTxt" else shortTxt
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (lvl.isBest) effortBadgeBg(lvl.level) else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (lvl.isBest) FontWeight.Bold else FontWeight.Normal
                    ),
                    color = if (lvl.isBest) effortBadgeFg(lvl.level) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
fun effortBadgeBg(level: String): Color = when (level.lowercase(Locale.US)) {
    "max", "xhigh", "thinking" -> MaterialTheme.colorScheme.primaryContainer
    "high" -> MaterialTheme.colorScheme.secondaryContainer
    "medium" -> MaterialTheme.colorScheme.surfaceContainerHighest
    else -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
}

@Composable
fun effortBadgeFg(level: String): Color = when (level.lowercase(Locale.US)) {
    "max", "xhigh" -> MaterialTheme.colorScheme.onPrimaryContainer
    "high" -> MaterialTheme.colorScheme.onSecondaryContainer
    "medium" -> MaterialTheme.colorScheme.onSurfaceVariant
    else -> MaterialTheme.colorScheme.onTertiaryContainer
}

@Composable
fun MiniBadge(
    text: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(99.dp),
        color = bg
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun MetricPill(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
