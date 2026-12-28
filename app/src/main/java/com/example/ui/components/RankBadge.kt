package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ranking.RankTier
import com.example.ui.theme.EmeraldAbyss
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.GoldRoyal
import com.example.ui.theme.MutedSage

@Composable
fun tierAccentColor(tier: RankTier): Color = when {
    tier.ordinal <= RankTier.BRONZE_III.ordinal -> Color(0xFFCD8B5B)
    tier.ordinal <= RankTier.SILVER_IV.ordinal -> Color(0xFFC7D0D8)
    tier.ordinal <= RankTier.GOLD_V.ordinal -> GoldRoyal
    tier.ordinal <= RankTier.PLATINUM_V.ordinal -> Color(0xFF6ED3CF)
    tier.ordinal <= RankTier.DIAMOND_VI.ordinal -> Color(0xFF7BB8FF)
    tier == RankTier.HEROIC || tier == RankTier.ELITE_HEROIC -> Color(0xFFFF8F6E)
    tier == RankTier.MASTER -> Color(0xFFD699FF)
    else -> GoldHighlight
}

@Composable
fun RankBadgeChip(
    tier: RankTier,
    rp: Int,
    shieldActive: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accent = tierAccentColor(tier)
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = EmeraldCardSurface.copy(alpha = 0.94f),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.85f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .testTag("rank_badge_chip")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = "Rank tier ${tier.displayName}",
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = tier.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "$rp RP",
                style = MaterialTheme.typography.labelSmall,
                color = MutedSage
            )
            if (shieldActive) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = "Demotion shield active",
                    tint = GoldChampagne,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun RankProgressBar(
    rp: Int,
    modifier: Modifier = Modifier
) {
    val tier = RankTier.fromRp(rp)
    val accent = tierAccentColor(tier)
    val fraction = RankTier.progressFraction(rp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(EmeraldAbyss)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(accent)
        )
    }
}

@Composable
fun AiSeatChip(
    label: String = "AI",
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = Color(0xFF1F3B4D),
        border = BorderStroke(0.6.dp, Color(0xFF6ED3CF).copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.SmartToy,
                contentDescription = "AI controlled player",
                tint = Color(0xFF8BE8E5),
                modifier = Modifier.size(8.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF8BE8E5),
                fontSize = 8.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}
