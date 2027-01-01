package ch.cluf.glossarium.ui.components

import androidx.annotation.ArrayRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ch.cluf.glossarium.R
import ch.cluf.glossarium.core.MascotMood
import ch.cluf.glossarium.core.badgeLabel
import ch.cluf.glossarium.core.levelLabel
import ch.cluf.glossarium.core.streakText
import ch.cluf.glossarium.core.xpProgressFraction
import ch.cluf.glossarium.core.xpProgressText
import ch.cluf.glossarium.data.api.Gamification
import ch.cluf.glossarium.data.api.GamificationBadge

@ArrayRes
fun mascotMessagesRes(mood: MascotMood): Int = when (mood) {
    MascotMood.HOME -> R.array.mascot_home
    MascotMood.SESSION -> R.array.mascot_session
    MascotMood.CORRECT -> R.array.encouragement_correct
    MascotMood.WRONG -> R.array.mascot_wrong
    MascotMood.SUMMARY_PERFECT -> R.array.mascot_summary_perfect
    MascotMood.SUMMARY_NORMAL -> R.array.mascot_summary_normal
    MascotMood.EXAM_PASSED -> R.array.mascot_exam_passed
    MascotMood.EXAM_FAILED -> R.array.mascot_exam_failed
}

/** Coco the parrot (emoji only, no image asset) with a contextual bubble. */
@Composable
fun MascotBubble(
    message: String,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.gamification_mascot_label)
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "🦜",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { contentDescription = label },
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Level name + animated XP bar towards the next level (Compose motion scale honoured). */
@Composable
fun LevelBar(
    gamification: Gamification,
    modifier: Modifier = Modifier,
) {
    val fraction by animateFloatAsState(
        targetValue = xpProgressFraction(gamification),
        label = "xp-level-bar",
    )
    val xpLabel = xpProgressText(
        xp = gamification.xp,
        nextLevelXp = gamification.nextLevelXp,
        maxTemplate = stringResource(R.string.gamification_xp_max),
        progressTemplate = stringResource(R.string.gamification_xp_progress),
    )
    val progressLabel = levelLabel(
        level = gamification.level,
        template = stringResource(R.string.gamification_level),
    )
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = progressLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = gamification.levelName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = xpLabel },
        )
        Text(
            text = xpLabel,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Unlocked badges in colour, locked badges greyed with their title still readable. */
@Composable
fun BadgeChip(
    badge: GamificationBadge,
    modifier: Modifier = Modifier,
) {
    val label = badgeLabel(
        unlocked = badge.unlocked,
        title = badge.title,
        unlockedTemplate = stringResource(R.string.gamification_badge_unlocked),
        lockedTemplate = stringResource(R.string.gamification_badge_locked),
    )
    val container = if (badge.unlocked) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val content = if (badge.unlocked) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = container,
        contentColor = content,
        modifier = modifier.semantics { contentDescription = label },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = badge.emoji,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = badge.title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (badge.unlocked) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
    }
}

/** Level bar + streak chip + badge row, shown on the Home screen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GamificationCard(
    gamification: Gamification,
    modifier: Modifier = Modifier,
) {
    val streakLabel = streakText(
        streak = gamification.streak,
        none = stringResource(R.string.gamification_streak_none),
        one = stringResource(R.string.gamification_streak_one),
        manyTemplate = stringResource(R.string.gamification_streak_many),
    )
    val badgesLabel = stringResource(R.string.gamification_badges_title)
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LevelBar(gamification = gamification)
            Text(
                text = "🔥 $streakLabel",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = badgesLabel },
            ) {
                gamification.badges.forEach { badge ->
                    BadgeChip(badge = badge)
                }
            }
        }
    }
}
