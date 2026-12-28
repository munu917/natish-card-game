package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PlayerRankingDoc
import com.example.ranking.RankTier
import com.example.ui.components.RankProgressBar
import com.example.ui.components.tierAccentColor
import com.example.ui.theme.CreamText
import com.example.ui.theme.EmeraldAbyss
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.GoldRoyal
import com.example.ui.theme.MutedSage

@Composable
fun RankingDialog(
    rankingDoc: PlayerRankingDoc,
    onDismiss: () -> Unit
) {
    var selectedFormat by rememberSaveable { mutableIntStateOf(4) }
    val rating = rankingDoc.formatRating(selectedFormat)
    val currentTier = rating.tier
    val rpToNext = RankTier.rpToNextTier(rating.rp)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmeraldDeep,
        titleContentColor = GoldHighlight,
        textContentColor = CreamText,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.EmojiEvents, contentDescription = "Competitive rankings", tint = GoldHighlight)
                Text("Rank Progress (27 Tiers)")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(4, 6).forEach { fmt ->
                        val selected = selectedFormat == fmt
                        OutlinedButton(
                            onClick = { selectedFormat = fmt },
                            border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) GoldHighlight else GoldRoyal.copy(alpha = 0.4f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) EmeraldCardSurface else EmeraldAbyss.copy(alpha = 0.4f),
                                contentColor = if (selected) GoldChampagne else CreamText
                            ),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("rank_tab_${fmt}p")
                        ) {
                            Text("${fmt}-Player", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldCardSurface,
                    border = BorderStroke(1.2.dp, tierAccentColor(currentTier).copy(alpha = 0.8f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = currentTier.displayName,
                                style = MaterialTheme.typography.titleLarge,
                                color = tierAccentColor(currentTier),
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${rating.rp} RP",
                                style = MaterialTheme.typography.titleMedium,
                                color = GoldChampagne,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        RankProgressBar(rp = rating.rp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = rpToNext?.let { "$it RP to next tier" } ?: "Max Tier Reached",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSage
                            )
                            Text(
                                text = "${rating.wins}W / ${rating.losses}L",
                                style = MaterialTheme.typography.labelSmall,
                                color = CreamText
                            )
                        }
                        if (rating.demotionShieldActive) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.Shield, contentDescription = "Demotion shield", tint = GoldChampagne, modifier = Modifier.size(14.dp))
                                Text("1-match demotion shield active", style = MaterialTheme.typography.labelSmall, color = GoldChampagne)
                            }
                        }
                    }
                }

                Text(
                    text = "Private rooms: unranked • Bot-filled Quick Match: capped at Gold V (1899 RP) • Ratings are server-authoritative.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSage
                )

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 175.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(RankTier.entries, key = { it.name }) { tier ->
                        val isCurrent = tier == currentTier
                        val rangeLabel = tier.nextTierMinRp?.let { "${tier.minRp}–${it - 1} RP" } ?: "${tier.minRp}+ RP"
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isCurrent) EmeraldAbyss else EmeraldCardSurface.copy(alpha = 0.55f),
                            border = if (isCurrent) BorderStroke(1.2.dp, tierAccentColor(tier)) else null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tier.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isCurrent) tierAccentColor(tier) else CreamText,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                )
                                Text(
                                    text = rangeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSage
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Done", color = GoldChampagne, fontWeight = FontWeight.Bold)
            }
        }
    )
}
