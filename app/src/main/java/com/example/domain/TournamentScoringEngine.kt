package com.example.domain

import com.example.data.model.FreeFireMap
import com.example.data.model.MapPlayerScore
import com.example.data.model.TournamentLeaderboardEntry
import com.example.data.model.TournamentMapConfig

object TournamentScoringEngine {

  const val MAX_MAPS_PER_TOURNAMENT = 5

  private val PLACEMENT_POINTS =
    mapOf(
      1L to 12L,
      2L to 9L,
      3L to 8L,
      4L to 7L,
      5L to 6L,
      6L to 5L,
      7L to 4L,
      8L to 3L,
      9L to 2L,
      10L to 1L,
    )

  fun calculateMapPoints(placement: Long, kills: Long): Long {
    val placementPts = PLACEMENT_POINTS[placement] ?: 0L
    val killPts = kills.coerceAtLeast(0L)
    return placementPts + killPts
  }

  fun sanitizeSelectedMaps(maps: List<String>): List<String> =
    maps
      .mapNotNull { FreeFireMap.fromRaw(it)?.displayName }
      .distinct()
      .take(MAX_MAPS_PER_TOURNAMENT)

  fun buildOrderedMapConfigs(
    selectedMaps: List<String>,
    existingConfigs: List<TournamentMapConfig> = emptyList(),
  ): List<TournamentMapConfig> {
    val safeMaps = sanitizeSelectedMaps(selectedMaps)
    val byName = existingConfigs.associateBy { it.mapName }
    return safeMaps.mapIndexed { index, mapName ->
      val prev = byName[mapName]
      if (prev != null) {
        prev.copy(orderIndex = index.toLong())
      } else {
        TournamentMapConfig(
          mapName = mapName,
          orderIndex = index.toLong(),
          roomId = "",
          roomPassword = "",
          resultsEntered = false,
          entries = emptyList(),
        )
      }
    }
  }

  fun calculateCombinedLeaderboard(
    mapConfigs: List<TournamentMapConfig>,
    prizePoolCoins: Long,
    paidWinnerUids: Set<String> = emptySet(),
  ): List<TournamentLeaderboardEntry> {
    if (mapConfigs.isEmpty()) return emptyList()

    val aggregated = linkedMapOf<String, MutableTriple>()
    mapConfigs.sortedBy { it.orderIndex }.forEach { mapConfig ->
      mapConfig.entries.forEach { entry ->
        if (entry.playerUid.isBlank()) return@forEach
        val current =
          aggregated.getOrPut(entry.playerUid) {
            MutableTriple(
              playerName = entry.playerName.ifBlank { entry.playerUid },
              totalKills = 0L,
              totalPoints = 0L,
            )
          }
        if (entry.playerName.isNotBlank()) {
          current.playerName = entry.playerName
        }
        current.totalKills += entry.kills.coerceAtLeast(0L)
        current.totalPoints +=
          if (entry.points > 0L) entry.points
          else calculateMapPoints(entry.placement, entry.kills)
      }
    }

    if (aggregated.isEmpty()) return emptyList()

    val sorted =
      aggregated.entries.sortedWith(
        compareByDescending<Map.Entry<String, MutableTriple>> { it.value.totalPoints }
          .thenByDescending { it.value.totalKills }
          .thenBy { it.value.playerName }
      )

    val rewards = allocatePrizeCoins(sorted.size, prizePoolCoins.coerceAtLeast(0L))

    return sorted.mapIndexed { index, entry ->
      val rank = (index + 1).toLong()
      val reward = rewards.getOrElse(index) { 0L }
      TournamentLeaderboardEntry(
        rank = rank,
        playerUid = entry.key,
        playerName = entry.value.playerName,
        totalKills = entry.value.totalKills,
        totalPoints = entry.value.totalPoints,
        rewardCoins = reward,
        payoutCompleted = paidWinnerUids.contains(entry.key),
      )
    }
  }

  fun allocatePrizeCoins(participantCount: Int, prizePoolCoins: Long): List<Long> {
    if (participantCount <= 0 || prizePoolCoins <= 0L) {
      return List(participantCount.coerceAtLeast(0)) { 0L }
    }
    return when (participantCount) {
      1 -> listOf(prizePoolCoins)
      2 -> {
        val first = (prizePoolCoins * 70L) / 100L
        val second = prizePoolCoins - first
        listOf(first, second)
      }
      else -> {
        val first = (prizePoolCoins * 50L) / 100L
        val second = (prizePoolCoins * 30L) / 100L
        val third = prizePoolCoins - first - second
        listOf(first, second, third) + List(participantCount - 3) { 0L }
      }
    }
  }

  fun createDefaultEntriesForMap(
    participantUids: List<String>,
    participantNames: Map<String, String>,
    existingEntries: List<MapPlayerScore>,
  ): List<MapPlayerScore> {
    val existingByUid = existingEntries.associateBy { it.playerUid }
    return participantUids.mapIndexed { index, uid ->
      existingByUid[uid]
        ?: MapPlayerScore(
          playerUid = uid,
          playerName = participantNames[uid] ?: uid.take(8),
          placement = (index + 1).toLong(),
          kills = 0L,
          points = calculateMapPoints((index + 1).toLong(), 0L),
        )
    }
  }

  private data class MutableTriple(
    var playerName: String,
    var totalKills: Long,
    var totalPoints: Long,
  )
}
