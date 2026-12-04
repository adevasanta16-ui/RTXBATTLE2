package com.example.domain

import com.example.data.model.MatchStatus
import com.example.data.model.PayoutOutcome
import com.example.data.model.TournamentMatch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object MatchResultRules {
  const val MAX_AUTO_PUBLISH_SECONDS = 60L
  const val MIN_AUTO_PUBLISH_SECONDS = 5L
  const val DEFAULT_AUTO_PUBLISH_SECONDS = 15L

  fun clampAutoPublishSeconds(seconds: Long): Long =
    seconds.coerceIn(MIN_AUTO_PUBLISH_SECONDS, MAX_AUTO_PUBLISH_SECONDS)

  fun computeAutoPublishAtMillis(endedAtMillis: Long, delaySeconds: Long): Long {
    val safeDelay = clampAutoPublishSeconds(delaySeconds)
    return endedAtMillis + safeDelay * 1000L
  }

  fun computeRemainingSeconds(match: TournamentMatch, nowMillis: Long): Long {
    if (match.parsedStatus() != MatchStatus.ENDED_PENDING_RESULT) return 0L
    val deadline =
      if (match.autoPublishAtMillis > 0L) {
        match.autoPublishAtMillis
      } else {
        match.endedAtMillis + clampAutoPublishSeconds(match.autoPublishDelaySeconds) * 1000L
      }
    val remainingMs = (deadline - nowMillis).coerceAtLeast(0L)
    return (remainingMs + 999L) / 1000L
  }

  fun isReadyToAutoPublish(match: TournamentMatch, nowMillis: Long): Boolean {
    if (match.parsedStatus() != MatchStatus.ENDED_PENDING_RESULT) return false
    if (match.payoutProcessed) return false
    val deadline =
      if (match.autoPublishAtMillis > 0L) {
        match.autoPublishAtMillis
      } else {
        match.endedAtMillis + clampAutoPublishSeconds(match.autoPublishDelaySeconds) * 1000L
      }
    val hardOneMinuteFailsafe = match.endedAtMillis + MAX_AUTO_PUBLISH_SECONDS * 1000L
    val effectiveDeadline = minOf(deadline, hardOneMinuteFailsafe)
    return nowMillis >= effectiveDeadline
  }

  fun determineWinner(
    player1Uid: String,
    player1Name: String,
    player2Uid: String,
    player2Name: String,
    player1Score: Long,
    player2Score: Long,
  ): Pair<String, String> {
    return if (player1Score >= player2Score) {
      player1Uid to player1Name
    } else {
      player2Uid to player2Name
    }
  }
}

/**
 * Coordinates automatic result publication and atomic winner coin payout within 1 minute
 * of match end, preventing duplicate concurrent execution on the client.
 */
class AutoResultScheduler(
  private val publishAction: suspend (matchId: String) -> Result<PayoutOutcome>,
  private val clockMillis: () -> Long = { System.currentTimeMillis() },
) {
  private val mutex = Mutex()
  private val inFlightIds = mutableSetOf<String>()
  private val completedIds = mutableSetOf<String>()

  suspend fun processDueMatches(matches: List<TournamentMatch>): List<Result<PayoutOutcome>> {
    val now = clockMillis()
    val due =
      mutex.withLock {
        matches
          .filter { match ->
            match.id.isNotBlank() &&
              !completedIds.contains(match.id) &&
              !inFlightIds.contains(match.id) &&
              MatchResultRules.isReadyToAutoPublish(match, now)
          }
          .also { list -> list.forEach { inFlightIds.add(it.id) } }
      }

    if (due.isEmpty()) return emptyList()

    val outcomes = mutableListOf<Result<PayoutOutcome>>()
    for (match in due) {
      val result =
        try {
          publishAction(match.id)
        } finally {
          mutex.withLock { inFlightIds.remove(match.id) }
        }
      if (result.isSuccess) {
        mutex.withLock { completedIds.add(match.id) }
      }
      outcomes.add(result)
    }
    return outcomes
  }
}
