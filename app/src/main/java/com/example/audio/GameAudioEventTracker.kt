package com.example.audio

import com.example.game.CourtPieceEngine
import com.example.game.CourtPieceGameState
import com.example.game.GamePhase

/**
 * Pure state-transition detector that translates real Court Piece gameplay state changes
 * into ordered sound effects, immune to Jetpack Compose recompositions and initial screen loads.
 */
class GameAudioEventTracker {

    private data class Snapshot(
        val handNumber: Int,
        val redealCount: Int,
        val phase: GamePhase,
        val currentTrickIds: List<String>,
        val lastCompletedTrickIds: List<String>,
        val teamATricks: Int,
        val teamBTricks: Int,
        val trumpRevealed: Boolean
    ) {
        val totalTricks: Int get() = teamATricks + teamBTricks
    }

    private var previous: Snapshot? = null

    fun reset() {
        previous = null
    }

    fun onStateChanged(
        state: CourtPieceGameState,
        mySeatIndex: Int
    ): List<GameSoundEffect> {
        val curr = Snapshot(
            handNumber = state.handNumber,
            redealCount = state.redealCount,
            phase = state.phase,
            currentTrickIds = state.currentTrick.map { it.card.id },
            lastCompletedTrickIds = state.lastCompletedTrick.map { it.card.id },
            teamATricks = state.teamATricks,
            teamBTricks = state.teamBTricks,
            trumpRevealed = state.trumpRevealed
        )

        val prev = previous
        if (prev == null) {
            previous = curr
            return emptyList()
        }

        if (curr == prev) {
            return emptyList()
        }

        // New hand, redeal, or restarted match resets the per-hand baseline cleanly.
        val isRestartFromFinished = (prev.phase == GamePhase.HAND_FINISHED || prev.phase == GamePhase.MATCH_OVER) &&
            (curr.phase == GamePhase.NORMAL_AUCTION || curr.phase == GamePhase.TRUMP_SELECTION) &&
            curr.totalTricks == 0
        if (curr.handNumber != prev.handNumber || curr.redealCount != prev.redealCount || isRestartFromFinished) {
            previous = curr
            return emptyList()
        }

        val myTeam = CourtPieceEngine.teamForSeat(mySeatIndex)
        val events = mutableListOf<GameSoundEffect>()

        val trickJustCompleted = curr.totalTricks > prev.totalTricks
        val cardAddedToCurrentTrick = curr.currentTrickIds.size > prev.currentTrickIds.size
        val cardCompletedTrick = trickJustCompleted &&
            curr.lastCompletedTrickIds.isNotEmpty() &&
            curr.lastCompletedTrickIds != prev.lastCompletedTrickIds

        if (cardAddedToCurrentTrick || cardCompletedTrick) {
            events += GameSoundEffect.CARD_PLAY
        }

        if (!prev.trumpRevealed && curr.trumpRevealed) {
            events += GameSoundEffect.TRUMP_REVEAL
        }

        val matchJustEnded = prev.phase != GamePhase.MATCH_OVER &&
            curr.phase == GamePhase.MATCH_OVER &&
            state.winningTeam != null

        if (matchJustEnded) {
            val wonMatch = state.winningTeam == myTeam
            events += if (wonMatch) GameSoundEffect.MATCH_WIN else GameSoundEffect.MATCH_LOSE
        } else if (trickJustCompleted) {
            val winnerTeam = when {
                curr.teamATricks > prev.teamATricks && curr.teamBTricks == prev.teamBTricks -> 0
                curr.teamBTricks > prev.teamBTricks && curr.teamATricks == prev.teamATricks -> 1
                else -> state.lastTrickWinnerSeatIndex?.let { CourtPieceEngine.teamForSeat(it) }
            }
            if (winnerTeam != null) {
                events += if (winnerTeam == myTeam) GameSoundEffect.TRICK_WIN else GameSoundEffect.TRICK_LOSE
            }
        }

        previous = curr
        return events
    }
}
