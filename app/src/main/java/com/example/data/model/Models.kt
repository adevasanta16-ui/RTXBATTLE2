package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class FreeFireMap(val displayName: String) {
  SOLARA("Solara"),
  BERMUDA("Bermuda"),
  NEXTERRA("NexTerra"),
  PURGATORY("Purgatory"),
  KALAHARI("Kalahari");

  companion object {
    val ALL_NAMES: List<String> = entries.map { it.displayName }

    fun fromRaw(raw: String?): FreeFireMap? =
      entries.firstOrNull { it.displayName.equals(raw?.trim(), ignoreCase = true) }
  }
}

enum class TournamentMode(val label: String) {
  SOLO("Solo"),
  CLASH_SQUAD("Clash Squad"),
  LONE_WOLF_1V1("1v1 Lone Wolf"),
  DUO("Duo"),
  SQUAD("Squad");

  companion object {
    val ALL_LABELS: List<String> = entries.map { it.label }

    fun fromRaw(raw: String?): TournamentMode =
      entries.firstOrNull { it.label.equals(raw?.trim(), ignoreCase = true) } ?: SOLO
  }
}

enum class RewardDistributionStatus {
  NOT_STARTED,
  IN_PROGRESS,
  VERIFIED_COMPLETED;

  companion object {
    fun fromRaw(raw: String?): RewardDistributionStatus =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NOT_STARTED
  }
}

enum class UserRole {
  PLAYER,
  ADMIN;

  companion object {
    fun fromRaw(raw: String?): UserRole =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PLAYER
  }
}

enum class TournamentStatus {
  OPEN,
  LIVE,
  COMPLETED;

  companion object {
    fun fromRaw(raw: String?): TournamentStatus =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OPEN
  }
}

enum class EsportsMatchFormat(val label: String) {
  BO1("BO1"),
  BO3("BO3"),
  BO5("BO5");

  companion object {
    val ALL_LABELS: List<String> = entries.map { it.label }

    fun fromRaw(raw: String?): EsportsMatchFormat =
      entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: BO1
  }
}

enum class EsportsStatus(val label: String) {
  UPCOMING("Upcoming"),
  LIVE("Live"),
  COMPLETED("Completed");

  companion object {
    val ALL: List<EsportsStatus> = entries.toList()

    fun fromRaw(raw: String?): EsportsStatus =
      entries.firstOrNull {
        it.name.equals(raw?.trim(), ignoreCase = true) ||
          it.label.equals(raw?.trim(), ignoreCase = true)
      } ?: UPCOMING
  }
}

enum class MatchStatus {
  SCHEDULED,
  LIVE,
  ENDED_PENDING_RESULT,
  RESULT_PUBLISHED,
  VERIFIED;

  companion object {
    fun fromRaw(raw: String?): MatchStatus =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SCHEDULED
  }
}

enum class TransactionType {
  WELCOME_BONUS,
  MATCH_WIN,
  TOURNAMENT_WIN,
  ENTRY_FEE,
  ADMIN_CREDIT,
  ADMIN_DEBIT,
  MATCH_CORRECTION_CREDIT,
  MATCH_CORRECTION_DEBIT;

  companion object {
    fun fromRaw(raw: String?): TransactionType =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ADMIN_CREDIT
  }
}

enum class TransactionDirection {
  CREDIT,
  DEBIT;

  companion object {
    fun fromRaw(raw: String?): TransactionDirection =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CREDIT
  }
}

@Keep
@IgnoreExtraProperties
data class MapPlayerScore(
  val playerUid: String = "",
  val playerName: String = "",
  val placement: Long = 1L,
  val kills: Long = 0L,
  val points: Long = 0L,
)

@Keep
@IgnoreExtraProperties
data class TournamentMapConfig(
  val mapName: String = "",
  val orderIndex: Long = 0L,
  val roomId: String = "",
  val roomPassword: String = "",
  val resultsEntered: Boolean = false,
  val entries: List<MapPlayerScore> = emptyList(),
)

@Keep
@IgnoreExtraProperties
data class TournamentLeaderboardEntry(
  val rank: Long = 1L,
  val playerUid: String = "",
  val playerName: String = "",
  val totalKills: Long = 0L,
  val totalPoints: Long = 0L,
  val rewardCoins: Long = 0L,
  val payoutCompleted: Boolean = false,
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val gamerTag: String = "",
  val email: String = "",
  val photoUrl: String? = null,
  val coinBalance: Long = 0L,
  val totalEarnedCoins: Long = 0L,
  val wins: Long = 0L,
  val losses: Long = 0L,
  val matchesPlayed: Long = 0L,
  val role: String = UserRole.PLAYER.name,
  val lastPayoutMatchId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun parsedRole(): UserRole = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Tournament(
  @DocumentId val id: String = "",
  val publicListing: Boolean = true,
  val title: String = "",
  val gameTitle: String = "",
  val format: String = TournamentMode.SOLO.label,
  val mode: String = TournamentMode.SOLO.label,
  val selectedMaps: List<String> = emptyList(),
  val mapConfigs: List<TournamentMapConfig> = emptyList(),
  val leaderboard: List<TournamentLeaderboardEntry> = emptyList(),
  val participantNames: Map<String, String> = emptyMap(),
  val resultsPublished: Boolean = false,
  val resultsPublishedAtMillis: Long = 0L,
  val rewardDistributionStatus: String = RewardDistributionStatus.NOT_STARTED.name,
  val paidWinnerUids: List<String> = emptyList(),
  val rewardVerifiedAtMillis: Long = 0L,
  val entryFeeCoins: Long = 0L,
  val prizePoolCoins: Long = 0L,
  val maxPlayers: Long = 16L,
  val registeredCount: Long = 0L,
  val participantUids: List<String> = emptyList(),
  val status: String = TournamentStatus.OPEN.name,
  val autoPublishSeconds: Long = 15L,
  val createdByUid: String = "",
  val startsAtMillis: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun parsedStatus(): TournamentStatus = TournamentStatus.fromRaw(status)

  fun parsedMode(): TournamentMode = TournamentMode.fromRaw(mode.ifBlank { format })

  fun parsedRewardStatus(): RewardDistributionStatus =
    RewardDistributionStatus.fromRaw(rewardDistributionStatus)
}

@Keep
@IgnoreExtraProperties
data class TournamentMatch(
  @DocumentId val id: String = "",
  val publicListing: Boolean = true,
  val tournamentId: String = "",
  val tournamentTitle: String = "",
  val gameTitle: String = "",
  val roundName: String = "",
  val player1Uid: String = "",
  val player1Name: String = "",
  val player2Uid: String = "",
  val player2Name: String = "",
  val player1Score: Long = 0L,
  val player2Score: Long = 0L,
  val entryFeeCoins: Long = 0L,
  val prizeCoins: Long = 0L,
  val status: String = MatchStatus.LIVE.name,
  val winnerUid: String = "",
  val winnerName: String = "",
  val endedAtMillis: Long = 0L,
  val autoPublishAtMillis: Long = 0L,
  val autoPublishDelaySeconds: Long = 15L,
  val payoutProcessed: Boolean = false,
  val payoutTransactionId: String = "",
  val paidWinnerUid: String = "",
  val paidCoins: Long = 0L,
  val payoutVersion: Long = 0L,
  val verifiedByAdminUid: String = "",
  val correctionNote: String = "",
  @ServerTimestamp val publishedAt: Timestamp? = null,
  @ServerTimestamp val verifiedAt: Timestamp? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun parsedStatus(): MatchStatus = MatchStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class CoinTransaction(
  @DocumentId val id: String = "",
  val userId: String = "",
  val userName: String = "",
  val type: String = TransactionType.MATCH_WIN.name,
  val direction: String = TransactionDirection.CREDIT.name,
  val amount: Long = 0L,
  val balanceAfter: Long = 0L,
  val matchId: String = "",
  val tournamentId: String = "",
  val reason: String = "",
  val performedByUid: String = "",
  val idempotencyKey: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
) {
  fun parsedType(): TransactionType = TransactionType.fromRaw(type)

  fun parsedDirection(): TransactionDirection = TransactionDirection.fromRaw(direction)
}

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>

  data class Success<T>(val data: T) : UiState<T>

  data class Error(val message: String) : UiState<Nothing>
}

sealed interface PayoutOutcome {
  data class Paid(val winnerUid: String, val winnerName: String, val coins: Long) : PayoutOutcome

  data class AlreadyProcessed(val matchId: String) : PayoutOutcome
}

data class TournamentDistributionSummary(
  val tournamentId: String,
  val tournamentTitle: String,
  val totalCoinsDistributed: Long,
  val newlyPaidCount: Int,
  val verifiedCompleted: Boolean,
  val winners: List<TournamentLeaderboardEntry>,
)

data class RegistrationOutcome(
  val profile: UserProfile,
  val welcomeBonusGranted: Boolean,
)

@Keep
@IgnoreExtraProperties
data class EsportsTournament(
  @DocumentId val id: String = "",
  val tournamentName: String = "",
  val team1Name: String = "",
  val team2Name: String = "",
  val team1Logo: String = "crest:phoenix",
  val team2Logo: String = "crest:wolf",
  val matchFormat: String = EsportsMatchFormat.BO3.name,
  val selectedMap: String = FreeFireMap.BERMUDA.displayName,
  val matchDate: String = "",
  val matchTime: String = "",
  val entryDetails: String = "",
  val prizePool: String = "",
  val status: String = EsportsStatus.UPCOMING.name,
  val team1Score: Long = 0L,
  val team2Score: Long = 0L,
  val winnerTeamName: String = "",
  val resultsPublished: Boolean = false,
  val createdByUid: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun parsedFormat(): EsportsMatchFormat = EsportsMatchFormat.fromRaw(matchFormat)

  fun parsedStatus(): EsportsStatus = EsportsStatus.fromRaw(status)
}
