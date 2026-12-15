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
        label = "row_score_${item.model.id}_${viewMode.id}"
    )

    val rankBg = when (item.rank) {
        1 -> Color(0xFFFFD54F).copy(alpha = 0.25f)
        2 -> Color(0xFFB0BEC5).copy(alpha = 0.26f)
        3 -> Color(0xFFFFAB91).copy(alpha = 0.26f)
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val rankFg = when (item.rank) {
        1 -> Color(0xFFB26A00)
        2 -> Color(0xFF455A64)
        3 -> Color(0xFF9A3412)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(rankBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "#${item.rank}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (item.rank <= 3) rankFg else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                CreatorAvatar(
                    creator = item.model.creator,
                    accentHex = item.model.accentHex,
                    size = 38.dp
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.model.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (item.isParetoOptimal) {
                            MiniBadge(
                                text = "Pareto",
                                bg = MaterialTheme.colorScheme.secondaryContainer,
                                fg = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        if (item.model.openWeights) {
                            Icon(
                                imageVector = Icons.Rounded.LockOpen,
                                contentDescription = "Open Weights",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Text(
                        text = "${item.model.creator} · ${item.model.bestForTag}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(horizontalAlignment = Alignment.End) {
                    val primaryDisplay = when (viewMode) {
                        RankingViewMode.PERFORMANCE -> String.format(Locale.US, "%.1f", item.performanceScore)
                        RankingViewMode.VALUE -> "${item.valueScore.toInt()}"
                        RankingViewMode.SPEED -> "${item.model.outputTokensPerSec.toInt()}"
                    }
                    val secondaryDisplay = when (viewMode) {
                        RankingViewMode.PERFORMANCE -> if (item.coveredBenchmarks < item.totalSelectedBenchmarks) {
                            "${item.coveredBenchmarks}/${item.totalSelectedBenchmarks} bench"
                        } else {
                            "Valore #${item.valueRank}"
                        }
                        RankingViewMode.VALUE -> "Prest. #${item.performanceRank}"
                        RankingViewMode.SPEED -> "tok/s"
                    }
                    val scoreColor = when (viewMode) {
                        RankingViewMode.PERFORMANCE -> MaterialTheme.colorScheme.primary
                        RankingViewMode.VALUE -> MaterialTheme.colorScheme.secondary
                        RankingViewMode.SPEED -> MaterialTheme.colorScheme.tertiary
                    }
                    Text(
                        text = primaryDisplay,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = scoreColor
                    )
                    Text(
                        text = secondaryDisplay,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (viewMode == RankingViewMode.PERFORMANCE && item.coveredBenchmarks < item.totalSelectedBenchmarks) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                FilledTonalIconButton(
                    onClick = onCompareClick,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.CompareArrows,
                        contentDescription = "Confronta in 1v1",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = { animScore },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = when (viewMode) {
                    RankingViewMode.PERFORMANCE -> Color(item.model.accentHex)
                    RankingViewMode.VALUE -> MaterialTheme.colorScheme.secondary
                    RankingViewMode.SPEED -> MaterialTheme.colorScheme.tertiary
                },
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MetricPill(
                    icon = Icons.Rounded.Payments,
                    text = "${ScoringEngine.formatPrice(item.model.blendedPricePer1M)}/1M"
                )
                MetricPill(
                    icon = Icons.Rounded.Bolt,
                    text = "${item.model.outputTokensPerSec.toInt()} tok/s"
                )
                MetricPill(
                    icon = Icons.Rounded.Hub,
                    text = "${item.model.providers.size} fornitori"
                )
                Text(
                    text = ScoringEngine.formatContext(item.model.contextWindowTokens),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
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
