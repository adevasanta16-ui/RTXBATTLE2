package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.firebase.unwrapFirestoreException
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
import com.example.data.model.TournamentLeaderboardEntry
import com.example.data.model.TournamentMapConfig
import com.example.data.model.TournamentMatch
import com.example.data.model.TournamentMode
import com.example.data.model.TournamentStatus
import com.example.data.model.TransactionDirection
import com.example.data.model.TransactionType
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.domain.MatchResultRules
import com.example.domain.TournamentScoringEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface TournamentDataSource {
  fun observeUserProfile(userId: String): Flow<UserProfile?>

  fun observeAllPlayers(): Flow<List<UserProfile>>

  fun observeTournaments(): Flow<List<Tournament>>

  fun observeAdminTournaments(): Flow<List<Tournament>>

  fun observeMatches(): Flow<List<TournamentMatch>>

  fun observeUserTransactions(userId: String): Flow<List<CoinTransaction>>

  fun observeAllTransactions(): Flow<List<CoinTransaction>>

  suspend fun checkIsAdmin(userId: String): Boolean

  suspend fun ensureUserProfile(
    userId: String,
    displayName: String,
    email: String,
    photoUrl: String?,
    isEmailVerified: Boolean,
  ): Result<RegistrationOutcome>

  suspend fun seedStarterDataIfEmpty(userId: String, displayName: String): Result<Unit>

  suspend fun updatePlayerProfile(
    userId: String,
    displayName: String,
    gamerTag: String,
  ): Result<Unit>

  suspend fun joinTournament(tournamentId: String, userId: String): Result<Unit>

  suspend fun createQuickMatch(
    player1Uid: String,
    player1Name: String,
    opponentName: String,
    gameTitle: String,
    entryFeeCoins: Long,
    prizeCoins: Long,
    autoPublishDelaySeconds: Long,
  ): Result<String>

  suspend fun endMatch(
    matchId: String,
    player1Score: Long,
    player2Score: Long,
  ): Result<Unit>

  suspend fun publishMatchResultAndPayWinner(matchId: String): Result<PayoutOutcome>

  suspend fun adminAdjustCoins(
    targetUserId: String,
    amount: Long,
    isCredit: Boolean,
    reason: String,
  ): Result<Long>

  suspend fun adminVerifyMatchResult(matchId: String, note: String): Result<Unit>

  suspend fun adminCorrectMatchResult(
    matchId: String,
    newPlayer1Score: Long,
    newPlayer2Score: Long,
    newWinnerUid: String,
    note: String,
  ): Result<Unit>

  suspend fun adminCreateTournament(
    title: String,
    gameTitle: String,
    mode: String,
    selectedMaps: List<String>,
    mapConfigs: List<TournamentMapConfig>,
    entryFeeCoins: Long,
    prizePoolCoins: Long,
    maxPlayers: Long,
    autoPublishSeconds: Long,
    publishImmediately: Boolean = true,
  ): Result<String>

  suspend fun adminUpdateTournamentDetails(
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
  ): Result<Unit>

  suspend fun adminSetTournamentPublished(
    tournamentId: String,
    published: Boolean,
  ): Result<Unit>

  suspend fun adminDeleteTournament(tournamentId: String): Result<Unit>

  suspend fun adminUpdateTournamentMapsAndRooms(
    tournamentId: String,
    mapConfigs: List<TournamentMapConfig>,
  ): Result<Unit>

  suspend fun adminSaveMapResults(
    tournamentId: String,
    mapIndex: Int,
    entries: List<MapPlayerScore>,
  ): Result<Unit>

  suspend fun adminPublishFinalResultsAndDistributeRewards(
    tournamentId: String,
  ): Result<TournamentDistributionSummary>

  fun observeEsportsTournaments(): Flow<List<EsportsTournament>>

  suspend fun adminCreateEsportsTournament(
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
  ): Result<String>

  suspend fun adminUpdateEsportsTournament(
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
  ): Result<Unit>

  suspend fun adminUpdateEsportsStatus(
    esportsId: String,
    status: String,
  ): Result<Unit>

  suspend fun adminPublishEsportsResults(
    esportsId: String,
    team1Score: Long,
    team2Score: Long,
    winnerTeamName: String,
    publishFinal: Boolean,
  ): Result<Unit>

  suspend fun adminDeleteEsportsTournament(esportsId: String): Result<Unit>
}

class TournamentRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) : TournamentDataSource {

  constructor(
    context: Context
  ) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

  override fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
    require(userId.isNotBlank()) { "User ID cannot be blank" }
    val path = "users/$userId"
    emitAll(
      db.collection("users")
        .document(userId)
        .snapshots()
        .map { snap ->
          if (snap.exists()) {
            snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        }
        .catch { error ->
          val firestoreError = unwrapFirestoreException(error)
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.GET, path)
          }
          throw error
        }
    )
  }

  override fun observeAllPlayers(): Flow<List<UserProfile>> = flow {
    val uid = requireUserId()
    val path = "users"
    emitAll(
      db.collection("users")
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.coinBalance }
        }
        .catch { error ->
          val firestoreError = unwrapFirestoreException(error)
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  override fun observeTournaments(): Flow<List<Tournament>> = flow {
    val uid = requireUserId()
    val path = "tournaments"
    emitAll(
      db.collection("tournaments")
        .whereEqualTo("publicListing", true)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.startsAtMillis }
        }
        .catch { error ->
          val firestoreError = unwrapFirestoreException(error)
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  override fun observeAdminTournaments(): Flow<List<Tournament>> = flow {
    val uid = requireUserId()
    val path = "tournaments"
    emitAll(
      db.collection("tournaments")
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.startsAtMillis }
        }
        .catch { error ->
          val firestoreError = unwrapFirestoreException(error)
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  override fun observeMatches(): Flow<List<TournamentMatch>> = flow {
    val uid = requireUserId()
    val path = "matches"
    emitAll(
      db.collection("matches")
        .whereEqualTo("publicListing", true)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(
              TournamentMatch::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            .sortedByDescending { it.endedAtMillis.takeIf { ts -> ts > 0L } ?: (it.createdAt?.toDate()?.time ?: 0L) }
        }
        .catch { error ->
          val firestoreError = unwrapFirestoreException(error)
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  override fun observeUserTransactions(userId: String): Flow<List<CoinTransaction>> = flow {
    require(userId.isNotBlank()) { "User ID cannot be blank" }
    val path = "coinTransactions"
    emitAll(
      db.collection("coinTransactions")
        .whereEqualTo("userId", userId)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(
              CoinTransaction::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
        .catch { error ->
          val firestoreError = unwrapFirestoreException(error)
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  override fun observeAllTransactions(): Flow<List<CoinTransaction>> = flow {
    val uid = requireUserId()
    val path = "coinTransactions"
    emitAll(
      db.collection("coinTransactions")
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(
              CoinTransaction::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
        .catch { error ->
          val firestoreError = unwrapFirestoreException(error)
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  override suspend fun checkIsAdmin(userId: String): Boolean {
    return try {
      val currentUser = auth.currentUser
      if (
        currentUser != null &&
          currentUser.isEmailVerified &&
          currentUser.email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)
      ) {
        return true
      }
      val adminDoc = db.collection("admins").document(userId).get().await()
      adminDoc.exists()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, "admins/$userId")
      false
    }
  }

  override suspend fun ensureUserProfile(
    userId: String,
    displayName: String,
    email: String,
    photoUrl: String?,
    isEmailVerified: Boolean,
  ): Result<RegistrationOutcome> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Authenticated user mismatch" }
      val isAdmin =
        (isEmailVerified && email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)) ||
          runCatching { db.collection("admins").document(uid).get().await().exists() }.getOrDefault(false)

      val safeName = displayName.trim().ifBlank { "RTX Player" }.take(60)
      val safeTag =
        ("RTX_" + safeName.replace(Regex("[^a-zA-Z0-9]"), "").ifBlank { uid.take(6) })
          .take(24)
      val safeEmail = email.trim().take(120)
      val userRef = db.collection("users").document(uid)
      val welcomeTxRef = db.collection("coinTransactions").document("welcome_$uid")

      val outcome =
        db.runTransaction { tx ->
            val existingSnap = tx.get(userRef)
            val welcomeSnap = tx.get(welcomeTxRef)
            if (existingSnap.exists()) {
              val existingProfile =
                existingSnap.toObject(
                  UserProfile::class.java,
                  DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ) ?: UserProfile(id = uid, userId = uid)
              RegistrationOutcome(profile = existingProfile, welcomeBonusGranted = false)
            } else {
              val grantBonus = !welcomeSnap.exists()
              val initialCoins = if (grantBonus) WELCOME_COINS else 0L
              val role = if (isAdmin) UserRole.ADMIN.name else UserRole.PLAYER.name
              val payload =
                mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "gamerTag" to safeTag,
                    "email" to safeEmail,
                    "coinBalance" to initialCoins,
                    "totalEarnedCoins" to 0L,
                    "wins" to 0L,
                    "losses" to 0L,
                    "matchesPlayed" to 0L,
                    "role" to role,
                    "lastPayoutMatchId" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                  )
                  .apply {
                    if (!photoUrl.isNullOrBlank()) {
                      put("photoUrl", photoUrl.take(500))
                    }
                  }
              tx.set(userRef, payload)
              if (grantBonus) {
                tx.set(
                  welcomeTxRef,
                  mapOf(
                    "userId" to uid,
                    "userName" to safeName,
                    "type" to TransactionType.WELCOME_BONUS.name,
                    "direction" to TransactionDirection.CREDIT.name,
                    "amount" to WELCOME_COINS,
                    "balanceAfter" to WELCOME_COINS,
                    "matchId" to "",
                    "tournamentId" to "",
                    "reason" to "Registration Bonus",
                    "performedByUid" to uid,
                    "idempotencyKey" to "welcome_$uid",
                    "createdAt" to FieldValue.serverTimestamp(),
                  ),
                )
              }
              RegistrationOutcome(
                profile =
                  UserProfile(
                    id = uid,
                    userId = uid,
                    displayName = safeName,
                    gamerTag = safeTag,
                    email = safeEmail,
                    photoUrl = photoUrl,
                    coinBalance = initialCoins,
                    totalEarnedCoins = 0L,
                    wins = 0L,
                    losses = 0L,
                    matchesPlayed = 0L,
                    role = role,
                    lastPayoutMatchId = "",
                  ),
                welcomeBonusGranted = grantBonus,
              )
            }
          }
          .await()

      Result.success(outcome)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  override suspend fun seedStarterDataIfEmpty(userId: String, displayName: String): Result<Unit> {
    // Database starts strictly empty with ZERO sample/demo tournaments or matches.
    return Result.success(Unit)
  }

  override suspend fun updatePlayerProfile(
    userId: String,
    displayName: String,
    gamerTag: String,
  ): Result<Unit> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Cannot edit another user's profile" }
      val cleanName = displayName.trim()
      val cleanTag = gamerTag.trim()
      require(cleanName.length in 1..60) { "Display name must be 1 to 60 characters" }
      require(cleanTag.length in 2..30) { "Gamer tag must be 2 to 30 characters" }
      db.collection("users")
        .document(userId)
        .update(
          mapOf(
            "displayName" to cleanName,
            "gamerTag" to cleanTag,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  override suspend fun joinTournament(tournamentId: String, userId: String): Result<Unit> {
    val path = "tournaments/$tournamentId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user mismatch" }
      require(tournamentId.isNotBlank()) { "Tournament ID required" }

      val tourRef = db.collection("tournaments").document(tournamentId)
      val userRef = db.collection("users").document(uid)
      val txId = "entry_${tournamentId}_${uid}"
      val entryTxRef = db.collection("coinTransactions").document(txId)
      val matchId = "match_${tournamentId}_${uid.take(8)}_${System.currentTimeMillis()}"
      val matchRef = db.collection("matches").document(matchId)

      db.runTransaction { tx ->
          val tourSnap = tx.get(tourRef)
          val userSnap = tx.get(userRef)
          val entryTxSnap = tx.get(entryTxRef)

          check(tourSnap.exists()) { "Tournament not found" }
          check(userSnap.exists()) { "User profile not found" }

          val tour =
            tourSnap.toObject(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              ?: error("Invalid tournament")
          val user =
            userSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              ?: error("Invalid user")

          check(tour.parsedStatus() == TournamentStatus.OPEN) { "Tournament is no longer open" }
          check(!tour.participantUids.contains(uid)) { "Already registered in this tournament" }
          check(tour.registeredCount < tour.maxPlayers) { "Tournament bracket is full" }
          check(user.coinBalance >= tour.entryFeeCoins) {
            "Insufficient coins: need ${tour.entryFeeCoins}, have ${user.coinBalance}"
          }

          val newParticipants = tour.participantUids + uid
          val playerDisplayName = user.displayName.ifBlank { user.gamerTag }.ifBlank { "Player" }.take(60)
          val updatedParticipantNames = tour.participantNames + (uid to playerDisplayName)
          tx.update(
            tourRef,
            mapOf(
              "participantUids" to newParticipants,
              "participantNames" to updatedParticipantNames,
              "registeredCount" to (tour.registeredCount + 1L),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )

          if (tour.entryFeeCoins > 0L) {
            val newBal = user.coinBalance - tour.entryFeeCoins
            tx.update(
              userRef,
              mapOf(
                "coinBalance" to newBal,
                "matchesPlayed" to (user.matchesPlayed + 1L),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
            if (!entryTxSnap.exists()) {
              tx.set(
                entryTxRef,
                mapOf(
                  "userId" to uid,
                  "userName" to user.displayName.ifBlank { user.gamerTag },
                  "type" to TransactionType.ENTRY_FEE.name,
                  "direction" to TransactionDirection.DEBIT.name,
                  "amount" to tour.entryFeeCoins,
                  "balanceAfter" to newBal,
                  "matchId" to matchId,
                  "tournamentId" to tournamentId,
                  "reason" to "Entry fee for ${tour.title}",
                  "performedByUid" to uid,
                  "idempotencyKey" to txId,
                  "createdAt" to FieldValue.serverTimestamp(),
                ),
              )
            }
          }

          tx.set(
            matchRef,
            mapOf(
              "publicListing" to true,
              "tournamentId" to tournamentId,
              "tournamentTitle" to tour.title,
              "gameTitle" to tour.gameTitle,
              "roundName" to "Round 1 Match",
              "player1Uid" to uid,
              "player1Name" to user.displayName.ifBlank { user.gamerTag }.take(60),
              "player2Uid" to "bot_rtx_challenger",
              "player2Name" to "NovaStrike",
              "player1Score" to 0L,
              "player2Score" to 0L,
              "entryFeeCoins" to tour.entryFeeCoins,
              "prizeCoins" to tour.prizePoolCoins,
              "status" to MatchStatus.LIVE.name,
              "winnerUid" to "",
              "winnerName" to "",
              "endedAtMillis" to 0L,
              "autoPublishAtMillis" to 0L,
              "autoPublishDelaySeconds" to MatchResultRules.clampAutoPublishSeconds(tour.autoPublishSeconds),
              "payoutProcessed" to false,
              "payoutTransactionId" to "",
              "paidWinnerUid" to "",
              "paidCoins" to 0L,
              "payoutVersion" to 0L,
              "verifiedByAdminUid" to "",
              "correctionNote" to "",
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        .await()

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  override suspend fun createQuickMatch(
    player1Uid: String,
    player1Name: String,
    opponentName: String,
    gameTitle: String,
    entryFeeCoins: Long,
    prizeCoins: Long,
    autoPublishDelaySeconds: Long,
  ): Result<String> {
    val matchId = "match_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    val path = "matches/$matchId"
    return try {
      val uid = requireUserId()
      check(uid == player1Uid) { "Player UID mismatch" }
      val safePrize = prizeCoins.coerceIn(10L, 500L)
      val safeEntry = entryFeeCoins.coerceIn(0L, 500L)
      val safeDelay = MatchResultRules.clampAutoPublishSeconds(autoPublishDelaySeconds)
      val safeOpponent = opponentName.trim().ifBlank { "ApexGhost" }.take(60)
      val safeGame = gameTitle.trim().ifBlank { "BGMI" }.take(50)
      val safeP1 = player1Name.trim().ifBlank { "Player" }.take(60)

      val userRef = db.collection("users").document(uid)
      val matchRef = db.collection("matches").document(matchId)
      val entryTxId = "entry_${matchId}_${uid}"
      val entryTxRef = db.collection("coinTransactions").document(entryTxId)

      db.runTransaction { tx ->
          val userSnap = tx.get(userRef)
          val user =
            userSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              ?: error("User profile not found")

          if (safeEntry > 0L) {
            check(user.coinBalance >= safeEntry) {
              "Insufficient coins for entry fee ($safeEntry coins required)"
            }
            val newBal = user.coinBalance - safeEntry
            tx.update(
              userRef,
              mapOf(
                "coinBalance" to newBal,
                "matchesPlayed" to (user.matchesPlayed + 1L),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
            tx.set(
              entryTxRef,
              mapOf(
                "userId" to uid,
                "userName" to safeP1,
                "type" to TransactionType.ENTRY_FEE.name,
                "direction" to TransactionDirection.DEBIT.name,
                "amount" to safeEntry,
                "balanceAfter" to newBal,
                "matchId" to matchId,
                "tournamentId" to "quick_arena",
                "reason" to "Quick Duel entry ($safeGame)",
                "performedByUid" to uid,
                "idempotencyKey" to entryTxId,
                "createdAt" to FieldValue.serverTimestamp(),
              ),
            )
          }

          tx.set(
            matchRef,
            mapOf(
              "publicListing" to true,
              "tournamentId" to "quick_arena",
              "tournamentTitle" to "$safeGame Quick Duel",
              "gameTitle" to safeGame,
              "roundName" to "1v1 Arena",
              "player1Uid" to uid,
              "player1Name" to safeP1,
              "player2Uid" to "bot_rtx_opponent",
              "player2Name" to safeOpponent,
              "player1Score" to 0L,
              "player2Score" to 0L,
              "entryFeeCoins" to safeEntry,
              "prizeCoins" to safePrize,
              "status" to MatchStatus.LIVE.name,
              "winnerUid" to "",
              "winnerName" to "",
              "endedAtMillis" to 0L,
              "autoPublishAtMillis" to 0L,
              "autoPublishDelaySeconds" to safeDelay,
              "payoutProcessed" to false,
              "payoutTransactionId" to "",
              "paidWinnerUid" to "",
              "paidCoins" to 0L,
              "payoutVersion" to 0L,
              "verifiedByAdminUid" to "",
              "correctionNote" to "",
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        .await()

      Result.success(matchId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  override suspend fun endMatch(
    matchId: String,
    player1Score: Long,
    player2Score: Long,
  ): Result<Unit> {
    val path = "matches/$matchId"
    return try {
      requireUserId()
      require(matchId.isNotBlank()) { "Match ID required" }
      require(player1Score >= 0L && player2Score >= 0L) { "Scores must be non-negative" }

      val matchRef = db.collection("matches").document(matchId)
      db.runTransaction { tx ->
          val snap = tx.get(matchRef)
          val match =
            snap.toObject(TournamentMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              ?: error("Match not found")
          check(match.parsedStatus() == MatchStatus.LIVE) {
            "Match must be LIVE to end (current: ${match.status})"
          }

          val (winnerUid, winnerName) =
            MatchResultRules.determineWinner(
              player1Uid = match.player1Uid,
              player1Name = match.player1Name,
              player2Uid = match.player2Uid,
              player2Name = match.player2Name,
              player1Score = player1Score,
              player2Score = player2Score,
            )

          val now = System.currentTimeMillis()
          val autoPublishAt =
            MatchResultRules.computeAutoPublishAtMillis(now, match.autoPublishDelaySeconds)

          tx.update(
            matchRef,
            mapOf(
              "status" to MatchStatus.ENDED_PENDING_RESULT.name,
              "player1Score" to player1Score,
              "player2Score" to player2Score,
              "winnerUid" to winnerUid,
              "winnerName" to winnerName,
              "endedAtMillis" to now,
              "autoPublishAtMillis" to autoPublishAt,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        .await()

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  override suspend fun publishMatchResultAndPayWinner(matchId: String): Result<PayoutOutcome> {
    val path = "matches/$matchId"
    return try {
      val actorUid = requireUserId()
      require(matchId.isNotBlank()) { "Match ID required" }

      val matchRef = db.collection("matches").document(matchId)
      val payoutTxId = "payout_$matchId"
      val payoutTxRef = db.collection("coinTransactions").document(payoutTxId)

      val outcome =
        db.runTransaction { tx ->
            // Read all documents BEFORE any writes
            val matchSnap = tx.get(matchRef)
            val payoutTxSnap = tx.get(payoutTxRef)
            val match =
              matchSnap.toObject(
                TournamentMatch::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
              ) ?: error("Match not found")

            // Idempotency check: prevent duplicate coin rewards
            if (
              match.payoutProcessed ||
                payoutTxSnap.exists() ||
                match.parsedStatus() == MatchStatus.RESULT_PUBLISHED ||
                match.parsedStatus() == MatchStatus.VERIFIED
            ) {
              return@runTransaction PayoutOutcome.AlreadyProcessed(matchId)
            }

            check(match.parsedStatus() == MatchStatus.ENDED_PENDING_RESULT) {
              "Match is not awaiting automatic result publication"
            }

            val (resolvedWinnerUid, resolvedWinnerName) =
              if (match.winnerUid.isNotBlank()) {
                match.winnerUid to match.winnerName
              } else {
                MatchResultRules.determineWinner(
                  match.player1Uid,
                  match.player1Name,
                  match.player2Uid,
                  match.player2Name,
                  match.player1Score,
                  match.player2Score,
                )
              }

            val isBotWinner = resolvedWinnerUid.startsWith("bot_")
            val winnerUserRef =
              if (!isBotWinner) db.collection("users").document(resolvedWinnerUid) else null
            val winnerUserSnap = winnerUserRef?.let { tx.get(it) }

            tx.update(
              matchRef,
              mapOf(
                "status" to MatchStatus.RESULT_PUBLISHED.name,
                "winnerUid" to resolvedWinnerUid,
                "winnerName" to resolvedWinnerName,
                "payoutProcessed" to true,
                "payoutTransactionId" to payoutTxId,
                "paidWinnerUid" to resolvedWinnerUid,
                "paidCoins" to match.prizeCoins,
                "publishedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )

            if (winnerUserRef != null && winnerUserSnap != null && winnerUserSnap.exists()) {
              val currentBalance = winnerUserSnap.getLong("coinBalance") ?: 0L
              val currentEarned = winnerUserSnap.getLong("totalEarnedCoins") ?: 0L
              val currentWins = winnerUserSnap.getLong("wins") ?: 0L
              val newBalance = currentBalance + match.prizeCoins

              tx.update(
                winnerUserRef,
                mapOf(
                  "coinBalance" to newBalance,
                  "totalEarnedCoins" to (currentEarned + match.prizeCoins),
                  "wins" to (currentWins + 1L),
                  "lastPayoutMatchId" to matchId,
                  "updatedAt" to FieldValue.serverTimestamp(),
                ),
              )

              tx.set(
                payoutTxRef,
                mapOf(
                  "userId" to resolvedWinnerUid,
                  "userName" to resolvedWinnerName.ifBlank { "Winner" }.take(60),
                  "type" to TransactionType.MATCH_WIN.name,
                  "direction" to TransactionDirection.CREDIT.name,
                  "amount" to match.prizeCoins,
                  "balanceAfter" to newBalance,
                  "matchId" to matchId,
                  "tournamentId" to match.tournamentId,
                  "reason" to "Auto-payout: ${match.tournamentTitle} (${match.roundName})",
                  "performedByUid" to actorUid,
                  "idempotencyKey" to payoutTxId,
                  "createdAt" to FieldValue.serverTimestamp(),
                ),
              )
            }

            PayoutOutcome.Paid(resolvedWinnerUid, resolvedWinnerName, match.prizeCoins)
          }
          .await()

      Result.success(outcome)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  override suspend fun adminAdjustCoins(
    targetUserId: String,
    amount: Long,
    isCredit: Boolean,
    reason: String,
  ): Result<Long> {
    val path = "users/$targetUserId"
    return try {
      val adminUid = requireUserId()
      require(targetUserId.isNotBlank()) { "Target player required" }
      require(amount > 0L) { "Coin amount must be greater than 0" }
      val cleanReason =
        reason.trim().ifBlank {
          if (isCredit) "Admin coin credit" else "Admin coin deduction"
        }.take(200)

      val userRef = db.collection("users").document(targetUserId)
      val txId = "adm_${UUID.randomUUID().toString().replace("-", "").take(16)}"
      val txRef = db.collection("coinTransactions").document(txId)

      val newBalance =
        db.runTransaction { tx ->
            val userSnap = tx.get(userRef)
            check(userSnap.exists()) { "Player profile not found" }
            val currentBal = userSnap.getLong("coinBalance") ?: 0L
            val currentEarned = userSnap.getLong("totalEarnedCoins") ?: 0L
            val userName = (userSnap.getString("displayName") ?: "Player").take(60)

            val updatedBalance =
              if (isCredit) {
                currentBal + amount
              } else {
                check(currentBal >= amount) {
                  "Cannot deduct $amount coins; player balance is only $currentBal"
                }
                currentBal - amount
              }

            val userUpdates =
              mutableMapOf<String, Any>(
                "coinBalance" to updatedBalance,
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            if (isCredit) {
              userUpdates["totalEarnedCoins"] = currentEarned + amount
            }

            tx.update(userRef, userUpdates)
            tx.set(
              txRef,
              mapOf(
                "userId" to targetUserId,
                "userName" to userName,
                "type" to
                  if (isCredit) TransactionType.ADMIN_CREDIT.name
                  else TransactionType.ADMIN_DEBIT.name,
                "direction" to
                  if (isCredit) TransactionDirection.CREDIT.name
                  else TransactionDirection.DEBIT.name,
                "amount" to amount,
                "balanceAfter" to updatedBalance,
                "matchId" to "",
                "tournamentId" to "",
                "reason" to cleanReason,
                "performedByUid" to adminUid,
                "idempotencyKey" to txId,
                "createdAt" to FieldValue.serverTimestamp(),
              ),
            )
            updatedBalance
          }
          .await()

      Result.success(newBalance)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  override suspend fun adminVerifyMatchResult(matchId: String, note: String): Result<Unit> {
    val path = "matches/$matchId"
    return try {
      val adminUid = requireUserId()
      val cleanNote = note.trim().ifBlank { "Verified by Admin" }.take(200)
      db.collection("matches")
        .document(matchId)
        .update(
          mapOf(
            "status" to MatchStatus.VERIFIED.name,
            "verifiedByAdminUid" to adminUid,
            "correctionNote" to cleanNote,
            "verifiedAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  override suspend fun adminCorrectMatchResult(
    matchId: String,
    newPlayer1Score: Long,
    newPlayer2Score: Long,
    newWinnerUid: String,
    note: String,
  ): Result<Unit> {
    val path = "matches/$matchId"
    return try {
      val adminUid = requireUserId()
      require(newPlayer1Score >= 0L && newPlayer2Score >= 0L) { "Scores must be non-negative" }
      val cleanNote = note.trim().ifBlank { "Score/winner corrected by Admin" }.take(200)
      val matchRef = db.collection("matches").document(matchId)

      db.runTransaction { tx ->
          val matchSnap = tx.get(matchRef)
          val match =
            matchSnap.toObject(
              TournamentMatch::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ) ?: error("Match not found")

          val resolvedWinnerUid =
            if (newWinnerUid == match.player1Uid || newWinnerUid == match.player2Uid) {
              newWinnerUid
            } else {
              MatchResultRules.determineWinner(
                  match.player1Uid,
                  match.player1Name,
                  match.player2Uid,
                  match.player2Name,
                  newPlayer1Score,
                  newPlayer2Score,
                )
                .first
            }
          val resolvedWinnerName =
            if (resolvedWinnerUid == match.player1Uid) match.player1Name else match.player2Name

          val oldWinnerUid = match.paidWinnerUid
          val winnerChanged = match.payoutProcessed && oldWinnerUid.isNotBlank() && oldWinnerUid != resolvedWinnerUid
          val nextVersion = match.payoutVersion + 1L

          // Pre-read all potentially affected user docs before any writes
          val oldWinnerRef =
            if (winnerChanged && !oldWinnerUid.startsWith("bot_")) {
              db.collection("users").document(oldWinnerUid)
            } else null
          val newWinnerRef =
            if ((winnerChanged || !match.payoutProcessed) && !resolvedWinnerUid.startsWith("bot_")) {
              db.collection("users").document(resolvedWinnerUid)
            } else null

          val oldWinnerSnap = oldWinnerRef?.let { tx.get(it) }
          val newWinnerSnap = newWinnerRef?.let { tx.get(it) }

          val matchUpdates =
            mutableMapOf<String, Any>(
              "player1Score" to newPlayer1Score,
              "player2Score" to newPlayer2Score,
              "winnerUid" to resolvedWinnerUid,
              "winnerName" to resolvedWinnerName,
              "status" to MatchStatus.VERIFIED.name,
              "verifiedByAdminUid" to adminUid,
              "correctionNote" to cleanNote,
              "verifiedAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )

          if (winnerChanged) {
            val amountToAdjust = match.paidCoins.takeIf { it > 0L } ?: match.prizeCoins
            if (oldWinnerRef != null && oldWinnerSnap != null && oldWinnerSnap.exists()) {
              val oldBal = oldWinnerSnap.getLong("coinBalance") ?: 0L
              val oldWins = oldWinnerSnap.getLong("wins") ?: 0L
              val reversedBal = (oldBal - amountToAdjust).coerceAtLeast(0L)
              val actualDebit = (oldBal - reversedBal).coerceAtLeast(1L)
              tx.update(
                oldWinnerRef,
                mapOf(
                  "coinBalance" to reversedBal,
                  "wins" to (oldWins - 1L).coerceAtLeast(0L),
                  "updatedAt" to FieldValue.serverTimestamp(),
                ),
              )
              val revId = "rev_${matchId}_v${nextVersion}"
              tx.set(
                db.collection("coinTransactions").document(revId),
                mapOf(
                  "userId" to oldWinnerUid,
                  "userName" to (oldWinnerSnap.getString("displayName") ?: "Player").take(60),
                  "type" to TransactionType.MATCH_CORRECTION_DEBIT.name,
                  "direction" to TransactionDirection.DEBIT.name,
                  "amount" to actualDebit,
                  "balanceAfter" to reversedBal,
                  "matchId" to matchId,
                  "tournamentId" to match.tournamentId,
                  "reason" to "Result correction reversal: $cleanNote",
                  "performedByUid" to adminUid,
                  "idempotencyKey" to revId,
                  "createdAt" to FieldValue.serverTimestamp(),
                ),
              )
            }

            if (newWinnerRef != null && newWinnerSnap != null && newWinnerSnap.exists()) {
              val curBal = newWinnerSnap.getLong("coinBalance") ?: 0L
              val curEarned = newWinnerSnap.getLong("totalEarnedCoins") ?: 0L
              val curWins = newWinnerSnap.getLong("wins") ?: 0L
              val creditedBal = curBal + match.prizeCoins
              tx.update(
                newWinnerRef,
                mapOf(
                  "coinBalance" to creditedBal,
                  "totalEarnedCoins" to (curEarned + match.prizeCoins),
                  "wins" to (curWins + 1L),
                  "lastPayoutMatchId" to matchId,
                  "updatedAt" to FieldValue.serverTimestamp(),
                ),
              )
              val corrId = "corr_${matchId}_v${nextVersion}"
              tx.set(
                db.collection("coinTransactions").document(corrId),
                mapOf(
                  "userId" to resolvedWinnerUid,
                  "userName" to resolvedWinnerName.ifBlank { "Winner" }.take(60),
                  "type" to TransactionType.MATCH_CORRECTION_CREDIT.name,
                  "direction" to TransactionDirection.CREDIT.name,
                  "amount" to match.prizeCoins,
                  "balanceAfter" to creditedBal,
                  "matchId" to matchId,
                  "tournamentId" to match.tournamentId,
                  "reason" to "Corrected winner payout: $cleanNote",
                  "performedByUid" to adminUid,
                  "idempotencyKey" to corrId,
                  "createdAt" to FieldValue.serverTimestamp(),
                ),
              )
            }

            matchUpdates["paidWinnerUid"] = resolvedWinnerUid
            matchUpdates["paidCoins"] = match.prizeCoins
            matchUpdates["payoutVersion"] = nextVersion
          } else if (!match.payoutProcessed) {
            val payoutId = "payout_$matchId"
            if (newWinnerRef != null && newWinnerSnap != null && newWinnerSnap.exists()) {
              val curBal = newWinnerSnap.getLong("coinBalance") ?: 0L
              val curEarned = newWinnerSnap.getLong("totalEarnedCoins") ?: 0L
              val curWins = newWinnerSnap.getLong("wins") ?: 0L
              val creditedBal = curBal + match.prizeCoins
              tx.update(
                newWinnerRef,
                mapOf(
                  "coinBalance" to creditedBal,
                  "totalEarnedCoins" to (curEarned + match.prizeCoins),
                  "wins" to (curWins + 1L),
                  "lastPayoutMatchId" to matchId,
                  "updatedAt" to FieldValue.serverTimestamp(),
                ),
              )
              tx.set(
                db.collection("coinTransactions").document(payoutId),
                mapOf(
                  "userId" to resolvedWinnerUid,
                  "userName" to resolvedWinnerName.ifBlank { "Winner" }.take(60),
                  "type" to TransactionType.MATCH_WIN.name,
                  "direction" to TransactionDirection.CREDIT.name,
                  "amount" to match.prizeCoins,
                  "balanceAfter" to creditedBal,
                  "matchId" to matchId,
                  "tournamentId" to match.tournamentId,
                  "reason" to "Verified match payout: $cleanNote",
                  "performedByUid" to adminUid,
                  "idempotencyKey" to payoutId,
                  "createdAt" to FieldValue.serverTimestamp(),
                ),
              )
            }
            matchUpdates["payoutProcessed"] = true
            matchUpdates["payoutTransactionId"] = payoutId
            matchUpdates["paidWinnerUid"] = resolvedWinnerUid
            matchUpdates["paidCoins"] = match.prizeCoins
            matchUpdates["publishedAt"] = FieldValue.serverTimestamp()
          }

          tx.update(matchRef, matchUpdates)
        }
        .await()

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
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
    val tourId = "tour_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    val path = "tournaments/$tourId"
    return try {
      val adminUid = requireUserId()
      check(checkIsAdmin(adminUid)) { "Only Admin can create tournaments" }
      val cleanTitle = title.trim()
      val cleanGame = gameTitle.trim()
      require(cleanTitle.length in 3..80) { "Tournament title must be 3 to 80 characters" }
      require(cleanGame.length in 2..50) { "Game title must be 2 to 50 characters" }
      require(prizePoolCoins > 0L) { "Prize pool must be positive" }

      val safeMode = TournamentMode.fromRaw(mode).label
      val rawMaps =
        selectedMaps.ifEmpty { listOf(FreeFireMap.BERMUDA.displayName) }
      val orderedConfigs =
        TournamentScoringEngine.buildOrderedMapConfigs(rawMaps, mapConfigs)
      val safeSelectedMaps = orderedConfigs.map { it.mapName }
      val safeDelay = MatchResultRules.clampAutoPublishSeconds(autoPublishSeconds)

      db.collection("tournaments")
        .document(tourId)
        .set(
          mapOf(
            "publicListing" to publishImmediately,
            "title" to cleanTitle,
            "gameTitle" to cleanGame,
            "format" to safeMode,
            "mode" to safeMode,
            "selectedMaps" to safeSelectedMaps,
            "mapConfigs" to orderedConfigs.map { it.toFirestoreMap() },
            "leaderboard" to emptyList<Map<String, Any>>(),
            "participantNames" to emptyMap<String, String>(),
            "resultsPublished" to false,
            "resultsPublishedAtMillis" to 0L,
            "rewardDistributionStatus" to RewardDistributionStatus.NOT_STARTED.name,
            "paidWinnerUids" to emptyList<String>(),
            "rewardVerifiedAtMillis" to 0L,
            "entryFeeCoins" to entryFeeCoins.coerceAtLeast(0L),
            "prizePoolCoins" to prizePoolCoins,
            "maxPlayers" to maxPlayers.coerceIn(2L, 64L),
            "registeredCount" to 0L,
            "participantUids" to emptyList<String>(),
            "status" to TournamentStatus.OPEN.name,
            "autoPublishSeconds" to safeDelay,
            "createdByUid" to adminUid,
            "startsAtMillis" to (System.currentTimeMillis() + 300_000L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()

      Result.success(tourId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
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
    val path = "tournaments/$tournamentId"
    return try {
      val adminUid = requireUserId()
      check(checkIsAdmin(adminUid)) { "Only Admin can edit tournaments" }
      require(tournamentId.isNotBlank()) { "Tournament ID required" }
      val cleanTitle = title.trim()
      val cleanGame = gameTitle.trim()
      require(cleanTitle.length in 3..80) { "Tournament title must be 3 to 80 characters" }
      require(cleanGame.length in 2..50) { "Game title must be 2 to 50 characters" }
      require(prizePoolCoins > 0L) { "Prize pool must be positive" }

      val safeMode = TournamentMode.fromRaw(mode).label
      val orderedInput =
        TournamentScoringEngine.buildOrderedMapConfigs(
          selectedMaps = selectedMaps.ifEmpty { mapConfigs.map { it.mapName } },
          existingConfigs = mapConfigs,
        )
      require(orderedInput.isNotEmpty()) { "Select at least 1 Free Fire MAX map (up to 5)" }
      val safeDelay = MatchResultRules.clampAutoPublishSeconds(autoPublishSeconds)
      val safeMaxPlayers = maxPlayers.coerceIn(2L, 64L)

      val tourRef = db.collection("tournaments").document(tournamentId)
      db.runTransaction { tx ->
          val snap = tx.get(tourRef)
          val tour =
            snap.toObject(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              ?: error("Tournament not found")

          val mergedConfigs =
            orderedInput.mapIndexed { idx, incomingCfg ->
              val prev = tour.mapConfigs.firstOrNull { it.mapName == incomingCfg.mapName }
              incomingCfg.copy(
                orderIndex = idx.toLong(),
                roomId = incomingCfg.roomId.trim().take(40),
                roomPassword = incomingCfg.roomPassword.trim().take(40),
                resultsEntered = prev?.resultsEntered ?: incomingCfg.resultsEntered,
                entries = prev?.entries ?: incomingCfg.entries,
              )
            }
          val leaderboard =
            TournamentScoringEngine.calculateCombinedLeaderboard(
              mapConfigs = mergedConfigs,
              prizePoolCoins = prizePoolCoins,
              paidWinnerUids = tour.paidWinnerUids.toSet(),
            )
          tx.update(
            tourRef,
            mapOf(
              "title" to cleanTitle,
              "gameTitle" to cleanGame,
              "format" to safeMode,
              "mode" to safeMode,
              "selectedMaps" to mergedConfigs.map { it.mapName },
              "mapConfigs" to mergedConfigs.map { it.toFirestoreMap() },
              "leaderboard" to leaderboard.map { it.toFirestoreMap() },
              "entryFeeCoins" to entryFeeCoins.coerceAtLeast(0L),
              "prizePoolCoins" to prizePoolCoins,
              "maxPlayers" to safeMaxPlayers.coerceAtLeast(tour.registeredCount),
              "autoPublishSeconds" to safeDelay,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        .await()

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  override suspend fun adminSetTournamentPublished(
    tournamentId: String,
    published: Boolean,
  ): Result<Unit> {
    val path = "tournaments/$tournamentId"
    return try {
      val adminUid = requireUserId()
      check(checkIsAdmin(adminUid)) { "Only Admin can publish or unpublish tournaments" }
      require(tournamentId.isNotBlank()) { "Tournament ID required" }

      db.collection("tournaments")
        .document(tournamentId)
        .update(
          mapOf(
            "publicListing" to published,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  override suspend fun adminDeleteTournament(tournamentId: String): Result<Unit> {
    val path = "tournaments/$tournamentId"
    return try {
      val adminUid = requireUserId()
      check(checkIsAdmin(adminUid)) { "Only Admin can delete tournaments" }
      require(tournamentId.isNotBlank()) { "Tournament ID required" }

      db.collection("tournaments").document(tournamentId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  override suspend fun adminUpdateTournamentMapsAndRooms(
    tournamentId: String,
    mapConfigs: List<TournamentMapConfig>,
  ): Result<Unit> {
    val path = "tournaments/$tournamentId"
    return try {
      val adminUid = requireUserId()
      check(checkIsAdmin(adminUid)) { "Only Admin can configure tournament maps and rooms" }
      require(tournamentId.isNotBlank()) { "Tournament ID required" }

      val ordered =
        TournamentScoringEngine.buildOrderedMapConfigs(
          selectedMaps = mapConfigs.map { it.mapName },
          existingConfigs = mapConfigs,
        )
      require(ordered.isNotEmpty()) { "Select at least 1 Free Fire MAX map (up to 5)" }

      val tourRef = db.collection("tournaments").document(tournamentId)
      db.runTransaction { tx ->
          val snap = tx.get(tourRef)
          val tour =
            snap.toObject(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              ?: error("Tournament not found")

          val mergedConfigs =
            ordered.mapIndexed { idx, incomingCfg ->
              val prev = tour.mapConfigs.firstOrNull { it.mapName == incomingCfg.mapName }
              incomingCfg.copy(
                orderIndex = idx.toLong(),
                roomId = incomingCfg.roomId.trim().take(40),
                roomPassword = incomingCfg.roomPassword.trim().take(40),
                resultsEntered = prev?.resultsEntered ?: incomingCfg.resultsEntered,
                entries = prev?.entries ?: incomingCfg.entries,
              )
            }
          val leaderboard =
            TournamentScoringEngine.calculateCombinedLeaderboard(
              mapConfigs = mergedConfigs,
              prizePoolCoins = tour.prizePoolCoins,
              paidWinnerUids = tour.paidWinnerUids.toSet(),
            )
          tx.update(
            tourRef,
            mapOf(
              "selectedMaps" to mergedConfigs.map { it.mapName },
              "mapConfigs" to mergedConfigs.map { it.toFirestoreMap() },
              "leaderboard" to leaderboard.map { it.toFirestoreMap() },
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        .await()

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  override suspend fun adminSaveMapResults(
    tournamentId: String,
    mapIndex: Int,
    entries: List<MapPlayerScore>,
  ): Result<Unit> {
    val path = "tournaments/$tournamentId"
    return try {
      val adminUid = requireUserId()
      check(checkIsAdmin(adminUid)) { "Only Admin can record map results" }
      require(tournamentId.isNotBlank()) { "Tournament ID required" }

      val normalizedEntries =
        entries
          .filter { it.playerUid.isNotBlank() }
          .map { entry ->
            val safePlacement = entry.placement.coerceIn(1L, 64L)
            val safeKills = entry.kills.coerceIn(0L, 999L)
            val pts = TournamentScoringEngine.calculateMapPoints(safePlacement, safeKills)
            entry.copy(
              playerName = entry.playerName.trim().ifBlank { entry.playerUid.take(8) }.take(60),
              placement = safePlacement,
              kills = safeKills,
              points = pts,
            )
          }

      val tourRef = db.collection("tournaments").document(tournamentId)
      db.runTransaction { tx ->
          val snap = tx.get(tourRef)
          val tour =
            snap.toObject(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              ?: error("Tournament not found")
          val sortedConfigs = tour.mapConfigs.sortedBy { it.orderIndex }
          require(mapIndex in sortedConfigs.indices) { "Invalid map index" }

          val updatedConfigs =
            sortedConfigs.mapIndexed { idx, cfg ->
              if (idx == mapIndex) {
                cfg.copy(resultsEntered = true, entries = normalizedEntries)
              } else {
                cfg
              }
            }
          val leaderboard =
            TournamentScoringEngine.calculateCombinedLeaderboard(
              mapConfigs = updatedConfigs,
              prizePoolCoins = tour.prizePoolCoins,
              paidWinnerUids = tour.paidWinnerUids.toSet(),
            )
          val nextStatus =
            if (tour.parsedStatus() == TournamentStatus.OPEN) TournamentStatus.LIVE.name
            else tour.status

          tx.update(
            tourRef,
            mapOf(
              "status" to nextStatus,
              "mapConfigs" to updatedConfigs.map { it.toFirestoreMap() },
              "leaderboard" to leaderboard.map { it.toFirestoreMap() },
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        .await()

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  override suspend fun adminPublishFinalResultsAndDistributeRewards(
    tournamentId: String,
  ): Result<TournamentDistributionSummary> {
    val path = "tournaments/$tournamentId"
    return try {
      val adminUid = requireUserId()
      check(checkIsAdmin(adminUid)) { "Only Admin can publish final tournament results" }
      require(tournamentId.isNotBlank()) { "Tournament ID required" }

      val tourRef = db.collection("tournaments").document(tournamentId)

      // Step A: Atomically publish final leaderboard and lock tournament in IN_PROGRESS state
      val initialTourAndBoard =
        db.runTransaction { tx ->
            val snap = tx.get(tourRef)
            val tour =
              snap.toObject(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: error("Tournament not found")
            val board =
              if (tour.leaderboard.isNotEmpty()) {
                tour.leaderboard
              } else {
                TournamentScoringEngine.calculateCombinedLeaderboard(
                  mapConfigs = tour.mapConfigs,
                  prizePoolCoins = tour.prizePoolCoins,
                  paidWinnerUids = tour.paidWinnerUids.toSet(),
                )
              }
            require(board.isNotEmpty()) {
              "Enter scores for at least one map before publishing final tournament results"
            }

            if (!tour.resultsPublished) {
              tx.update(
                tourRef,
                mapOf(
                  "status" to TournamentStatus.COMPLETED.name,
                  "resultsPublished" to true,
                  "resultsPublishedAtMillis" to System.currentTimeMillis(),
                  "rewardDistributionStatus" to RewardDistributionStatus.IN_PROGRESS.name,
                  "leaderboard" to board.map { it.toFirestoreMap() },
                  "updatedAt" to FieldValue.serverTimestamp(),
                ),
              )
            }
            tour to board
          }
          .await()

      val tour = initialTourAndBoard.first
      val board = initialTourAndBoard.second
      val eligibleRealWinners =
        board.filter { it.rewardCoins > 0L && !it.playerUid.startsWith("bot_") }

      var newlyPaidCount = 0
      // Step B: Idempotent atomic transaction per winner (safe retry, zero duplicate credits)
      for (winner in eligibleRealWinners) {
        val txId = "tour_payout_${tournamentId}_${winner.playerUid}"
        val txRef = db.collection("coinTransactions").document(txId)
        val userRef = db.collection("users").document(winner.playerUid)

        val paidNow =
          db.runTransaction { tx ->
              val existingTxSnap = tx.get(txRef)
              val userSnap = tx.get(userRef)

              if (existingTxSnap.exists()) {
                return@runTransaction false
              }
              if (!userSnap.exists()) {
                return@runTransaction false
              }

              val curBal = userSnap.getLong("coinBalance") ?: 0L
              val curEarned = userSnap.getLong("totalEarnedCoins") ?: 0L
              val curWins = userSnap.getLong("wins") ?: 0L
              val newBal = curBal + winner.rewardCoins
              val userDisplayName =
                (userSnap.getString("displayName") ?: winner.playerName).ifBlank { "Winner" }.take(60)

              tx.update(
                userRef,
                mapOf(
                  "coinBalance" to newBal,
                  "totalEarnedCoins" to (curEarned + winner.rewardCoins),
                  "wins" to if (winner.rank == 1L) curWins + 1L else curWins,
                  "updatedAt" to FieldValue.serverTimestamp(),
                ),
              )
              tx.set(
                txRef,
                mapOf(
                  "userId" to winner.playerUid,
                  "userName" to userDisplayName,
                  "type" to TransactionType.TOURNAMENT_WIN.name,
                  "direction" to TransactionDirection.CREDIT.name,
                  "amount" to winner.rewardCoins,
                  "balanceAfter" to newBal,
                  "matchId" to "",
                  "tournamentId" to tournamentId,
                  "reason" to "Tournament Rank #${winner.rank} Reward: ${tour.title}".take(200),
                  "performedByUid" to adminUid,
                  "idempotencyKey" to txId,
                  "createdAt" to FieldValue.serverTimestamp(),
                ),
              )
              true
            }
            .await()

        if (paidNow) {
          newlyPaidCount += 1
        }
      }

      // Step C: Verify all reward transactions exist in Firestore before marking VERIFIED_COMPLETED
      val verificationResult =
        db.runTransaction { tx ->
            val tourSnap = tx.get(tourRef)
            val txSnaps =
              eligibleRealWinners.map { winner ->
                val txId = "tour_payout_${tournamentId}_${winner.playerUid}"
                winner to tx.get(db.collection("coinTransactions").document(txId))
              }
            val verifiedRealUids =
              txSnaps.filter { (_, snap) -> snap.exists() }.map { (w, _) -> w.playerUid }.toSet()

            val updatedBoard =
              board.map { entry ->
                val paid =
                  verifiedRealUids.contains(entry.playerUid) ||
                    (entry.playerUid.startsWith("bot_") && entry.rewardCoins > 0L)
                entry.copy(payoutCompleted = paid)
              }
            val allRealVerified =
              eligibleRealWinners.all { verifiedRealUids.contains(it.playerUid) }
            val finalStatus =
              if (allRealVerified) RewardDistributionStatus.VERIFIED_COMPLETED.name
              else RewardDistributionStatus.IN_PROGRESS.name
            val verifiedAt = if (allRealVerified) System.currentTimeMillis() else 0L

            if (tourSnap.exists()) {
              tx.update(
                tourRef,
                mapOf(
                  "status" to TournamentStatus.COMPLETED.name,
                  "resultsPublished" to true,
                  "leaderboard" to updatedBoard.map { it.toFirestoreMap() },
                  "paidWinnerUids" to verifiedRealUids.toList(),
                  "rewardDistributionStatus" to finalStatus,
                  "rewardVerifiedAtMillis" to verifiedAt,
                  "updatedAt" to FieldValue.serverTimestamp(),
                ),
              )
            }
            allRealVerified to updatedBoard
          }
          .await()

      val totalDistributed =
        verificationResult.second
          .filter { it.payoutCompleted && !it.playerUid.startsWith("bot_") }
          .sumOf { it.rewardCoins }

      Result.success(
        TournamentDistributionSummary(
          tournamentId = tournamentId,
          tournamentTitle = tour.title,
          totalCoinsDistributed = totalDistributed,
          newlyPaidCount = newlyPaidCount,
          verifiedCompleted = verificationResult.first,
          winners = verificationResult.second.filter { it.rewardCoins > 0L },
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  override fun observeEsportsTournaments(): Flow<List<EsportsTournament>> = flow {
    val uid = requireUserId()
    val path = "esportsTournaments"
    emitAll(
      db.collection("esportsTournaments")
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(
              EsportsTournament::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            .sortedWith(
              compareBy<EsportsTournament>(
                {
                  when (it.parsedStatus()) {
                    EsportsStatus.LIVE -> 0
                    EsportsStatus.UPCOMING -> 1
                    EsportsStatus.COMPLETED -> 2
                  }
                },
                { -(it.createdAt?.toDate()?.time ?: 0L) },
              )
            )
        }
        .catch { error ->
          val firestoreError = unwrapFirestoreException(error)
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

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
    val esportsId = "esp_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    val path = "esportsTournaments/$esportsId"
    return try {
      val adminUid = requireUserId()
      check(checkIsAdmin(adminUid)) { "Only Admin can create Esports tournaments" }
      val cleanTournamentName = tournamentName.trim().take(80)
      val cleanTeam1 = team1Name.trim().take(50)
      val cleanTeam2 = team2Name.trim().take(50)
      val cleanMap = selectedMap.trim().take(40)
      val cleanDate = matchDate.trim().take(40)
      val cleanTime = matchTime.trim().take(40)
      val cleanEntry = entryDetails.trim().ifBlank { "Invite Only" }.take(100)
      val cleanPrize = prizePool.trim().take(60)
      require(cleanTournamentName.length >= 2) { "Tournament Name must be at least 2 characters" }
      require(cleanTeam1.length >= 2 && cleanTeam2.length >= 2) { "Team names must be at least 2 characters" }
      require(cleanMap.length >= 2) { "Please select a map" }
      require(cleanDate.length >= 2 && cleanTime.length >= 2) { "Match Date and Time are required" }
      require(cleanPrize.isNotEmpty()) { "Prize Pool is required" }

      val safeFormat = EsportsMatchFormat.fromRaw(matchFormat).name
      val safeStatus = EsportsStatus.fromRaw(status).name
      val safeLogo1 = team1Logo.trim().ifBlank { "crest:phoenix" }.take(35000)
      val safeLogo2 = team2Logo.trim().ifBlank { "crest:wolf" }.take(35000)

      db.collection("esportsTournaments")
        .document(esportsId)
        .set(
          mapOf(
            "tournamentName" to cleanTournamentName,
            "team1Name" to cleanTeam1,
            "team2Name" to cleanTeam2,
            "team1Logo" to safeLogo1,
            "team2Logo" to safeLogo2,
            "matchFormat" to safeFormat,
            "selectedMap" to cleanMap,
            "matchDate" to cleanDate,
            "matchTime" to cleanTime,
            "entryDetails" to cleanEntry,
            "prizePool" to cleanPrize,
            "status" to safeStatus,
            "team1Score" to 0L,
            "team2Score" to 0L,
            "winnerTeamName" to "",
            "resultsPublished" to false,
            "createdByUid" to adminUid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()

      Result.success(esportsId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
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
    val path = "esportsTournaments/$esportsId"
    return try {
      val adminUid = requireUserId()
      check(checkIsAdmin(adminUid)) { "Only Admin can edit Esports tournaments" }
      require(esportsId.isNotBlank()) { "Esports tournament ID required" }
      val cleanTournamentName = tournamentName.trim().take(80)
      val cleanTeam1 = team1Name.trim().take(50)
      val cleanTeam2 = team2Name.trim().take(50)
      val cleanMap = selectedMap.trim().take(40)
      val cleanDate = matchDate.trim().take(40)
      val cleanTime = matchTime.trim().take(40)
      val cleanEntry = entryDetails.trim().ifBlank { "Invite Only" }.take(100)
      val cleanPrize = prizePool.trim().take(60)
      require(cleanTournamentName.length >= 2) { "Tournament Name must be at least 2 characters" }
      require(cleanTeam1.length >= 2 && cleanTeam2.length >= 2) { "Team names must be at least 2 characters" }
      require(cleanMap.length >= 2) { "Please select a map" }
      require(cleanDate.length >= 2 && cleanTime.length >= 2) { "Match Date and Time are required" }
      require(cleanPrize.isNotEmpty()) { "Prize Pool is required" }

      val safeFormat = EsportsMatchFormat.fromRaw(matchFormat).name
      val safeStatus = EsportsStatus.fromRaw(status).name
      val safeLogo1 = team1Logo.trim().ifBlank { "crest:phoenix" }.take(35000)
      val safeLogo2 = team2Logo.trim().ifBlank { "crest:wolf" }.take(35000)

      db.collection("esportsTournaments")
        .document(esportsId)
        .update(
          mapOf(
            "tournamentName" to cleanTournamentName,
            "team1Name" to cleanTeam1,
            "team2Name" to cleanTeam2,
            "team1Logo" to safeLogo1,
            "team2Logo" to safeLogo2,
            "matchFormat" to safeFormat,
            "selectedMap" to cleanMap,
            "matchDate" to cleanDate,
            "matchTime" to cleanTime,
            "entryDetails" to cleanEntry,
            "prizePool" to cleanPrize,
            "status" to safeStatus,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  override suspend fun adminUpdateEsportsStatus(
    esportsId: String,
    status: String,
  ): Result<Unit> {
    val path = "esportsTournaments/$esportsId"
    return try {
      val adminUid = requireUserId()
      check(checkIsAdmin(adminUid)) { "Only Admin can update Esports match status" }
      require(esportsId.isNotBlank()) { "Esports tournament ID required" }

      val safeStatus = EsportsStatus.fromRaw(status).name
      db.collection("esportsTournaments")
        .document(esportsId)
        .update(
          mapOf(
            "status" to safeStatus,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  override suspend fun adminPublishEsportsResults(
    esportsId: String,
    team1Score: Long,
    team2Score: Long,
    winnerTeamName: String,
    publishFinal: Boolean,
  ): Result<Unit> {
    val path = "esportsTournaments/$esportsId"
    return try {
      val adminUid = requireUserId()
      check(checkIsAdmin(adminUid)) { "Only Admin can enter Esports scores and publish results" }
      require(esportsId.isNotBlank()) { "Esports tournament ID required" }
      require(team1Score in 0L..1000L && team2Score in 0L..1000L) {
        "Scores must be between 0 and 1000"
      }
      val cleanWinner = winnerTeamName.trim().take(50)
      if (publishFinal) {
        require(cleanWinner.isNotEmpty()) { "Select or enter the winning team before publishing results" }
      }

      val updates =
        mutableMapOf<String, Any>(
          "team1Score" to team1Score,
          "team2Score" to team2Score,
          "winnerTeamName" to cleanWinner,
          "resultsPublished" to publishFinal,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      if (publishFinal) {
        updates["status"] = EsportsStatus.COMPLETED.name
      }

      db.collection("esportsTournaments")
        .document(esportsId)
        .update(updates)
        .await()

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  override suspend fun adminDeleteEsportsTournament(esportsId: String): Result<Unit> {
    val path = "esportsTournaments/$esportsId"
    return try {
      val adminUid = requireUserId()
      check(checkIsAdmin(adminUid)) { "Only Admin can delete Esports tournaments" }
      require(esportsId.isNotBlank()) { "Esports tournament ID required" }

      db.collection("esportsTournaments").document(esportsId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  private fun TournamentMapConfig.toFirestoreMap(): Map<String, Any> =
    mapOf(
      "mapName" to mapName,
      "orderIndex" to orderIndex,
      "roomId" to roomId,
      "roomPassword" to roomPassword,
      "resultsEntered" to resultsEntered,
      "entries" to entries.map { it.toFirestoreMap() },
    )

  private fun MapPlayerScore.toFirestoreMap(): Map<String, Any> =
    mapOf(
      "playerUid" to playerUid,
      "playerName" to playerName,
      "placement" to placement,
      "kills" to kills,
      "points" to points,
    )

  private fun TournamentLeaderboardEntry.toFirestoreMap(): Map<String, Any> =
    mapOf(
      "rank" to rank,
      "playerUid" to playerUid,
      "playerName" to playerName,
      "totalKills" to totalKills,
      "totalPoints" to totalPoints,
      "rewardCoins" to rewardCoins,
      "payoutCompleted" to payoutCompleted,
    )

  companion object {
    const val BOOTSTRAP_ADMIN_EMAIL = "adevasanta16@gmail.com"
    const val WELCOME_COINS = 25L
  }
}
