package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ranking.MatchRankResult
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
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusReconnecting

@Composable
fun MatchResultRankDialog(
    didWin: Boolean,
    result: MatchRankResult?,
    onDismiss: () -> Unit
) {
    val accent = if (result != null) tierAccentColor(result.newTier) else GoldRoyal
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmeraldDeep,
        titleContentColor = GoldHighlight,
        textContentColor = CreamText,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.EmojiEvents, contentDescription = "Match rank result", tint = accent)
                Text(if (didWin) "Victory!" else "Match Complete")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (result == null || result.unrankedReason != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = EmeraldCardSurface,
                        border = BorderStroke(1.dp, GoldRoyal.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Unranked Match", style = MaterialTheme.typography.titleSmall, color = GoldChampagne, fontWeight = FontWeight.Bold)
                            Text(
                                text = result?.unrankedReason ?: "Private rooms and offline matches do not affect competitive rank.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSage
                            )
                        }
                    }
                } else {
                    val deltaText = if (result.rpDelta >= 0) "+${result.rpDelta} RP" else "${result.rpDelta} RP"
                    val deltaColor = if (result.rpDelta >= 0) StatusOnline else StatusReconnecting
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = EmeraldCardSurface,
                        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.8f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(result.newTier.displayName, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.ExtraBold)
                                Text(deltaText, style = MaterialTheme.typography.titleMedium, color = deltaColor, fontWeight = FontWeight.Bold)
                            }
                            RankProgressBar(rp = result.updatedRating.rp)
                            if (result.promoted) {
                                Text("Promoted to ${result.newTier.displayName}! 1-match shield granted.", style = MaterialTheme.typography.labelSmall, color = GoldHighlight)
                            } else if (result.demotionShieldConsumed) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Filled.Shield, contentDescription = "Shield used", tint = GoldChampagne, modifier = Modifier.size(14.dp))
                                    Text("Demotion shield prevented dropping a tier.", style = MaterialTheme.typography.labelSmall, color = GoldChampagne)
                                }
                            } else if (result.demoted) {
                                Text("Demoted to ${result.newTier.displayName}.", style = MaterialTheme.typography.labelSmall, color = StatusReconnecting)
                            }
                            if (result.botCapApplied) {
                                Text("Bot-filled matches are capped at Gold V (1899 RP).", style = MaterialTheme.typography.labelSmall, color = MutedSage)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = GoldRoyal, contentColor = EmeraldAbyss),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Continue", fontWeight = FontWeight.Bold)
            }
        }
    )
}
