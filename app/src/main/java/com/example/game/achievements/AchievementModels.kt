package com.example.game.achievements

import com.example.game.model.GameOutcome
import com.example.game.model.GameState

enum class AchievementId(
    val title: String,
    val description: String,
    val targetProgress: Int? = null,
) {
    OUTFOXED_THE_FOX(
        title = "Outfoxed the Fox",
        description = "Catch the guilty fox before it escapes to the den.",
    ),
    OUTFOXED_BY_FOX(
        title = "Outfoxed by the Fox",
        description = "Lose a case to a sneaky escape or a wrong accusation.",
    ),
    ALL_CLUES_FOUND(
        title = "Every Last Clue",
        description = "Find and decode all 12 clues in a single case.",
        targetProgress = 12,
    ),
    SUSPECTS_RULED_OUT(
        title = "Cleared the Board",
        description = "Rule out all 15 innocent suspects in one case.",
    ),
    NO_CLUES_VICTORY(
        title = "Blind Intuition",
        description = "Find the guilty suspect without decoding a single clue.",
    ),
}

data class AchievementRecord(
    val id: AchievementId,
    val unlocked: Boolean = false,
    val unlockedAtMillis: Long = 0L,
    val timesUnlocked: Int = 0,
    val bestProgress: Int = 0,
)

data class AchievementSnapshot(
    val records: Map<AchievementId, AchievementRecord> =
        AchievementId.entries.associateWith { AchievementRecord(it) },
    val newlyUnlockedThisMatch: List<AchievementId> = emptyList(),
    val activeToast: AchievementId? = null,
) {
    val orderedRecords: List<AchievementRecord>
        get() = AchievementId.entries.map { id -> records[id] ?: AchievementRecord(id) }

    val unlockedCount: Int
        get() = records.values.count { it.unlocked }

    val totalCount: Int
        get() = AchievementId.entries.size

    fun recordFor(id: AchievementId): AchievementRecord =
        records[id] ?: AchievementRecord(id)
}

object AchievementEvaluator {
    fun evaluate(state: GameState): Set<AchievementId> {
        if (!state.isStarted) return emptySet()

        val earned = mutableSetOf<AchievementId>()

        when (state.outcome) {
            GameOutcome.WON -> {
                earned.add(AchievementId.OUTFOXED_THE_FOX)
                if (state.decodedCount == 0) {
                    earned.add(AchievementId.NO_CLUES_VICTORY)
                }
            }
            GameOutcome.LOST_FOX_ESCAPED,
            GameOutcome.LOST_WRONG_ACCUSATION -> {
                earned.add(AchievementId.OUTFOXED_BY_FOX)
            }
            GameOutcome.ONGOING -> Unit
        }

        if (state.clueTiles.isNotEmpty() && state.decodedCount >= state.clueTiles.size) {
            earned.add(AchievementId.ALL_CLUES_FOUND)
        }

        if (state.culpritId.isNotBlank() && state.suspects.size > 1) {
            val culpritState = state.suspects.firstOrNull { it.suspect.id == state.culpritId }
            val nonCulprits = state.suspects.filter { it.suspect.id != state.culpritId }
            if (culpritState != null && !culpritState.isRuledOut && nonCulprits.isNotEmpty() && nonCulprits.all { it.isRuledOut }) {
                earned.add(AchievementId.SUSPECTS_RULED_OUT)
            }
        }

        return earned
    }
}
