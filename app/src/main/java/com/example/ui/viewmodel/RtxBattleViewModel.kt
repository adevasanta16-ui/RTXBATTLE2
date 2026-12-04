package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.unwrapFirestoreException
import com.example.data.model.CoinTransaction
import com.example.data.model.EsportsTournament
import com.example.data.model.MapPlayerScore
import com.example.data.model.MatchStatus
import com.example.data.model.PayoutOutcome
import com.example.data.model.RewardDistributionStatus
import com.example.data.model.Tournament
import com.example.data.model.TournamentMapConfig
import com.example.data.model.TournamentMatch
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.repository.TournamentDataSource
import com.example.domain.AutoResultScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@OptIn(ExperimentalCoroutinesApi::class)
class RtxBattleViewModel(
  private val repository: TournamentDataSource,
  private val currentUserId: String,
  private val initialDisplayName: String,
  private val initialEmail: String,
  private val initialPhotoUrl: String?,
  private val isEmailVerified: Boolean,
  private val clockMillis: () -> Long = { System.currentTimeMillis() },
  private val enableBackgroundTicker: Boolean = true,
) : ViewModel() {

  private val _isAdmin = MutableStateFlow(false)
  val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

  private val _feedbackMessage = MutableStateFlow<String?>(null)
  val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _nowMillis = MutableStateFlow(clockMillis())
  val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

  private val _recentWinnerNotification = MutableStateFlow<CoinTransaction?>(null)
  val recentWinnerNotification: StateFlow<CoinTransaction?> =
    _recentWinnerNotification.asStateFlow()

  private val _welcomeBonusNotification = MutableStateFlow(false)
  val welcomeBonusNotification: StateFlow<Boolean> = _welcomeBonusNotification.asStateFlow()

  private var initializedWinBaseline = false
  private val seenWinTxIds = mutableSetOf<String>()
  private val distributionMutex = Mutex()
  private val inFlightTournamentDistributions = mutableSetOf<String>()

  private val autoResultScheduler =
    AutoResultScheduler(
      publishAction = { matchId -> repository.publishMatchResultAndPayWinner(matchId) },
      clockMillis = clockMillis,
    )

  val profileState: StateFlow<UiState<UserProfile?>> =
    repository
      .observeUserProfile(currentUserId)
      .toUiState("Failed to load player profile")
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val tournamentsState: StateFlow<UiState<List<Tournament>>> =
    repository
      .observeTournaments()
      .toUiState("Failed to load tournaments")
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val matchesState: StateFlow<UiState<List<TournamentMatch>>> =
    repository
      .observeMatches()
      .toUiState("Failed to load matches")
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val userTransactionsState: StateFlow<UiState<List<CoinTransaction>>> =
    repository
      .observeUserTransactions(currentUserId)
      .toUiState("Failed to load coin history")
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val allPlayersState: StateFlow<UiState<List<UserProfile>>> =
    _isAdmin
      .flatMapLatest { admin ->
        if (admin) {
          repository.observeAllPlayers().toUiState("Failed to load players")
        } else {
          flowOf(UiState.Success(emptyList()))
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val allTransactionsState: StateFlow<UiState<List<CoinTransaction>>> =
    _isAdmin
      .flatMapLatest { admin ->
        if (admin) {
          repository.observeAllTransactions().toUiState("Failed to load transaction ledger")
        } else {
          flowOf(UiState.Success(emptyList()))
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val adminTournamentsState: StateFlow<UiState<List<Tournament>>> =
    _isAdmin
      .flatMapLatest { admin ->
        if (admin) {
          repository.observeAdminTournaments().toUiState("Failed to load admin tournaments")
        } else {
          flowOf(UiState.Success(emptyList()))
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val esportsTournamentsState: StateFlow<UiState<List<EsportsTournament>>> =
    repository
      .observeEsportsTournaments()
      .toUiState("Failed to load esports matches")
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  init {
    bootstrapSession()
    observeAndAutoPublishMatches()
    observeWinnerNotifications()
    observePendingTournamentDistributions()
  }

  private fun bootstrapSession() {
    viewModelScope.launch {
      val adminStatus = repository.checkIsAdmin(currentUserId)
      _isAdmin.value = adminStatus

      val profileResult =
        repository.ensureUserProfile(
          userId = currentUserId,
          displayName = initialDisplayName,
          email = initialEmail,
          photoUrl = initialPhotoUrl,
          isEmailVerified = isEmailVerified,
        )
      profileResult.onSuccess { outcome ->
        if (outcome.profile.parsedRole() == UserRole.ADMIN) {
          _isAdmin.value = true
        }
        if (outcome.welcomeBonusGranted) {
          _welcomeBonusNotification.value = true
        }
      }
      profileResult.onFailure { err ->
        _feedbackMessage.value = err.localizedMessage ?: "Failed to initialize player profile"
      }
    }
  }

  private fun observeAndAutoPublishMatches() {
    if (enableBackgroundTicker) {
      viewModelScope.launch {
        while (isActive) {
          delay(1000L)
          _nowMillis.value = clockMillis()
        }
      }
    }

    viewModelScope.launch {
      combine(matchesState, _nowMillis) { state, _ -> state }
        .collect { state ->
          if (state is UiState.Success) {
            val pending =
              state.data.filter { it.parsedStatus() == MatchStatus.ENDED_PENDING_RESULT }
            if (pending.isNotEmpty()) {
              processDueAutoPublishes(pending)
            }
          }
        }
    }
  }

  private fun observeWinnerNotifications() {
    viewModelScope.launch {
      userTransactionsState.collect { state ->
        if (state !is UiState.Success) return@collect
        val winTransactions =
          state.data.filter {
            val t = it.parsedType()
            t == TransactionType.TOURNAMENT_WIN || t == TransactionType.MATCH_WIN
          }
        if (!initializedWinBaseline) {
          val now = clockMillis()
          val freshRecent =
            winTransactions.firstOrNull { tx ->
              val createdMs = tx.createdAt?.toDate()?.time ?: 0L
              createdMs > 0L && (now - createdMs) in 0L..120_000L
            }
          winTransactions.forEach { seenWinTxIds.add(it.id) }
          initializedWinBaseline = true
          if (freshRecent != null) {
            _recentWinnerNotification.value = freshRecent
          }
          return@collect
        }

        val newestUnseen = winTransactions.firstOrNull { tx -> seenWinTxIds.add(tx.id) }
        if (newestUnseen != null) {
          _recentWinnerNotification.value = newestUnseen
        }
      }
    }
  }

  private fun observePendingTournamentDistributions() {
    viewModelScope.launch {
      combine(adminTournamentsState, _isAdmin) { state, admin -> state to admin }
        .collect { (state, admin) ->
          if (!admin || state !is UiState.Success) return@collect
          val pending =
            state.data.filter {
              it.resultsPublished &&
                it.parsedRewardStatus() == RewardDistributionStatus.IN_PROGRESS
            }
          pending.forEach { tournament ->
            val shouldRun =
              distributionMutex.withLock {
                inFlightTournamentDistributions.add(tournament.id)
              }
            if (shouldRun) {
              launch {
                try {
                  repository.adminPublishFinalResultsAndDistributeRewards(tournament.id)
                } finally {
                  distributionMutex.withLock {
                    inFlightTournamentDistributions.remove(tournament.id)
                  }
                }
              }
            }
          }
        }
    }
  }

  suspend fun processDueAutoPublishes(matches: List<TournamentMatch>) {
    val outcomes = autoResultScheduler.processDueMatches(matches)
    outcomes.forEach { result ->
      result.onSuccess { outcome ->
        if (outcome is PayoutOutcome.Paid) {
          _feedbackMessage.value =
            "Result auto-published! +${outcome.coins} coins transferred to ${outcome.winnerName}"
        }
      }
      result.onFailure { err ->
        Log.w(TAG, "Auto-publish attempt failed: ${err.message}", err)
      }
    }
  }

  fun tickClockOnce() {
    _nowMillis.value = clockMillis()
  }

  fun joinTournament(tournamentId: String) {
    runAction {
      repository.joinTournament(tournamentId, currentUserId).onSuccess {
        _feedbackMessage.value = "Joined tournament! Check room details & Matches tab."
      }
    }
  }

  fun createQuickMatch(
    opponentName: String,
    gameTitle: String,
    entryFeeCoins: Long,
    prizeCoins: Long,
    autoPublishDelaySeconds: Long,
  ) {
    runAction {
      val currentName =
        (profileState.value as? UiState.Success)?.data?.displayName?.ifBlank { initialDisplayName }
          ?: initialDisplayName
      repository
        .createQuickMatch(
          player1Uid = currentUserId,
          player1Name = currentName,
          opponentName = opponentName,
          gameTitle = gameTitle,
          entryFeeCoins = entryFeeCoins,
          prizeCoins = prizeCoins,
          autoPublishDelaySeconds = autoPublishDelaySeconds,
        )
        .onSuccess {
          _feedbackMessage.value =
            "Match started! End the match to trigger ${autoPublishDelaySeconds}s auto-result & payout."
        }
    }
  }

  fun endMatch(matchId: String, player1Score: Long, player2Score: Long) {
    runAction {
      repository.endMatch(matchId, player1Score, player2Score).onSuccess {
        _feedbackMessage.value =
          "Match ended! Results will auto-publish and award winner coins within 1 minute."
      }
    }
  }

  fun publishMatchResultNow(matchId: String) {
    runAction {
      repository.publishMatchResultAndPayWinner(matchId).onSuccess { outcome ->
        _feedbackMessage.value =
          when (outcome) {
            is PayoutOutcome.Paid ->
              "Result published! +${outcome.coins} coins transferred to ${outcome.winnerName}."
            is PayoutOutcome.AlreadyProcessed ->
              "Result already published and coins transferred (duplicate blocked)."
          }
      }
    }
  }

  fun updateProfile(displayName: String, gamerTag: String) {
    runAction {
      repository.updatePlayerProfile(currentUserId, displayName, gamerTag).onSuccess {
        _feedbackMessage.value = "Player profile updated."
      }
    }
  }

  fun adminAdjustCoins(targetUserId: String, amount: Long, isCredit: Boolean, reason: String) {
    runAction {
      repository.adminAdjustCoins(targetUserId, amount, isCredit, reason).onSuccess { newBal ->
        val verb = if (isCredit) "Added $amount" else "Deducted $amount"
        _feedbackMessage.value = "$verb coins. New player balance: $newBal"
      }
    }
  }

  fun adminVerifyMatch(matchId: String, note: String) {
    runAction {
      repository.adminVerifyMatchResult(matchId, note).onSuccess {
        _feedbackMessage.value = "Match result verified by Admin."
      }
    }
  }

  fun adminCorrectMatch(
    matchId: String,
    player1Score: Long,
    player2Score: Long,
    winnerUid: String,
    note: String,
  ) {
    runAction {
      repository
        .adminCorrectMatchResult(matchId, player1Score, player2Score, winnerUid, note)
        .onSuccess {
          _feedbackMessage.value = "Match result corrected and coin payouts reconciled."
        }
    }
  }

  fun adminCreateTournament(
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
  ) {
    runAction {
      repository
        .adminCreateTournament(
          title = title,
          gameTitle = gameTitle,
          mode = mode,
          selectedMaps = selectedMaps,
          mapConfigs = mapConfigs,
          entryFeeCoins = entryFeeCoins,
          prizePoolCoins = prizePoolCoins,
          maxPlayers = maxPlayers,
          autoPublishSeconds = autoPublishSeconds,
          publishImmediately = publishImmediately,
        )
        .onSuccess {
          val stateLabel = if (publishImmediately) "created & published" else "saved as unpublished draft"
          _feedbackMessage.value =
            "Tournament '$title' ($mode, ${selectedMaps.size} maps) $stateLabel!"
        }
    }
  }

  fun adminUpdateTournamentDetails(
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
  ) {
    runAction {
      repository
        .adminUpdateTournamentDetails(
          tournamentId = tournamentId,
          title = title,
          gameTitle = gameTitle,
          mode = mode,
          selectedMaps = selectedMaps,
          mapConfigs = mapConfigs,
          entryFeeCoins = entryFeeCoins,
          prizePoolCoins = prizePoolCoins,
          maxPlayers = maxPlayers,
          autoPublishSeconds = autoPublishSeconds,
        )
        .onSuccess {
          _feedbackMessage.value = "Tournament '$title' updated."
        }
    }
  }

  fun adminSetTournamentPublished(tournamentId: String, published: Boolean) {
    runAction {
      repository.adminSetTournamentPublished(tournamentId, published).onSuccess {
        _feedbackMessage.value =
          if (published) "Tournament published and now visible to players."
          else "Tournament unpublished and hidden from players."
      }
    }
  }

  fun adminDeleteTournament(tournamentId: String) {
    runAction {
      repository.adminDeleteTournament(tournamentId).onSuccess {
        _feedbackMessage.value = "Tournament deleted."
      }
    }
  }

  fun adminCreateEsportsTournament(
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
  ) {
    runAction {
      repository
        .adminCreateEsportsTournament(
          tournamentName = tournamentName,
          team1Name = team1Name,
          team2Name = team2Name,
          team1Logo = team1Logo,
          team2Logo = team2Logo,
          matchFormat = matchFormat,
          selectedMap = selectedMap,
          matchDate = matchDate,
          matchTime = matchTime,
          entryDetails = entryDetails,
          prizePool = prizePool,
          status = status,
        )
        .onSuccess {
          _feedbackMessage.value = "Esports match '$team1Name vs $team2Name' created!"
        }
    }
  }

  fun adminUpdateEsportsTournament(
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
  ) {
    runAction {
      repository
        .adminUpdateEsportsTournament(
          esportsId = esportsId,
          tournamentName = tournamentName,
          team1Name = team1Name,
          team2Name = team2Name,
          team1Logo = team1Logo,
          team2Logo = team2Logo,
          matchFormat = matchFormat,
          selectedMap = selectedMap,
          matchDate = matchDate,
          matchTime = matchTime,
          entryDetails = entryDetails,
          prizePool = prizePool,
          status = status,
        )
        .onSuccess {
          _feedbackMessage.value = "Esports match updated!"
        }
    }
  }

  fun adminUpdateEsportsStatus(esportsId: String, status: String) {
    runAction {
      repository.adminUpdateEsportsStatus(esportsId, status).onSuccess {
        _feedbackMessage.value = "Esports match status updated to $status."
      }
    }
  }

  fun adminPublishEsportsResults(
    esportsId: String,
    team1Score: Long,
    team2Score: Long,
    winnerTeamName: String,
    publishFinal: Boolean,
  ) {
    runAction {
      repository
        .adminPublishEsportsResults(
          esportsId = esportsId,
          team1Score = team1Score,
          team2Score = team2Score,
          winnerTeamName = winnerTeamName,
          publishFinal = publishFinal,
        )
        .onSuccess {
          _feedbackMessage.value =
            if (publishFinal) "Esports results published! Winner: $winnerTeamName"
            else "Esports scores saved."
        }
    }
  }

  fun adminDeleteEsportsTournament(esportsId: String) {
    runAction {
      repository.adminDeleteEsportsTournament(esportsId).onSuccess {
        _feedbackMessage.value = "Esports match deleted."
      }
    }
  }

  fun adminUpdateTournamentMapsAndRooms(
    tournamentId: String,
    mapConfigs: List<TournamentMapConfig>,
  ) {
    runAction {
      repository.adminUpdateTournamentMapsAndRooms(tournamentId, mapConfigs).onSuccess {
        _feedbackMessage.value = "Map order & Room ID/Passwords saved."
      }
    }
  }

  fun adminSaveMapResults(
    tournamentId: String,
    mapIndex: Int,
    entries: List<MapPlayerScore>,
  ) {
    runAction {
      repository.adminSaveMapResults(tournamentId, mapIndex, entries).onSuccess {
        _feedbackMessage.value = "Map #${mapIndex + 1} results saved & leaderboard updated."
      }
    }
  }

  fun adminPublishFinalResultsAndDistributeRewards(tournamentId: String) {
    runAction {
      repository.adminPublishFinalResultsAndDistributeRewards(tournamentId).onSuccess { summary ->
        val statusText =
          if (summary.verifiedCompleted) {
            "Verified! ${summary.totalCoinsDistributed} coins distributed to ${summary.winners.size} winner(s)."
          } else {
            "Distribution in progress (${summary.newlyPaidCount} paid). Tap Retry to finish verification."
          }
        _feedbackMessage.value = "${summary.tournamentTitle}: $statusText"
      }
    }
  }

  fun dismissWelcomeBonusNotification() {
    _welcomeBonusNotification.value = false
  }

  fun dismissWinnerNotification() {
    _recentWinnerNotification.value = null
  }

  fun dismissFeedback() {
    _feedbackMessage.value = null
  }

  private fun runAction(block: suspend () -> Result<*>) {
    viewModelScope.launch {
      _isBusy.value = true
      try {
        val result = block()
        result.onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Operation failed"
        }
      } finally {
        _isBusy.value = false
      }
    }
  }

  private fun <T> Flow<T>.toUiState(fallbackMessage: String): Flow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = unwrapFirestoreException(error)
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, fallbackMessage, rootError)
        emit(UiState.Error(rootError.message ?: fallbackMessage))
      }

  private companion object {
    const val TAG = "RtxBattleVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}

