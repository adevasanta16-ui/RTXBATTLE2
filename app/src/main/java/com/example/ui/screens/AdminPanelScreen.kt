package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CoinTransaction
import com.example.data.model.EsportsTournament
import com.example.data.model.MapPlayerScore
import com.example.data.model.MatchStatus
import com.example.data.model.Tournament
import com.example.data.model.TournamentMapConfig
import com.example.data.model.TournamentMatch
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.StatusBadge
import com.example.ui.components.TransactionRowCard

@Composable
fun AdminPanelScreen(
  playersState: UiState<List<UserProfile>>,
  tournamentsState: UiState<List<Tournament>>,
  esportsState: UiState<List<EsportsTournament>>,
  matchesState: UiState<List<TournamentMatch>>,
  transactionsState: UiState<List<CoinTransaction>>,
  isBusy: Boolean,
  onAdjustCoins: (targetUserId: String, amount: Long, isCredit: Boolean, reason: String) -> Unit,
  onVerifyMatch: (matchId: String, note: String) -> Unit,
  onCorrectMatch:
    (
      matchId: String,
      p1Score: Long,
      p2Score: Long,
      winnerUid: String,
      note: String,
    ) -> Unit,
  onCreateTournament:
    (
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
    ) -> Unit,
  onUpdateTournamentDetails:
    (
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
    ) -> Unit,
  onSetTournamentPublished: (tournamentId: String, published: Boolean) -> Unit,
  onDeleteTournament: (tournamentId: String) -> Unit,
  onUpdateTournamentMapsAndRooms: (tournamentId: String, mapConfigs: List<TournamentMapConfig>) -> Unit,
  onSaveMapResults: (tournamentId: String, mapIndex: Int, entries: List<MapPlayerScore>) -> Unit,
  onPublishTournamentResults: (tournamentId: String) -> Unit,
  onCreateEsports:
    (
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
    ) -> Unit,
  onUpdateEsports:
    (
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
    ) -> Unit,
  onUpdateEsportsStatus: (esportsId: String, status: String) -> Unit,
  onPublishEsportsScores:
    (
      esportsId: String,
      team1Score: Long,
      team2Score: Long,
      winnerTeamName: String,
      publishFinal: Boolean,
    ) -> Unit,
  onDeleteEsports: (esportsId: String) -> Unit,
) {
  var selectedSubTab by remember { mutableIntStateOf(0) }
  val subTabs = listOf("Coins", "Results", "Esports", "History", "Create")

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Rounded.AdminPanelSettings,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(26.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Column {
        Text(
          text = "RTXBATTLE Admin Console",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        )
        Text(
          text = "Coins, tournaments, Esports, & verification",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    ScrollableTabRow(selectedTabIndex = selectedSubTab, edgePadding = 8.dp) {
      subTabs.forEachIndexed { index, label ->
        Tab(
          selected = selectedSubTab == index,
          onClick = { selectedSubTab = index },
          text = { Text(label) },
          modifier = Modifier.testTag("admin_tab_${label.lowercase()}"),
        )
      }
    }

    when (selectedSubTab) {
      0 ->
        AdminCoinsTab(
          playersState = playersState,
          isBusy = isBusy,
          onAdjustCoins = onAdjustCoins,
        )
      1 ->
        AdminResultsTab(
          playersState = playersState,
          tournamentsState = tournamentsState,
          matchesState = matchesState,
          isBusy = isBusy,
          onVerifyMatch = onVerifyMatch,
          onCorrectMatch = onCorrectMatch,
          onUpdateTournamentDetails = onUpdateTournamentDetails,
          onSetTournamentPublished = onSetTournamentPublished,
          onDeleteTournament = onDeleteTournament,
          onUpdateTournamentMapsAndRooms = onUpdateTournamentMapsAndRooms,
          onSaveMapResults = onSaveMapResults,
          onPublishTournamentResults = onPublishTournamentResults,
        )
      2 ->
        AdminEsportsTab(
          esportsState = esportsState,
          isBusy = isBusy,
          onCreateEsports = onCreateEsports,
          onUpdateEsports = onUpdateEsports,
          onUpdateStatus = onUpdateEsportsStatus,
          onPublishScores = onPublishEsportsScores,
          onDeleteEsports = onDeleteEsports,
        )
      3 -> AdminTransactionsTab(transactionsState = transactionsState)
      4 ->
        AdminCreateTournamentTab(
          isBusy = isBusy,
          onCreateTournament = onCreateTournament,
        )
    }
  }
}

@Composable
private fun AdminCoinsTab(
  playersState: UiState<List<UserProfile>>,
  isBusy: Boolean,
  onAdjustCoins: (targetUserId: String, amount: Long, isCredit: Boolean, reason: String) -> Unit,
) {
  var coinActionTarget by remember { mutableStateOf<Pair<UserProfile, Boolean>?>(null) }
  var searchQuery by remember { mutableStateOf("") }

  Column(modifier = Modifier.fillMaxSize()) {
    OutlinedTextField(
      value = searchQuery,
      onValueChange = { searchQuery = it },
      label = { Text("Search players by name, tag, or email") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().padding(16.dp).testTag("admin_player_search"),
    )

    when (playersState) {
      is UiState.Loading -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      }
      is UiState.Error -> {
        Text(
          text = playersState.message,
          color = MaterialTheme.colorScheme.error,
          modifier = Modifier.padding(16.dp),
        )
      }
      is UiState.Success -> {
        val filtered =
          playersState.data.filter { player ->
            val q = searchQuery.trim()
            q.isEmpty() ||
              player.displayName.contains(q, ignoreCase = true) ||
              player.gamerTag.contains(q, ignoreCase = true) ||
              player.email.contains(q, ignoreCase = true)
          }

        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(filtered, key = { it.userId }) { player ->
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              shape = RoundedCornerShape(16.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
              modifier = Modifier.fillMaxWidth().testTag("admin_player_card_${player.userId}"),
            ) {
              Column(modifier = Modifier.padding(14.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = player.displayName,
                      style =
                        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                      text = "@${player.gamerTag} • ${player.email}",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                      imageVector = Icons.Rounded.MonetizationOn,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.secondary,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                      text = "${player.coinBalance}",
                      style =
                        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                      color = MaterialTheme.colorScheme.secondary,
                      modifier = Modifier.testTag("admin_balance_${player.userId}"),
                    )
                  }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Button(
                    onClick = { coinActionTarget = player to true },
                    enabled = !isBusy,
                    colors =
                      ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary,
                      ),
                    shape = RoundedCornerShape(12.dp),
                    modifier =
                      Modifier.weight(1f)
                        .height(48.dp)
                        .testTag("admin_add_coins_${player.userId}"),
                  ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Coins")
                  }
                  OutlinedButton(
                    onClick = { coinActionTarget = player to false },
                    enabled = !isBusy && player.coinBalance > 0L,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                    modifier =
                      Modifier.weight(1f)
                        .height(48.dp)
                        .testTag("admin_deduct_coins_${player.userId}"),
                  ) {
                    Icon(
                      Icons.Rounded.Remove,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.error,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Deduct", color = MaterialTheme.colorScheme.error)
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  coinActionTarget?.let { (player, isCredit) ->
    AdminCoinAdjustDialog(
      player = player,
      isCredit = isCredit,
      onDismiss = { coinActionTarget = null },
      onConfirm = { amount, reason ->
        coinActionTarget = null
        onAdjustCoins(player.userId, amount, isCredit, reason)
      },
    )
  }
}

@Composable
private fun AdminResultsTab(
  playersState: UiState<List<UserProfile>>,
  tournamentsState: UiState<List<Tournament>>,
  matchesState: UiState<List<TournamentMatch>>,
  isBusy: Boolean,
  onVerifyMatch: (matchId: String, note: String) -> Unit,
  onCorrectMatch:
    (
      matchId: String,
      p1Score: Long,
      p2Score: Long,
      winnerUid: String,
      note: String,
    ) -> Unit,
  onUpdateTournamentDetails:
    (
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
    ) -> Unit,
  onSetTournamentPublished: (tournamentId: String, published: Boolean) -> Unit,
  onDeleteTournament: (tournamentId: String) -> Unit,
  onUpdateTournamentMapsAndRooms: (tournamentId: String, mapConfigs: List<TournamentMapConfig>) -> Unit,
  onSaveMapResults: (tournamentId: String, mapIndex: Int, entries: List<MapPlayerScore>) -> Unit,
  onPublishTournamentResults: (tournamentId: String) -> Unit,
) {
  var matchToCorrect by remember { mutableStateOf<TournamentMatch?>(null) }
  var tourForMaps by remember { mutableStateOf<Tournament?>(null) }
  var tourForScores by remember { mutableStateOf<Tournament?>(null) }
  var tourToEdit by remember { mutableStateOf<Tournament?>(null) }
  var tourToDelete by remember { mutableStateOf<Tournament?>(null) }
  val playersList = (playersState as? UiState.Success)?.data ?: emptyList()

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Text(
        text = "Multi-Map Tournaments & Coin Rewards",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
      )
    }

    when (tournamentsState) {
      is UiState.Loading -> {
        item {
          Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }
      }
      is UiState.Error -> {
        item {
          Text(text = tournamentsState.message, color = MaterialTheme.colorScheme.error)
        }
      }
      is UiState.Success -> {
        if (tournamentsState.data.isEmpty()) {
          item {
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "No tournaments created yet. Open the Create tab to add a tournament.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        } else {
          items(tournamentsState.data, key = { "tour_${it.id}" }) { tournament ->
            AdminTournamentManagerCard(
              tournament = tournament,
              isBusy = isBusy,
              onManageMapsAndRooms = { tourForMaps = tournament },
              onEnterMapResults = { tourForScores = tournament },
              onPublishFinalAndDistribute = { onPublishTournamentResults(tournament.id) },
              onEditTournament = { tourToEdit = tournament },
              onTogglePublish = { onSetTournamentPublished(tournament.id, !tournament.publicListing) },
              onDeleteTournament = { tourToDelete = tournament },
            )
          }
        }
      }
    }

    item {
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "1v1 Match Verification & Score Correction",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.secondary,
      )
    }

    when (matchesState) {
      is UiState.Loading -> {
        item {
          Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }
      }
      is UiState.Error -> {
        item {
          Text(
            text = matchesState.message,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
      is UiState.Success -> {
        items(matchesState.data, key = { "match_${it.id}" }) { match ->
          val status = match.parsedStatus()
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = match.tournamentTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  )
                  Text(
                    text =
                      "${match.player1Name} (${match.player1Score}) vs ${match.player2Name} (${match.player2Score})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                StatusBadge(
                  label = status.name,
                  containerColor = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.primary,
                )
              }

              if (match.winnerName.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text =
                    "Winner: ${match.winnerName} • Payout: ${
                      if (match.payoutProcessed) "${match.paidCoins} Coins Paid" else "Pending"
                    }",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.secondary,
                )
              }

              Spacer(modifier = Modifier.height(10.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                if (status == MatchStatus.RESULT_PUBLISHED) {
                  Button(
                    onClick = { onVerifyMatch(match.id, "Verified by Admin") },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier =
                      Modifier.weight(1f)
                        .height(48.dp)
                        .testTag("admin_verify_${match.id}"),
                  ) {
                    Icon(
                      Icons.Rounded.Verified,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Verify")
                  }
                }
                OutlinedButton(
                  onClick = { matchToCorrect = match },
                  enabled = !isBusy,
                  shape = RoundedCornerShape(12.dp),
                  modifier =
                    Modifier.weight(1f)
                      .height(48.dp)
                      .testTag("admin_correct_${match.id}"),
                ) {
                  Icon(
                    Icons.Rounded.EditNote,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Correct Result")
                }
              }
            }
          }
        }
      }
    }
  }

  tourForMaps?.let { tour ->
    ManageMapsAndRoomsDialog(
      tournament = tour,
      onDismiss = { tourForMaps = null },
      onSave = { updated ->
        tourForMaps = null
        onUpdateTournamentMapsAndRooms(tour.id, updated)
      },
    )
  }

  tourForScores?.let { tour ->
    val liveTour =
      (tournamentsState as? UiState.Success)?.data?.firstOrNull { it.id == tour.id } ?: tour
    EnterMapResultsDialog(
      tournament = liveTour,
      allPlayers = playersList,
      onDismiss = { tourForScores = null },
      onSaveMapResults = { mapIdx, entries ->
        onSaveMapResults(liveTour.id, mapIdx, entries)
      },
    )
  }

  matchToCorrect?.let { match ->
    CorrectResultDialog(
      match = match,
      onDismiss = { matchToCorrect = null },
      onConfirm = { p1, p2, winnerUid, note ->
        matchToCorrect = null
        onCorrectMatch(match.id, p1, p2, winnerUid, note)
      },
    )
  }

  tourToEdit?.let { tour ->
    EditTournamentDialog(
      tournament = tour,
      onDismiss = { tourToEdit = null },
      onSave = { title, game, mode, maps, mapConfigs, entry, prize, maxP, autoDelay ->
        tourToEdit = null
        onUpdateTournamentDetails(
          tour.id,
          title,
          game,
          mode,
          maps,
          mapConfigs,
          entry,
          prize,
          maxP,
          autoDelay,
        )
      },
    )
  }

  tourToDelete?.let { tour ->
    AlertDialog(
      onDismissRequest = { tourToDelete = null },
      title = { Text("Delete Tournament?") },
      text = {
        Text(
          "Are you sure you want to permanently delete '${tour.title}'? Deleted tournaments immediately disappear from the player app."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            tourToDelete = null
            onDeleteTournament(tour.id)
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          modifier = Modifier.testTag("confirm_delete_tour_button"),
        ) {
          Text("Delete")
        }
      },
      dismissButton = { TextButton(onClick = { tourToDelete = null }) { Text("Cancel") } },
    )
  }
}

@Composable
private fun AdminTransactionsTab(transactionsState: UiState<List<CoinTransaction>>) {
  var selectedTypeFilter by remember { mutableStateOf<TransactionType?>(null) }

  Column(modifier = Modifier.fillMaxSize()) {
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      item {
        FilterChip(
          selected = selectedTypeFilter == null,
          onClick = { selectedTypeFilter = null },
          label = { Text("All") },
        )
      }
      items(
        listOf(
          TransactionType.TOURNAMENT_WIN to "Tour Wins",
          TransactionType.MATCH_WIN to "Match Wins",
          TransactionType.ADMIN_CREDIT to "Admin Credits",
          TransactionType.ADMIN_DEBIT to "Admin Debits",
          TransactionType.MATCH_CORRECTION_CREDIT to "Corrections+",
          TransactionType.MATCH_CORRECTION_DEBIT to "Corrections-",
        )
      ) { (type, label) ->
        FilterChip(
          selected = selectedTypeFilter == type,
          onClick = { selectedTypeFilter = if (selectedTypeFilter == type) null else type },
          label = { Text(label) },
        )
      }
    }

    when (transactionsState) {
      is UiState.Loading -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      }
      is UiState.Error -> {
        Text(
          text = transactionsState.message,
          color = MaterialTheme.colorScheme.error,
          modifier = Modifier.padding(16.dp),
        )
      }
      is UiState.Success -> {
        val list =
          if (selectedTypeFilter == null) transactionsState.data
          else transactionsState.data.filter { it.parsedType() == selectedTypeFilter }

        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(list, key = { it.id }) { tx ->
            TransactionRowCard(tx = tx, showPlayerName = true)
          }
        }
      }
    }
  }
}



@Composable
private fun AdminCoinAdjustDialog(
  player: UserProfile,
  isCredit: Boolean,
  onDismiss: () -> Unit,
  onConfirm: (amount: Long, reason: String) -> Unit,
) {
  var amountText by remember { mutableStateOf("100") }
  var reason by remember {
    mutableStateOf(if (isCredit) "Admin reward credit" else "Admin balance adjustment")
  }
  val amount = amountText.toLongOrNull() ?: 0L
  val valid = amount > 0L && (isCredit || amount <= player.coinBalance)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(if (isCredit) "Add Coins to ${player.displayName}" else "Deduct Coins from ${player.displayName}")
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Current Balance: ${player.coinBalance} Coins",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.secondary,
        )
        OutlinedTextField(
          value = amountText,
          onValueChange = { amountText = it },
          label = { Text("Coin Amount") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("admin_coin_amount_input"),
        )
        OutlinedTextField(
          value = reason,
          onValueChange = { reason = it },
          label = { Text("Audit Reason") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("admin_coin_reason_input"),
        )
        if (!isCredit && amount > player.coinBalance) {
          Text(
            text = "Deduction cannot exceed current balance (${player.coinBalance}).",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(amount, reason) },
        enabled = valid,
        modifier = Modifier.testTag("admin_coin_confirm_button"),
      ) {
        Text(if (isCredit) "Add Coins" else "Deduct Coins")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun CorrectResultDialog(
  match: TournamentMatch,
  onDismiss: () -> Unit,
  onConfirm: (p1Score: Long, p2Score: Long, winnerUid: String, note: String) -> Unit,
) {
  var p1Text by remember { mutableStateOf(match.player1Score.toString()) }
  var p2Text by remember { mutableStateOf(match.player2Score.toString()) }
  var selectedWinnerUid by remember {
    mutableStateOf(match.winnerUid.ifBlank { match.player1Uid })
  }
  var note by remember { mutableStateOf(match.correctionNote.ifBlank { "Verified & corrected by Admin" }) }

  val p1 = p1Text.toLongOrNull() ?: -1L
  val p2 = p2Text.toLongOrNull() ?: -1L

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Verify / Correct Match Result") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = p1Text,
            onValueChange = { p1Text = it },
            label = { Text(match.player1Name) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = p2Text,
            onValueChange = { p2Text = it },
            label = { Text(match.player2Name) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Text("Select Official Winner:", style = MaterialTheme.typography.labelMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
          RadioButton(
            selected = selectedWinnerUid == match.player1Uid,
            onClick = { selectedWinnerUid = match.player1Uid },
          )
          Text(match.player1Name)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          RadioButton(
            selected = selectedWinnerUid == match.player2Uid,
            onClick = { selectedWinnerUid = match.player2Uid },
          )
          Text(match.player2Name)
        }
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Correction / Audit Note") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(p1, p2, selectedWinnerUid, note) },
        enabled = p1 >= 0L && p2 >= 0L,
      ) {
        Text("Save & Reconcile")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
