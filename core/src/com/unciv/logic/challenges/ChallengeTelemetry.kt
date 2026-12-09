package com.unciv.logic.challenges

import com.unciv.logic.GameInfo
import com.unciv.logic.endless.EndlessCounter

/** Optional platform observer. Contains aggregate facts only, never a seed or a save. */
object ChallengeTelemetry {
    @Volatile var observer: ((String, Snapshot, String) -> Unit)? = null

    data class Snapshot(val mode: String, val attempt: String, val level: String, val rules: String,
                        val rounds: Int, val waves: Int = 0, val stages: Int = 0,
                        val result: String = "", val reason: String = "", val rewardStage: Int = 0)

    fun snapshot(game: GameInfo): Snapshot? {
        game.endless?.let { s ->
            return Snapshot("endless", s.attemptId, s.modeId,
                "${s.modeVersion}:${s.mapVersion}:${s.balanceVersion}:${s.scoringVersion}:${s.difficultyId}" + (s.stageState?.pace?.let { ":$it" } ?: ""),
                s.completedRounds, s.clearedWaves, s.stageState?.let { EndlessCounter.toInt(it.completedStages) } ?: (s.clearedPrefix / 5),
                when (s.status) { "Defeated" -> "defeated"; "Quit" -> "quit"; "Faulted" -> "faulted"; else -> "" },
                reason = s.stageState?.endReason ?: "", rewardStage = s.claimedStages)
        }
        return null
    }

    fun error(mode: String, reason: String, level: String = "") {
        try { observer?.invoke("error", Snapshot(mode, "", level, "", 0), reason) }
        catch (_: Exception) { /* Failure reporting must preserve the original error. */ }
    }

    fun report(action: String, game: GameInfo, detail: String = "") {
        if (observer == null) return
        try { snapshot(game)?.let { observer?.invoke(action, it, detail) } }
        catch (_: Exception) { /* Telemetry must not affect game or save success. */ }
    }
}
