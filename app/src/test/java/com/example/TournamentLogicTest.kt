package com.example

import com.example.data.model.CoinTransaction
import com.example.data.model.EsportsMatchFormat
import com.example.data.model.EsportsStatus
import com.example.data.model.EsportsTournament
import com.example.data.model.FreeFireMap
import com.example.data.model.MapPlayerScore
import com.example.data.model.MatchStatus
import com.example.data.model.PayoutOutcome
import com.example.data.model.RegistrationOutcome
import com.example.data.model.RewardDistributionStatus
import com.example.data.model.Tournament
import com.example.data.model.TournamentDistributionSummary
import com.example.data.model.TournamentMapConfig
import com.example.data.model.TournamentMatch
import com.example.data.model.TournamentMode
import com.example.data.model.TournamentStatus
import com.example.data.model.TransactionDirection
import com.example.data.model.TransactionType
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.repository.TournamentDataSource
import com.example.data.repository.TournamentRepository
import com.example.domain.AutoResultScheduler
import com.example.domain.MatchResultRules
import com.example.domain.TournamentScoringEngine
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TournamentLogicTest {

  private class FakeTournamentDataSource(
    private val clockMillis: () -> Long,
    private val adminUids: Set<String> = setOf("admin_1"),
  ) : TournamentDataSource {

    val users = MutableStateFlow<Map<String, UserProfile>>(emptyMap())
    val tournaments = MutableStateFlow<List<Tournament>>(emptyList())
    val esportsTournaments = MutableStateFlow<List<EsportsTournament>>(emptyList())
    val matches = MutableStateFlow<List<TournamentMatch>>(emptyList())
    val transactions = MutableStateFlow<List<CoinTransaction>>(emptyList())
    private val processedPayoutIds = mutableSetOf<String>()

    override fun observeUserProfile(userId: String): Flow<UserProfile?> =
      users.map { it[userId] }

    override fun observeAllPlayers(): Flow<List<UserProfile>> =
      users.map { it.values.sortedByDescending { u -> u.coinBalance } }

    override fun observeTournaments(): Flow<List<Tournament>> =
      tournaments.map { list -> list.filter { it.publicListing } }

    override fun observeAdminTournaments(): Flow<List<Tournament>> = tournaments

    override fun observeMatches(): Flow<List<TournamentMatch>> = matches

    override fun observeUserTransactions(userId: String): Flow<List<CoinTransaction>> =
      transactions.map { list -> list.filter { it.userId == userId } }

    override fun observeAllTransactions(): Flow<List<CoinTransaction>> = transactions

    override suspend fun checkIsAdmin(userId: String): Boolean = adminUids.contains(userId)

    override suspend fun ensureUserProfile(
      userId: String,
      displayName: String,
      email: String,
      photoUrl: String?,
      isEmailVerified: Boolean,
    ): Result<RegistrationOutcome> {
      val existing = users.value[userId]
      if (existing != null) return Result.success(RegistrationOutcome(existing, welcomeBonusGranted = false))
      val welcomeId = "welcome_$userId"
      val grantBonus = processedPayoutIds.add(welcomeId)
      val initialCoins = if (grantBonus) TournamentRepository.WELCOME_COINS else 0L
      val profile =
        UserProfile(
          id = userId,
          userId = userId,
          displayName = displayName,
          gamerTag = "RTX_${userId.take(4)}",
          email = email,
          coinBalance = initialCoins,
          totalEarnedCoins = initialCoins,
          role = if (adminUids.contains(userId)) UserRole.ADMIN.name else UserRole.PLAYER.name,
        )
      users.value = users.value + (userId to profile)
      if (grantBonus) {
        transactions.value =
          transactions.value +
            CoinTransaction(
              id = welcomeId,
              userId = userId,
              userName = displayName,
              type = TransactionType.WELCOME_BONUS.name,
              direction = TransactionDirection.CREDIT.name,
              amount = TournamentRepository.WELCOME_COINS,
              balanceAfter = initialCoins,
              reason = "Registration Bonus",
              idempotencyKey = welcomeId,
              createdAt = Timestamp.now(),
            )
      }
      return Result.success(RegistrationOutcome(profile, welcomeBonusGranted = grantBonus))
    }

    override suspend fun seedStarterDataIfEmpty(userId: String, displayName: String): Result<Unit> =
      Result.success(Unit)

    override suspend fun updatePlayerProfile(
      userId: String,
      displayName: String,
      gamerTag: String,
    ): Result<Unit> {
      val u = users.value[userId] ?: return Result.failure(IllegalStateException("Missing user"))
      users.value = users.value + (userId to u.copy(displayName = displayName, gamerTag = gamerTag))
      return Result.success(Unit)
    }

    override suspend fun joinTournament(tournamentId: String, userId: String): Result<Unit> {
      val tour =
        tournaments.value.firstOrNull { it.id == tournamentId }
          ?: return Result.failure(IllegalStateException("Tournament not found"))
      val user =
        users.value[userId] ?: return Result.failure(IllegalStateException("User not found"))
      if (user.coinBalance < tour.entryFeeCoins) {
        return Result.failure(IllegalStateException("Insufficient coins"))
      }
      val newBal = user.coinBalance - tour.entryFeeCoins
      users.value =
        users.value +
          (userId to user.copy(coinBalance = newBal, matchesPlayed = user.matchesPlayed + 1L))
      tournaments.value =
        tournaments.value.map {
          if (it.id == tournamentId) {
            it.copy(
              registeredCount = it.registeredCount + 1L,
              participantUids = it.participantUids + userId,
              participantNames = it.participantNames + (userId to user.displayName),
            )
          } else it
        }
      val matchId = "match_${tournamentId}_$userId"
      matches.value =
        matches.value +
          TournamentMatch(
            id = matchId,
            tournamentId = tournamentId,
            tournamentTitle = tour.title,
            gameTitle = tour.gameTitle,
            roundName = "Final",
            player1Uid = userId,
            player1Name = user.displayName,
            player2Uid = "player_2",
            player2Name = "ShadowViper",
            entryFeeCoins = tour.entryFeeCoins,
            prizeCoins = tour.prizePoolCoins,
            status = MatchStatus.LIVE.name,
            autoPublishDelaySeconds = tour.autoPublishSeconds,
          )
      if (tour.entryFeeCoins > 0L) {
        transactions.value =
          transactions.value +
            CoinTransaction(
              id = "entry_${tournamentId}_$userId",
              userId = userId,
              userName = user.displayName,
              type = TransactionType.ENTRY_FEE.name,
              direction = TransactionDirection.DEBIT.name,
              amount = tour.entryFeeCoins,
              balanceAfter = newBal,
              matchId = matchId,
              tournamentId = tournamentId,
              reason = "Entry fee",
              createdAt = Timestamp.now(),
            )
      }
      return Result.success(Unit)
    }

    override suspend fun createQuickMatch(
      player1Uid: String,
      player1Name: String,
      opponentName: String,
      gameTitle: String,
      entryFeeCoins: Long,
      prizeCoins: Long,
      autoPublishDelaySeconds: Long,
    ): Result<String> = Result.success("quick_1")

    override suspend fun endMatch(
      matchId: String,
      player1Score: Long,
      player2Score: Long,
    ): Result<Unit> {
      val m =
        matches.value.firstOrNull { it.id == matchId }
          ?: return Result.failure(IllegalStateException("Match missing"))
      val (winUid, winName) =
        MatchResultRules.determineWinner(
          m.player1Uid,
          m.player1Name,
          m.player2Uid,
          m.player2Name,
          player1Score,
          player2Score,
        )
      val now = clockMillis()
      val publishAt = MatchResultRules.computeAutoPublishAtMillis(now, m.autoPublishDelaySeconds)
      matches.value =
        matches.value.map {
          if (it.id == matchId) {
            it.copy(
              status = MatchStatus.ENDED_PENDING_RESULT.name,
              player1Score = player1Score,
              player2Score = player2Score,
              winnerUid = winUid,
              winnerName = winName,
              endedAtMillis = now,
              autoPublishAtMillis = publishAt,
            )
          } else it
        }
      return Result.success(Unit)
    }

    override suspend fun publishMatchResultAndPayWinner(matchId: String): Result<PayoutOutcome> {
      val m =
        matches.value.firstOrNull { it.id == matchId }
          ?: return Result.failure(IllegalStateException("Match missing"))
      val payoutKey = "payout_$matchId"
      if (m.payoutProcessed || processedPayoutIds.contains(payoutKey)) {
        return Result.success(PayoutOutcome.AlreadyProcessed(matchId))
      }
      processedPayoutIds.add(payoutKey)
      matches.value =
        matches.value.map {
          if (it.id == matchId) {
            it.copy(
              status = MatchStatus.RESULT_PUBLISHED.name,
              payoutProcessed = true,
              payoutTransactionId = payoutKey,
              paidWinnerUid = m.winnerUid,
              paidCoins = m.prizeCoins,
            )
          } else it
        }
      val winner = users.value[m.winnerUid]
      if (winner != null) {
        val newBal = winner.coinBalance + m.prizeCoins
        users.value =
          users.value +
            (winner.userId to
              winner.copy(
                coinBalance = newBal,
                totalEarnedCoins = winner.totalEarnedCoins + m.prizeCoins,
                wins = winner.wins + 1L,
                lastPayoutMatchId = matchId,
              ))
        transactions.value =
          transactions.value +
            CoinTransaction(
              id = payoutKey,
              userId = winner.userId,
              userName = winner.displayName,
              type = TransactionType.MATCH_WIN.name,
              direction = TransactionDirection.CREDIT.name,
              amount = m.prizeCoins,
              balanceAfter = newBal,
              matchId = matchId,
              tournamentId = m.tournamentId,
              reason = "Auto-payout: ${m.tournamentTitle}",
              idempotencyKey = payoutKey,
              createdAt = Timestamp.now(),
            )
      }
      return Result.success(PayoutOutcome.Paid(m.winnerUid, m.winnerName, m.prizeCoins))
    }

    override suspend fun adminAdjustCoins(
      targetUserId: String,
      amount: Long,
      isCredit: Boolean,
      reason: String,
    ): Result<Long> {
      val target =
        users.value[targetUserId] ?: return Result.failure(IllegalStateException("User not found"))
      if (!isCredit && target.coinBalance < amount) {
        return Result.failure(IllegalStateException("Insufficient balance for deduction"))
      }
      val newBal = if (isCredit) target.coinBalance + amount else target.coinBalance - amount
      users.value = users.value + (targetUserId to target.copy(coinBalance = newBal))
      transactions.value =
        transactions.value +
          CoinTransaction(
            id = "adm_${transactions.value.size + 1}",
            userId = targetUserId,
            userName = target.displayName,
            type =
              if (isCredit) TransactionType.ADMIN_CREDIT.name
              else TransactionType.ADMIN_DEBIT.name,
            direction =
              if (isCredit) TransactionDirection.CREDIT.name
              else TransactionDirection.DEBIT.name,
            amount = amount,
            balanceAfter = newBal,
            reason = reason,
            createdAt = Timestamp.now(),
          )
      return Result.success(newBal)
    }

    override suspend fun adminVerifyMatchResult(matchId: String, note: String): Result<Unit> {
      matches.value =
        matches.value.map {
          if (it.id == matchId) it.copy(status = MatchStatus.VERIFIED.name, correctionNote = note)
          else it
        }
      return Result.success(Unit)
    }

    override suspend fun adminCorrectMatchResult(
      matchId: String,
      newPlayer1Score: Long,
      newPlayer2Score: Long,
      newWinnerUid: String,
      note: String,
    ): Result<Unit> {
      val m =
        matches.value.firstOrNull { it.id == matchId }
          ?: return Result.failure(IllegalStateException("Match missing"))
      val newWinnerName = if (newWinnerUid == m.player1Uid) m.player1Name else m.player2Name
      if (m.payoutProcessed && m.paidWinnerUid.isNotBlank() && m.paidWinnerUid != newWinnerUid) {
        users.value[m.paidWinnerUid]?.let { oldWinner ->
          val revBal = (oldWinner.coinBalance - m.paidCoins).coerceAtLeast(0L)
          users.value =
            users.value +
              (oldWinner.userId to
                oldWinner.copy(
                  coinBalance = revBal,
                  wins = (oldWinner.wins - 1L).coerceAtLeast(0L),
                ))
          transactions.value =
            transactions.value +
              CoinTransaction(
                id = "rev_${matchId}",
                userId = oldWinner.userId,
                userName = oldWinner.displayName,
                type = TransactionType.MATCH_CORRECTION_DEBIT.name,
                direction = TransactionDirection.DEBIT.name,
                amount = m.paidCoins,
                balanceAfter = revBal,
                matchId = matchId,
                reason = note,
                createdAt = Timestamp.now(),
              )
        }
        users.value[newWinnerUid]?.let { newWinner ->
          val credBal = newWinner.coinBalance + m.prizeCoins
          users.value =
            users.value +
              (newWinner.userId to
                newWinner.copy(
                  coinBalance = credBal,
                  totalEarnedCoins = newWinner.totalEarnedCoins + m.prizeCoins,
                  wins = newWinner.wins + 1L,
                ))
          transactions.value =
            transactions.value +
              CoinTransaction(
                id = "corr_${matchId}",
                userId = newWinner.userId,
                userName = newWinner.displayName,
                type = TransactionType.MATCH_CORRECTION_CREDIT.name,
                direction = TransactionDirection.CREDIT.name,
                amount = m.prizeCoins,
                balanceAfter = credBal,
                matchId = matchId,
                reason = note,
                createdAt = Timestamp.now(),
              )
        }
      }
      matches.value =
        matches.value.map {
          if (it.id == matchId) {
            it.copy(
              player1Score = newPlayer1Score,
              player2Score = newPlayer2Score,
              winnerUid = newWinnerUid,
              winnerName = newWinnerName,
              paidWinnerUid = newWinnerUid,
              paidCoins = m.prizeCoins,
              status = MatchStatus.VERIFIED.name,
              correctionNote = note,
            )
          } else it
        }
      return Result.success(Unit)
    }

    override suspend fun adminCreateTournament(
      title: String,
      gameTitle: String,
      mode: String,
      selectedMaps: List<String>,
      mapConfigs: List<TournamentMapConfig>,
      entryFeeCoins: Long,
      prizePoolCoins: Long,
      maxPlayers: Long,
      autoPublishSeconds: Long,
      publishImmediately: Boolean,
    ): Result<String> {
      val tourId = "tour_${tournaments.value.size + 1}"
      val safeMode = TournamentMode.fromRaw(mode).label
      val ordered =
        TournamentScoringEngine.buildOrderedMapConfigs(
          selectedMaps.ifEmpty { listOf(FreeFireMap.BERMUDA.displayName) },
          mapConfigs,
        )
      tournaments.value =
        tournaments.value +
          Tournament(
            id = tourId,
            title = title,
            gameTitle = gameTitle,
            format = safeMode,
            mode = safeMode,
            selectedMaps = ordered.map { it.mapName },
            mapConfigs = ordered,
            entryFeeCoins = entryFeeCoins,
            prizePoolCoins = prizePoolCoins,
            maxPlayers = maxPlayers,
            autoPublishSeconds = autoPublishSeconds,
            publicListing = publishImmediately,
          )
      return Result.success(tourId)
    }

    override suspend fun adminUpdateTournamentDetails(
      tournamentId: String,
      title: String,
      gameTitle: String,
      mode: String,
      selectedMaps: List<String>,
      mapConfigs: List<TournamentMapConfig>,
      entryFeeCoins: Long,
      prizePoolCoins: Long,
      maxPlayers: Long,
      autoPublishSeconds: Long,
    ): Result<Unit> {
      val safeMode = TournamentMode.fromRaw(mode).label
      val ordered =
        TournamentScoringEngine.buildOrderedMapConfigs(
          selectedMaps.ifEmpty { listOf(FreeFireMap.BERMUDA.displayName) },
          mapConfigs,
        )
      tournaments.value =
        tournaments.value.map { t ->
          if (t.id == tournamentId) {
            t.copy(
              title = title,
              gameTitle = gameTitle,
              format = safeMode,
              mode = safeMode,
              selectedMaps = ordered.map { it.mapName },
              mapConfigs = ordered,
              entryFeeCoins = entryFeeCoins,
              prizePoolCoins = prizePoolCoins,
              maxPlayers = maxPlayers,
              autoPublishSeconds = autoPublishSeconds,
            )
          } else t
        }
      return Result.success(Unit)
    }

    override suspend fun adminSetTournamentPublished(
      tournamentId: String,
      published: Boolean,
    ): Result<Unit> {
      tournaments.value =
        tournaments.value.map { t ->
          if (t.id == tournamentId) t.copy(publicListing = published) else t
        }
      return Result.success(Unit)
    }

    override suspend fun adminDeleteTournament(tournamentId: String): Result<Unit> {
      tournaments.value = tournaments.value.filterNot { it.id == tournamentId }
      return Result.success(Unit)
    }

    override suspend fun adminUpdateTournamentMapsAndRooms(
      tournamentId: String,
      mapConfigs: List<TournamentMapConfig>,
    ): Result<Unit> {
      val ordered =
        TournamentScoringEngine.buildOrderedMapConfigs(
          selectedMaps = mapConfigs.map { it.mapName },
          existingConfigs = mapConfigs,
        )
      tournaments.value =
        tournaments.value.map { t ->
          if (t.id == tournamentId) {
            t.copy(selectedMaps = ordered.map { it.mapName }, mapConfigs = ordered)
          } else t
        }
      return Result.success(Unit)
    }

    override suspend fun adminSaveMapResults(
      tournamentId: String,
      mapIndex: Int,
      entries: List<MapPlayerScore>,
    ): Result<Unit> {
      val tour =
        tournaments.value.firstOrNull { it.id == tournamentId }
          ?: return Result.failure(IllegalStateException("Tournament not found"))
      val normalized =
        entries.map { e ->
          e.copy(points = TournamentScoringEngine.calculateMapPoints(e.placement, e.kills))
        }
      val updatedMaps =
        tour.mapConfigs.sortedBy { it.orderIndex }.mapIndexed { idx, cfg ->
          if (idx == mapIndex) cfg.copy(resultsEntered = true, entries = normalized) else cfg
        }
      val board =
        TournamentScoringEngine.calculateCombinedLeaderboard(
          mapConfigs = updatedMaps,
          prizePoolCoins = tour.prizePoolCoins,
          paidWinnerUids = tour.paidWinnerUids.toSet(),
        )
      tournaments.value =
        tournaments.value.map { t ->
          if (t.id == tournamentId) {
            t.copy(
              status = TournamentStatus.LIVE.name,
              mapConfigs = updatedMaps,
              leaderboard = board,
            )
          } else t
        }
      return Result.success(Unit)
    }

    override suspend fun adminPublishFinalResultsAndDistributeRewards(
      tournamentId: String,
    ): Result<TournamentDistributionSummary> {
      val tour =
        tournaments.value.firstOrNull { it.id == tournamentId }
          ?: return Result.failure(IllegalStateException("Tournament not found"))
      val board =
        tour.leaderboard.ifEmpty {
          TournamentScoringEngine.calculateCombinedLeaderboard(
            mapConfigs = tour.mapConfigs,
            prizePoolCoins = tour.prizePoolCoins,
            paidWinnerUids = tour.paidWinnerUids.toSet(),
          )
        }
      var newlyPaid = 0
      val paidSet = tour.paidWinnerUids.toMutableSet()

      board.filter { it.rewardCoins > 0L && !it.playerUid.startsWith("bot_") }.forEach { winner ->
        val txKey = "tour_payout_${tournamentId}_${winner.playerUid}"
        if (!processedPayoutIds.contains(txKey)) {
          val u = users.value[winner.playerUid]
          if (u != null) {
            processedPayoutIds.add(txKey)
            paidSet.add(winner.playerUid)
            val newBal = u.coinBalance + winner.rewardCoins
            users.value =
              users.value +
                (u.userId to
                  u.copy(
                    coinBalance = newBal,
                    totalEarnedCoins = u.totalEarnedCoins + winner.rewardCoins,
                    wins = if (winner.rank == 1L) u.wins + 1L else u.wins,
                  ))
            transactions.value =
              transactions.value +
                CoinTransaction(
                  id = txKey,
                  userId = u.userId,
                  userName = u.displayName,
                  type = TransactionType.TOURNAMENT_WIN.name,
                  direction = TransactionDirection.CREDIT.name,
                  amount = winner.rewardCoins,
                  balanceAfter = newBal,
                  tournamentId = tournamentId,
                  reason = "Tournament Rank #${winner.rank} Reward: ${tour.title}",
                  idempotencyKey = txKey,
                  createdAt = Timestamp.now(),
                )
            newlyPaid++
          }
        }
      }

      val updatedBoard = board.map { it.copy(payoutCompleted = paidSet.contains(it.playerUid)) }
      tournaments.value =
        tournaments.value.map { t ->
          if (t.id == tournamentId) {
            t.copy(
              status = TournamentStatus.COMPLETED.name,
              resultsPublished = true,
              resultsPublishedAtMillis = clockMillis(),
              rewardDistributionStatus = RewardDistributionStatus.VERIFIED_COMPLETED.name,
              paidWinnerUids = paidSet.toList(),
              leaderboard = updatedBoard,
            )
          } else t
        }

      return Result.success(
        TournamentDistributionSummary(
          tournamentId = tournamentId,
          tournamentTitle = tour.title,
          totalCoinsDistributed = updatedBoard.filter { it.payoutCompleted }.sumOf { it.rewardCoins },
          newlyPaidCount = newlyPaid,
          verifiedCompleted = true,
          winners = updatedBoard.filter { it.rewardCoins > 0L },
        )
      )
    }

    override fun observeEsportsTournaments(): Flow<List<EsportsTournament>> = esportsTournaments

    override suspend fun adminCreateEsportsTournament(
      tournamentName: String,
      team1Name: String,
      team2Name: String,
      team1Logo: String,
      team2Logo: String,
      matchFormat: String,
      selectedMap: String,
      matchDate: String,
      matchTime: String,
      entryDetails: String,
      prizePool: String,
      status: String,
    ): Result<String> {
      val id = "esp_${esportsTournaments.value.size + 1}"
      esportsTournaments.value =
        esportsTournaments.value +
          EsportsTournament(
            id = id,
            tournamentName = tournamentName,
            team1Name = team1Name,
            team2Name = team2Name,
            team1Logo = team1Logo,
            team2Logo = team2Logo,
            matchFormat = EsportsMatchFormat.fromRaw(matchFormat).name,
            selectedMap = selectedMap,
            matchDate = matchDate,
            matchTime = matchTime,
            entryDetails = entryDetails,
            prizePool = prizePool,
            status = EsportsStatus.fromRaw(status).name,
          )
      return Result.success(id)
    }

    override suspend fun adminUpdateEsportsTournament(
      esportsId: String,
      tournamentName: String,
      team1Name: String,
      team2Name: String,
      team1Logo: String,
      team2Logo: String,
      matchFormat: String,
      selectedMap: String,
      matchDate: String,
      matchTime: String,
      entryDetails: String,
      prizePool: String,
      status: String,
    ): Result<Unit> {
      esportsTournaments.value =
        esportsTournaments.value.map {
          if (it.id == esportsId) {
            it.copy(
              tournamentName = tournamentName,
              team1Name = team1Name,
              team2Name = team2Name,
              team1Logo = team1Logo,
              team2Logo = team2Logo,
              matchFormat = EsportsMatchFormat.fromRaw(matchFormat).name,
              selectedMap = selectedMap,
              matchDate = matchDate,
              matchTime = matchTime,
              entryDetails = entryDetails,
              prizePool = prizePool,
              status = EsportsStatus.fromRaw(status).name,
            )
          } else it
        }
      return Result.success(Unit)
    }

    override suspend fun adminUpdateEsportsStatus(esportsId: String, status: String): Result<Unit> {
      esportsTournaments.value =
        esportsTournaments.value.map {
          if (it.id == esportsId) it.copy(status = EsportsStatus.fromRaw(status).name) else it
        }
      return Result.success(Unit)
    }

    override suspend fun adminPublishEsportsResults(
      esportsId: String,
      team1Score: Long,
      team2Score: Long,
      winnerTeamName: String,
      publishFinal: Boolean,
    ): Result<Unit> {
      esportsTournaments.value =
        esportsTournaments.value.map {
          if (it.id == esportsId) {
            it.copy(
              team1Score = team1Score,
              team2Score = team2Score,
              winnerTeamName = winnerTeamName,
              resultsPublished = publishFinal,
              status = if (publishFinal) EsportsStatus.COMPLETED.name else it.status,
            )
          } else it
        }
      return Result.success(Unit)
    }

    override suspend fun adminDeleteEsportsTournament(esportsId: String): Result<Unit> {
      esportsTournaments.value = esportsTournaments.value.filterNot { it.id == esportsId }
      return Result.success(Unit)
    }

    fun markWinnerAlreadyPaidForRetryTest(tournamentId: String, userId: String, amount: Long) {
      val txKey = "tour_payout_${tournamentId}_${userId}"
      processedPayoutIds.add(txKey)
      val u = users.value[userId] ?: return
      val newBal = u.coinBalance + amount
      users.value = users.value + (userId to u.copy(coinBalance = newBal))
      transactions.value =
        transactions.value +
          CoinTransaction(
            id = txKey,
            userId = userId,
            userName = u.displayName,
            type = TransactionType.TOURNAMENT_WIN.name,
            direction = TransactionDirection.CREDIT.name,
            amount = amount,
            balanceAfter = newBal,
            tournamentId = tournamentId,
            reason = "Partial payout before retry",
            idempotencyKey = txKey,
            createdAt = Timestamp.now(),
          )
    }
  }

  @Test
  fun autoPublishAlwaysClampedWithinOneMinute() {
    assertEquals(60L, MatchResultRules.clampAutoPublishSeconds(120L))
    assertEquals(5L, MatchResultRules.clampAutoPublishSeconds(1L))
    assertEquals(45L, MatchResultRules.clampAutoPublishSeconds(45L))

    val endedAt = 100_000L
    val overdueMatch =
      TournamentMatch(
        id = "m_failsafe",
        status = MatchStatus.ENDED_PENDING_RESULT.name,
        endedAtMillis = endedAt,
        autoPublishAtMillis = endedAt + 120_000L,
        autoPublishDelaySeconds = 60L,
      )
    assertFalse(MatchResultRules.isReadyToAutoPublish(overdueMatch, endedAt + 59_000L))
    assertTrue(MatchResultRules.isReadyToAutoPublish(overdueMatch, endedAt + 60_000L))
  }

  @Test
  fun completeTournamentToAutoPublishToCoinPayout_preventsDuplicates() = runTest {
    var fakeTime = 1_000_000L
    val repo = FakeTournamentDataSource(clockMillis = { fakeTime })
    repo.ensureUserProfile("player_1", "Alice", "alice@test.gg", null, true)
    repo.ensureUserProfile("player_2", "ShadowViper", "viper@test.gg", null, true)
    val tourId =
      repo
        .adminCreateTournament(
          title = "RTX Cyber Cup",
          gameTitle = "Free Fire MAX",
          mode = TournamentMode.SOLO.label,
          selectedMaps = listOf("Bermuda"),
          mapConfigs = listOf(TournamentMapConfig("Bermuda", 0L)),
          entryFeeCoins = 20L,
          prizePoolCoins = 300L,
          maxPlayers = 16L,
          autoPublishSeconds = 15L,
          publishImmediately = true,
        )
        .getOrThrow()

    // 1. Join tournament with 25 welcome coins (25 -> 5 coins)
    assertTrue(repo.joinTournament(tourId, "player_1").isSuccess)
    assertEquals(5L, repo.users.value["player_1"]?.coinBalance)
    val matchId = repo.matches.value.first().id

    // 2. End match (LIVE -> ENDED_PENDING_RESULT with 15s auto-publish <= 60s)
    assertTrue(repo.endMatch(matchId, 16L, 9L).isSuccess)
    val endedMatch = repo.matches.value.first()
    assertEquals(MatchStatus.ENDED_PENDING_RESULT.name, endedMatch.status)
    assertTrue(endedMatch.autoPublishAtMillis - endedMatch.endedAtMillis <= 60_000L)

    // 3. Before 15s elapses, scheduler must NOT publish early
    val scheduler =
      AutoResultScheduler(
        publishAction = { id -> repo.publishMatchResultAndPayWinner(id) },
        clockMillis = { fakeTime },
      )
    fakeTime += 10_000L
    assertEquals(0, scheduler.processDueMatches(repo.matches.value).size)
    assertEquals(5L, repo.users.value["player_1"]?.coinBalance)

    // 4. At 15s (within 1 minute), scheduler automatically publishes & transfers 300 coins!
    fakeTime += 5_000L
    val firstRun = scheduler.processDueMatches(repo.matches.value)
    assertEquals(1, firstRun.size)
    assertTrue(firstRun.first().getOrNull() is PayoutOutcome.Paid)
    assertEquals(305L, repo.users.value["player_1"]?.coinBalance)
    assertEquals(MatchStatus.RESULT_PUBLISHED.name, repo.matches.value.first().status)

    // 5. Duplicate protection: calling scheduler or publishMatchResultAndPayWinner again MUST NOT double-pay!
    val secondSchedulerRun = scheduler.processDueMatches(repo.matches.value)
    assertEquals(0, secondSchedulerRun.size)
    val directDuplicate = repo.publishMatchResultAndPayWinner(matchId).getOrThrow()
    assertTrue(directDuplicate is PayoutOutcome.AlreadyProcessed)
    assertEquals(305L, repo.users.value["player_1"]?.coinBalance)
  }

  @Test
  fun adminCoinManagementAndResultCorrection_updatesBalancesAndLedger() = runTest {
    var fakeTime = 2_000_000L
    val repo = FakeTournamentDataSource(clockMillis = { fakeTime })
    repo.ensureUserProfile("player_1", "Alice", "alice@test.gg", null, true)
    repo.ensureUserProfile("player_2", "Bob", "bob@test.gg", null, true)
    val tourId =
      repo
        .adminCreateTournament(
          title = "RTX Clash Cup",
          gameTitle = "Free Fire MAX",
          mode = TournamentMode.CLASH_SQUAD.label,
          selectedMaps = listOf("Bermuda"),
          mapConfigs = listOf(TournamentMapConfig("Bermuda", 0L)),
          entryFeeCoins = 50L,
          prizePoolCoins = 300L,
          maxPlayers = 16L,
          autoPublishSeconds = 15L,
          publishImmediately = true,
        )
        .getOrThrow()

    // Admin adds 250 coins to Alice (25 -> 275)
    assertEquals(275L, repo.adminAdjustCoins("player_1", 250L, true, "Bonus").getOrThrow())
    // Admin deducts 150 coins from Alice (275 -> 125)
    assertEquals(125L, repo.adminAdjustCoins("player_1", 150L, false, "Fee").getOrThrow())
    // Over-deduction fails safely without negative balance
    assertTrue(repo.adminAdjustCoins("player_1", 9999L, false, "Too much").isFailure)
    assertEquals(125L, repo.users.value["player_1"]?.coinBalance)

    // Match ends with Alice winning +300 (125 - 50 = 75 -> +300 = 375)
    repo.joinTournament(tourId, "player_1")
    val matchId = repo.matches.value.first().id
    repo.endMatch(matchId, 15L, 12L)
    repo.publishMatchResultAndPayWinner(matchId)
    assertEquals(375L, repo.users.value["player_1"]?.coinBalance)

    // Admin verifies without duplicating payout
    assertTrue(repo.adminVerifyMatchResult(matchId, "Checked").isSuccess)
    assertEquals(375L, repo.users.value["player_1"]?.coinBalance)

    // Admin corrects result: Bob actually won! Reverses 300 from Alice (375 -> 75) & credits Bob (25 -> 325)
    assertTrue(
      repo.adminCorrectMatchResult(matchId, 12L, 16L, "player_2", "Scoreboard review").isSuccess
    )
    assertEquals(75L, repo.users.value["player_1"]?.coinBalance)
    assertEquals(325L, repo.users.value["player_2"]?.coinBalance)
    assertEquals(MatchStatus.VERIFIED.name, repo.matches.value.first().status)
    assertTrue(
      repo.transactions.value.any { it.type == TransactionType.MATCH_CORRECTION_DEBIT.name }
    )
    assertTrue(
      repo.transactions.value.any { it.type == TransactionType.MATCH_CORRECTION_CREDIT.name }
    )
  }

  @Test
  fun freeFireMaxMapsAndModesAreSeparate_andMultiMapLeaderboardDistributesAtomicRewards() = runTest {
    var fakeTime = 3_000_000L
    val repo = FakeTournamentDataSource(clockMillis = { fakeTime })
    repo.ensureUserProfile("p1", "Blaze", "blaze@test.gg", null, true)
    repo.ensureUserProfile("p2", "Nova", "nova@test.gg", null, true)
    repo.ensureUserProfile("p3", "Vortex", "vortex@test.gg", null, true)

    // Verify all 5 Free Fire MAX maps and 5 Tournament Modes exist cleanly
    assertEquals(
      listOf("Solara", "Bermuda", "NexTerra", "Purgatory", "Kalahari"),
      FreeFireMap.ALL_NAMES,
    )
    assertEquals(
      listOf("Solo", "Clash Squad", "1v1 Lone Wolf", "Duo", "Squad"),
      TournamentMode.ALL_LABELS,
    )

    // Create Squad tournament with custom map order & separate per-map rooms (capped at 5 maps)
    val customConfigs =
      listOf(
        TournamentMapConfig("Solara", 0L, roomId = "ROOM-S1", roomPassword = "111"),
        TournamentMapConfig("Purgatory", 1L, roomId = "ROOM-P2", roomPassword = "222"),
        TournamentMapConfig("Kalahari", 2L, roomId = "ROOM-K3", roomPassword = "333"),
      )
    val tourId =
      repo
        .adminCreateTournament(
          title = "RTX Free Fire MAX Grand Prix",
          gameTitle = "Free Fire MAX",
          mode = TournamentMode.SQUAD.label,
          selectedMaps = listOf("Solara", "Purgatory", "Kalahari"),
          mapConfigs = customConfigs,
          entryFeeCoins = 0L,
          prizePoolCoins = 1000L,
          maxPlayers = 16L,
          autoPublishSeconds = 15L,
          publishImmediately = true,
        )
        .getOrThrow()

    val created = repo.tournaments.value.first { it.id == tourId }
    assertEquals("Squad", created.mode)
    assertEquals(listOf("Solara", "Purgatory", "Kalahari"), created.selectedMaps)
    assertEquals("ROOM-P2", created.mapConfigs[1].roomId)

    // Enter Map 1 (Solara): Blaze #1 (8 kills -> 20 pts), Nova #2 (5 kills -> 14 pts), Vortex #3 (2 kills -> 10 pts)
    assertTrue(
      repo
        .adminSaveMapResults(
          tourId,
          0,
          listOf(
            MapPlayerScore("p1", "Blaze", placement = 1L, kills = 8L),
            MapPlayerScore("p2", "Nova", placement = 2L, kills = 5L),
            MapPlayerScore("p3", "Vortex", placement = 3L, kills = 2L),
          ),
        )
        .isSuccess
    )
    // Enter Map 2 (Purgatory): Nova #1 (10 kills -> 22 pts), Blaze #4 (2 kills -> 9 pts), Vortex #2 (6 kills -> 15 pts)
    assertTrue(
      repo
        .adminSaveMapResults(
          tourId,
          1,
          listOf(
            MapPlayerScore("p2", "Nova", placement = 1L, kills = 10L),
            MapPlayerScore("p3", "Vortex", placement = 2L, kills = 6L),
            MapPlayerScore("p1", "Blaze", placement = 4L, kills = 2L),
          ),
        )
        .isSuccess
    )

    // Combined totals: Nova = 14+22 = 36 pts, Blaze = 20+9 = 29 pts, Vortex = 10+15 = 25 pts
    val midTour = repo.tournaments.value.first { it.id == tourId }
    assertEquals("p2", midTour.leaderboard[0].playerUid)
    assertEquals(36L, midTour.leaderboard[0].totalPoints)
    assertEquals(500L, midTour.leaderboard[0].rewardCoins) // 50% of 1000
    assertEquals("p1", midTour.leaderboard[1].playerUid)
    assertEquals(300L, midTour.leaderboard[1].rewardCoins) // 30% of 1000
    assertEquals("p3", midTour.leaderboard[2].playerUid)
    assertEquals(200L, midTour.leaderboard[2].rewardCoins) // 20% of 1000

    // Simulate partial payout of Rank #1 (Nova) before retry, then publish & verify remaining winners safely
    repo.markWinnerAlreadyPaidForRetryTest(tourId, "p2", 500L)
    val summary = repo.adminPublishFinalResultsAndDistributeRewards(tourId).getOrThrow()
    assertTrue(summary.verifiedCompleted)
    assertEquals(2, summary.newlyPaidCount) // Only p1 and p3 paid now; p2 was NOT double-paid!
    assertEquals(525L, repo.users.value["p2"]?.coinBalance) // 25 + 500 (no duplicate!)
    assertEquals(325L, repo.users.value["p1"]?.coinBalance) // 25 + 300
    assertEquals(225L, repo.users.value["p3"]?.coinBalance) // 25 + 200

    // Re-running publish/retry again transfers 0 new coins
    val secondSummary = repo.adminPublishFinalResultsAndDistributeRewards(tourId).getOrThrow()
    assertEquals(0, secondSummary.newlyPaidCount)
    assertEquals(525L, repo.users.value["p2"]?.coinBalance)
  }

  @Test
  fun registrationWelcomeBonus_gives25CoinsOnceOnlyAndLogsRegistrationBonus() = runTest {
    val repo = FakeTournamentDataSource(clockMillis = { 5_000_000L })

    val first = repo.ensureUserProfile("new_player", "Phoenix", "phoenix@test.gg", null, true).getOrThrow()
    assertTrue(first.welcomeBonusGranted)
    assertEquals(25L, first.profile.coinBalance)
    val txList = repo.transactions.value.filter { it.userId == "new_player" }
    assertEquals(1, txList.size)
    assertEquals("Registration Bonus", txList.first().reason)
    assertEquals(25L, txList.first().amount)
    assertEquals(TransactionType.WELCOME_BONUS.name, txList.first().type)

    // Repeated login / ensureUserProfile must NOT grant another 25 coins
    val second = repo.ensureUserProfile("new_player", "Phoenix", "phoenix@test.gg", null, true).getOrThrow()
    assertFalse(second.welcomeBonusGranted)
    assertEquals(25L, second.profile.coinBalance)

    // Even if user profile is removed and re-created with same UID, Registration Bonus is strictly once
    repo.users.value = repo.users.value - "new_player"
    val reRegister = repo.ensureUserProfile("new_player", "Phoenix", "phoenix@test.gg", null, true).getOrThrow()
    assertFalse(reRegister.welcomeBonusGranted)
    assertEquals(0L, reRegister.profile.coinBalance)
    assertEquals(1, repo.transactions.value.count { it.userId == "new_player" && it.reason == "Registration Bonus" })
  }

  @Test
  fun emptyTournamentsByDefault_adminLifecycleEditPublishUnpublishDelete() = runTest {
    val repo = FakeTournamentDataSource(clockMillis = { 6_000_000L })
    repo.seedStarterDataIfEmpty("player_1", "Alice")

    // Default database has ZERO tournaments
    assertEquals(0, repo.observeTournaments().first().size)
    assertEquals(0, repo.observeAdminTournaments().first().size)

    // Admin creates unpublished draft -> hidden from players, visible to Admin
    val draftId =
      repo
        .adminCreateTournament(
          title = "Hidden Draft Cup",
          gameTitle = "Free Fire MAX",
          mode = TournamentMode.SOLO.label,
          selectedMaps = listOf("Solara"),
          mapConfigs = listOf(TournamentMapConfig("Solara", 0L)),
          entryFeeCoins = 10L,
          prizePoolCoins = 200L,
          maxPlayers = 16L,
          autoPublishSeconds = 15L,
          publishImmediately = false,
        )
        .getOrThrow()
    assertEquals(0, repo.observeTournaments().first().size)
    assertEquals(1, repo.observeAdminTournaments().first().size)

    // Admin edits details & publishes -> appears in player Upcoming Tournaments
    assertTrue(
      repo
        .adminUpdateTournamentDetails(
          tournamentId = draftId,
          title = "Official Solara Championship",
          gameTitle = "Free Fire MAX",
          mode = TournamentMode.SQUAD.label,
          selectedMaps = listOf("Solara", "Bermuda"),
          mapConfigs = TournamentScoringEngine.buildOrderedMapConfigs(listOf("Solara", "Bermuda")),
          entryFeeCoins = 20L,
          prizePoolCoins = 500L,
          maxPlayers = 32L,
          autoPublishSeconds = 30L,
        )
        .isSuccess
    )
    assertTrue(repo.adminSetTournamentPublished(draftId, true).isSuccess)
    val playerVisible = repo.observeTournaments().first()
    assertEquals(1, playerVisible.size)
    assertEquals("Official Solara Championship", playerVisible.first().title)
    assertEquals(500L, playerVisible.first().prizePoolCoins)

    // Admin unpublishes -> removed from player view immediately
    assertTrue(repo.adminSetTournamentPublished(draftId, false).isSuccess)
    assertEquals(0, repo.observeTournaments().first().size)
    assertEquals(1, repo.observeAdminTournaments().first().size)

    // Admin publishes then deletes -> removed completely from both player and admin views
    assertTrue(repo.adminSetTournamentPublished(draftId, true).isSuccess)
    assertEquals(1, repo.observeTournaments().first().size)
    assertTrue(repo.adminDeleteTournament(draftId).isSuccess)
    assertEquals(0, repo.observeTournaments().first().size)
    assertEquals(0, repo.observeAdminTournaments().first().size)
  }

  @Test
  fun esportsSectionIsCompletelySeparate_defaultsEmpty_andAdminCanCreateEditScoreAndPublish() = runTest {
    val repo = FakeTournamentDataSource(clockMillis = { 7_000_000L })

    // Default Esports section is strictly empty
    assertEquals(0, repo.observeEsportsTournaments().first().size)

    // Admin creates a standard Solo tournament — must NOT appear in Esports section
    repo.adminCreateTournament(
      title = "Normal Solo Cup",
      gameTitle = "Free Fire MAX",
      mode = TournamentMode.SOLO.label,
      selectedMaps = listOf("Bermuda"),
      mapConfigs = listOf(TournamentMapConfig("Bermuda", 0L)),
      entryFeeCoins = 10L,
      prizePoolCoins = 100L,
      maxPlayers = 16L,
      autoPublishSeconds = 15L,
      publishImmediately = true,
    )
    assertEquals(1, repo.observeTournaments().first().size)
    assertEquals(0, repo.observeEsportsTournaments().first().size)

    // Admin creates an Esports tournament with all 11 fields
    val espId =
      repo
        .adminCreateEsportsTournament(
          tournamentName = "RTX Pro Championship",
          team1Name = "Team Phoenix",
          team2Name = "Cyber Wolves",
          team1Logo = "crest:phoenix",
          team2Logo = "crest:wolf",
          matchFormat = "BO3",
          selectedMap = "Solara",
          matchDate = "15 Dec 2026",
          matchTime = "8:30 PM IST",
          entryDetails = "Invite Only • Verified Roster",
          prizePool = "10,000 Coins",
          status = "Upcoming",
        )
        .getOrThrow()

    // Esports shows 1 match and remains completely separate from normal tournaments
    val created = repo.observeEsportsTournaments().first().single()
    assertEquals("RTX Pro Championship", created.tournamentName)
    assertEquals("Team Phoenix", created.team1Name)
    assertEquals("Cyber Wolves", created.team2Name)
    assertEquals("crest:phoenix", created.team1Logo)
    assertEquals("crest:wolf", created.team2Logo)
    assertEquals(EsportsMatchFormat.BO3, created.parsedFormat())
    assertEquals("Solara", created.selectedMap)
    assertEquals("15 Dec 2026", created.matchDate)
    assertEquals("8:30 PM IST", created.matchTime)
    assertEquals("Invite Only • Verified Roster", created.entryDetails)
    assertEquals("10,000 Coins", created.prizePool)
    assertEquals(EsportsStatus.UPCOMING, created.parsedStatus())

    // Admin changes team names, logos, map, format, timings & sets LIVE
    assertTrue(
      repo
        .adminUpdateEsportsTournament(
          esportsId = espId,
          tournamentName = "RTX Grand Finals",
          team1Name = "Team Nova",
          team2Name = "Volt Strikers",
          team1Logo = "crest:nova",
          team2Logo = "crest:bolt",
          matchFormat = "BO5",
          selectedMap = "Kalahari",
          matchDate = "16 Dec 2026",
          matchTime = "9:00 PM IST",
          entryDetails = "Pro Finals Qualifier",
          prizePool = "25,000 Coins",
          status = "Live",
        )
        .isSuccess
    )
    val edited = repo.observeEsportsTournaments().first().single()
    assertEquals("Team Nova", edited.team1Name)
    assertEquals("crest:bolt", edited.team2Logo)
    assertEquals(EsportsMatchFormat.BO5, edited.parsedFormat())
    assertEquals(EsportsStatus.LIVE, edited.parsedStatus())

    // Admin enters final scores, declares winner, and publishes results
    assertTrue(
      repo
        .adminPublishEsportsResults(
          esportsId = espId,
          team1Score = 3L,
          team2Score = 1L,
          winnerTeamName = "Team Nova",
          publishFinal = true,
        )
        .isSuccess
    )
    val finished = repo.observeEsportsTournaments().first().single()
    assertTrue(finished.resultsPublished)
    assertEquals(EsportsStatus.COMPLETED, finished.parsedStatus())
    assertEquals(3L, finished.team1Score)
    assertEquals(1L, finished.team2Score)
    assertEquals("Team Nova", finished.winnerTeamName)

    // Admin deletes esports match
    assertTrue(repo.adminDeleteEsportsTournament(espId).isSuccess)
    assertEquals(0, repo.observeEsportsTournaments().first().size)
    assertEquals(1, repo.observeTournaments().first().size)
  }
}
