package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Tournament
import com.example.data.model.TournamentStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.StatusBadge
import kotlin.math.roundToLong

@Composable
fun ArenaScreen(
  profile: UserProfile?,
  currentUserId: String,
  tournamentsState: UiState<List<Tournament>>,
  isBusy: Boolean,
  onJoinTournament: (String) -> Unit,
  onCreateQuickMatch:
    (
      opponentName: String,
      gameTitle: String,
      entryFee: Long,
      prizeCoins: Long,
      autoPublishSeconds: Long,
    ) -> Unit,
  onNavigateToMatches: () -> Unit,
) {
  var showQuickMatchDialog by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Box(
        modifier = Modifier.fillMaxWidth().height(176.dp).clip(RoundedCornerShape(22.dp))
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_arena_banner),
          contentDescription = "RTXBATTLE Arena",
          modifier = Modifier.fillMaxSize(),
          contentScale = ContentScale.Crop,
        )
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                Brush.verticalGradient(
                  listOf(
                    MaterialTheme.colorScheme.background.copy(alpha = 0.20f),
                    MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
                  )
                )
              )
        )
        Column(
          modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
        ) {
          StatusBadge(
            label = "AUTO-PAYOUT ARENA",
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.primary,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "RTXBATTLE Tournaments",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text =
              "Results auto-publish within 60s of match end & transfer winning coins straight to your wallet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = { showQuickMatchDialog = true },
          enabled = !isBusy,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).height(48.dp).testTag("create_quick_match_button"),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Quick 1v1 Match")
        }
        OutlinedButton(
          onClick = onNavigateToMatches,
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
          modifier = Modifier.weight(1f).height(48.dp).testTag("go_to_matches_button"),
        ) {
          Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Live Matches")
        }
      }
    }

    item {
      Text(
        text = "Upcoming Tournaments",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
    }

    when (tournamentsState) {
      is UiState.Loading -> {
        item {
          Box(
            modifier = Modifier.fillMaxWidth().padding(32.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator()
          }
        }
      }
      is UiState.Error -> {
        item {
          Card(
            colors =
              CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = tournamentsState.message,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(16.dp),
            )
          }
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
              Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Icon(
                  imageVector = Icons.Rounded.EmojiEvents,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(40.dp),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                  text = "No tournaments available",
                  style = MaterialTheme.typography.titleMedium,
                  modifier = Modifier.testTag("arena_empty_tournaments_text"),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = "Tournaments published by Admin will appear here.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else {
          items(tournamentsState.data, key = { it.id }) { tournament ->
            val joined = tournament.participantUids.contains(currentUserId)
            val canAfford = (profile?.coinBalance ?: 0L) >= tournament.entryFeeCoins
            TournamentCard(
              tournament = tournament,
              currentUserId = currentUserId,
              isJoined = joined,
              canAfford = canAfford,
              isBusy = isBusy,
              onJoin = { onJoinTournament(tournament.id) },
              onOpenMatches = onNavigateToMatches,
            )
          }
        }
      }
    }
  }

  if (showQuickMatchDialog) {
    QuickMatchDialog(
      currentBalance = profile?.coinBalance ?: 0L,
      onDismiss = { showQuickMatchDialog = false },
      onConfirm = { opponent, game, entryFee, prize, delaySec ->
        showQuickMatchDialog = false
        onCreateQuickMatch(opponent, game, entryFee, prize, delaySec)
        onNavigateToMatches()
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TournamentCard(
  tournament: Tournament,
  currentUserId: String,
  isJoined: Boolean,
  canAfford: Boolean,
  isBusy: Boolean,
  onJoin: () -> Unit,
  onOpenMatches: () -> Unit,
) {
  var showRooms by remember { mutableStateOf(false) }
  var showLeaderboard by remember { mutableStateOf(false) }
  val sortedMaps = tournament.mapConfigs.sortedBy { it.orderIndex }
  val mapNames =
    if (sortedMaps.isNotEmpty()) sortedMaps.map { it.mapName }
    else tournament.selectedMaps

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier.fillMaxWidth().testTag("tournament_card_${tournament.id}"),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${tournament.gameTitle} • Mode: ${tournament.parsedMode().label}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = tournament.title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        StatusBadge(
          label = tournament.status,
          containerColor =
            if (tournament.parsedStatus() == TournamentStatus.OPEN)
              MaterialTheme.colorScheme.tertiaryContainer
            else MaterialTheme.colorScheme.primaryContainer,
          contentColor =
            if (tournament.parsedStatus() == TournamentStatus.OPEN)
              MaterialTheme.colorScheme.tertiary
            else MaterialTheme.colorScheme.primary,
        )
      }

      if (mapNames.isNotEmpty()) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.Map,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Maps (${mapNames.size}):",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          StatusBadge(
            label = tournament.parsedMode().label,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.primary,
          )
          mapNames.forEachIndexed { idx, mapName ->
            StatusBadge(
              label = "#${idx + 1} $mapName",
              containerColor = MaterialTheme.colorScheme.surfaceVariant,
              contentColor = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        InfoChip(
          icon = Icons.Rounded.EmojiEvents,
          label = "Prize: ${tournament.prizePoolCoins} Coins",
          tint = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.weight(1f),
        )
        InfoChip(
          icon = Icons.Rounded.Timer,
          label = "Auto: ${tournament.autoPublishSeconds}s",
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.weight(1f),
        )
      }
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        InfoChip(
          icon = Icons.Rounded.Groups,
          label = "Slots: ${tournament.registeredCount}/${tournament.maxPlayers}",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.weight(1f),
        )
        InfoChip(
          icon = Icons.Rounded.Bolt,
          label = "Entry: ${tournament.entryFeeCoins} Coins",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.weight(1f),
        )
      }

      if (isJoined && sortedMaps.isNotEmpty()) {
        Spacer(modifier = Modifier.height(10.dp))
        TextButton(
          onClick = { showRooms = !showRooms },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (showRooms) "Hide Map Room IDs & Passwords" else "View Map Room IDs & Passwords")
        }
        if (showRooms) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            sortedMaps.forEachIndexed { idx, cfg ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "#${idx + 1} ${cfg.mapName}",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                  text =
                    "ID: ${cfg.roomId.ifBlank { "TBA" }} • Pass: ${cfg.roomPassword.ifBlank { "TBA" }}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }

      if (tournament.resultsPublished && tournament.leaderboard.isNotEmpty()) {
        Spacer(modifier = Modifier.height(10.dp))
        val myEntry = tournament.leaderboard.firstOrNull { it.playerUid == currentUserId }
        if (myEntry != null && myEntry.rewardCoins > 0L) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.tertiaryContainer)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              Icons.Rounded.Verified,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.tertiary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text =
                "You placed #${myEntry.rank}! +${myEntry.rewardCoins} Coins ${if (myEntry.payoutCompleted) "transferred" else "pending"}",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.tertiary,
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
        }
        TextButton(
          onClick = { showLeaderboard = !showLeaderboard },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Rounded.EmojiEvents, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (showLeaderboard) "Hide Overall Leaderboard" else "View Final Leaderboard (${tournament.leaderboard.size})")
        }
        if (showLeaderboard) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            tournament.leaderboard.forEach { entry ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "#${entry.rank} ${entry.playerName}",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color =
                    if (entry.playerUid == currentUserId) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.weight(1f),
                )
                Text(
                  text = "${entry.totalPoints}pts • ${entry.totalKills}K",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = if (entry.rewardCoins > 0L) "+${entry.rewardCoins}" else "-",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.secondary,
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      if (isJoined) {
        OutlinedButton(
          onClick = onOpenMatches,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Icon(Icons.Rounded.SportsEsports, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Joined • Go to Live Match")
        }
      } else {
        Button(
          onClick = onJoin,
          enabled =
            !isBusy &&
              canAfford &&
              tournament.parsedStatus() == TournamentStatus.OPEN &&
              tournament.registeredCount < tournament.maxPlayers,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          shape = RoundedCornerShape(12.dp),
          modifier =
            Modifier.fillMaxWidth()
              .height(48.dp)
              .testTag("join_tournament_${tournament.id}"),
        ) {
          Text(
            text =
              when {
                !canAfford -> "Need ${tournament.entryFeeCoins} Coins"
                tournament.registeredCount >= tournament.maxPlayers -> "Bracket Full"
                else -> "Join Tournament (-${tournament.entryFeeCoins} Coins)"
              }
          )
        }
      }
    }
  }
}

@Composable
private fun InfoChip(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  tint: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .clip(RoundedCornerShape(10.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant)
        .padding(horizontal = 10.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
    Spacer(modifier = Modifier.width(6.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
private fun QuickMatchDialog(
  currentBalance: Long,
  onDismiss: () -> Unit,
  onConfirm:
    (
      opponentName: String,
      gameTitle: String,
      entryFee: Long,
      prizeCoins: Long,
      autoPublishSeconds: Long,
    ) -> Unit,
) {
  var gameTitle by remember { mutableStateOf("BGMI") }
  var opponentName by remember { mutableStateOf("ShadowViper") }
  var entryFeeText by remember { mutableStateOf("50") }
  var prizeCoinsText by remember { mutableStateOf("250") }
  var autoDelaySec by remember { mutableFloatStateOf(15f) }

  val entryFee = entryFeeText.toLongOrNull() ?: -1L
  val prizeCoins = prizeCoinsText.toLongOrNull() ?: -1L
  val valid =
    gameTitle.trim().length >= 2 &&
      opponentName.trim().isNotEmpty() &&
      entryFee in 0L..currentBalance &&
      prizeCoins in 10L..500L

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Create Quick 1v1 Match") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = gameTitle,
          onValueChange = { gameTitle = it },
          label = { Text("Game Title") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = opponentName,
          onValueChange = { opponentName = it },
          label = { Text("Opponent Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = entryFeeText,
            onValueChange = { entryFeeText = it },
            label = { Text("Entry Fee") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = prizeCoinsText,
            onValueChange = { prizeCoinsText = it },
            label = { Text("Prize (<=500)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Column {
          Text(
            text = "Auto-Publish Delay: ${autoDelaySec.roundToLong()}s (<= 1 min)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Slider(
            value = autoDelaySec,
            onValueChange = { autoDelaySec = it },
            valueRange = 5f..60f,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onConfirm(
            opponentName,
            gameTitle,
            entryFee,
            prizeCoins,
            autoDelaySec.roundToLong(),
          )
        },
        enabled = valid,
      ) {
        Text("Start Match")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
