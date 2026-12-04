package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.FreeFireMap
import com.example.data.model.MapPlayerScore
import com.example.data.model.RewardDistributionStatus
import com.example.data.model.Tournament
import com.example.data.model.TournamentMapConfig
import com.example.data.model.TournamentMode
import com.example.domain.TournamentScoringEngine
import com.example.ui.components.StatusBadge
import kotlin.math.roundToLong

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminCreateTournamentTab(
  isBusy: Boolean,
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
) {
  var title by remember { mutableStateOf("") }
  var gameTitle by remember { mutableStateOf("Free Fire MAX") }
  var selectedMode by remember { mutableStateOf(TournamentMode.SOLO.label) }
  val orderedMapConfigs = remember {
    mutableStateListOf(
      TournamentMapConfig(
        mapName = FreeFireMap.BERMUDA.displayName,
        orderIndex = 0L,
      )
    )
  }
  var entryFeeText by remember { mutableStateOf("50") }
  var prizePoolText by remember { mutableStateOf("500") }
  var maxPlayersText by remember { mutableStateOf("16") }
  var autoDelaySec by remember { mutableFloatStateOf(15f) }

  val entry = entryFeeText.toLongOrNull() ?: -1L
  val prize = prizePoolText.toLongOrNull() ?: -1L
  val maxP = maxPlayersText.toLongOrNull() ?: -1L
  val valid =
    title.trim().length >= 3 &&
      gameTitle.trim().length >= 2 &&
      orderedMapConfigs.isNotEmpty() &&
      entry >= 0L &&
      prize > 0L &&
      maxP in 2L..64L

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Text(
        text = "Launch New Tournament",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      )
    }
    item {
      OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        label = { Text("Tournament Title") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("create_tour_title_input"),
      )
    }
    item {
      OutlinedTextField(
        value = gameTitle,
        onValueChange = { gameTitle = it },
        label = { Text("Game") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("create_tour_game_input"),
      )
    }

    // Separate Tournament Mode selection
    item {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "1. Select Tournament Mode",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.primary,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          TournamentMode.ALL_LABELS.forEach { modeLabel ->
            FilterChip(
              selected = selectedMode == modeLabel,
              onClick = { selectedMode = modeLabel },
              label = { Text(modeLabel) },
              modifier = Modifier.testTag("create_mode_${modeLabel.lowercase().replace(" ", "_")}"),
            )
          }
        }
      }
    }

    // Separate Free Fire MAX Maps multi-selection (up to 5)
    item {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "2. Select Free Fire MAX Maps (${orderedMapConfigs.size}/5)",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.secondary,
        )
        Text(
          text = "Pick 1 to 5 maps, customize match order, and set per-map Room ID & Password.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          FreeFireMap.ALL_NAMES.forEach { mapName ->
            val selectedIdx = orderedMapConfigs.indexOfFirst { it.mapName == mapName }
            val isSelected = selectedIdx >= 0
            FilterChip(
              selected = isSelected,
              onClick = {
                if (isSelected) {
                  if (orderedMapConfigs.size > 1) {
                    orderedMapConfigs.removeAt(selectedIdx)
                    reindexConfigs(orderedMapConfigs)
                  }
                } else if (orderedMapConfigs.size < TournamentScoringEngine.MAX_MAPS_PER_TOURNAMENT) {
                  orderedMapConfigs.add(
                    TournamentMapConfig(
                      mapName = mapName,
                      orderIndex = orderedMapConfigs.size.toLong(),
                    )
                  )
                }
              },
              label = {
                Text(if (isSelected) "#${selectedIdx + 1} $mapName" else mapName)
              },
              modifier = Modifier.testTag("create_map_${mapName.lowercase()}"),
            )
          }
        }
      }
    }

    // Map Order & Per-Map Room ID / Password
    itemsIndexed(
      items = orderedMapConfigs,
      key = { _, cfg -> cfg.mapName },
    ) { index, cfg ->
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Match #${index + 1}: ${cfg.mapName}",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Row {
              IconButton(
                onClick = {
                  if (index > 0) {
                    val moved = orderedMapConfigs.removeAt(index)
                    orderedMapConfigs.add(index - 1, moved)
                    reindexConfigs(orderedMapConfigs)
                  }
                },
                enabled = index > 0,
              ) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move map up")
              }
              IconButton(
                onClick = {
                  if (index < orderedMapConfigs.lastIndex) {
                    val moved = orderedMapConfigs.removeAt(index)
                    orderedMapConfigs.add(index + 1, moved)
                    reindexConfigs(orderedMapConfigs)
                  }
                },
                enabled = index < orderedMapConfigs.lastIndex,
              ) {
                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move map down")
              }
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = cfg.roomId,
              onValueChange = { newId ->
                orderedMapConfigs[index] = cfg.copy(roomId = newId)
              },
              label = { Text("Room ID") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = cfg.roomPassword,
              onValueChange = { newPass ->
                orderedMapConfigs[index] = cfg.copy(roomPassword = newPass)
              },
              label = { Text("Password") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }

    item {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = entryFeeText,
          onValueChange = { entryFeeText = it },
          label = { Text("Entry Fee") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = prizePoolText,
          onValueChange = { prizePoolText = it },
          label = { Text("Prize Pool") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = maxPlayersText,
          onValueChange = { maxPlayersText = it },
          label = { Text("Max Slots") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }
    }
    item {
      Column {
        Text(
          text = "Auto-Publish Match Timer: ${autoDelaySec.roundToLong()}s (<= 60s)",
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
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
          onClick = {
            val configsCopy = orderedMapConfigs.mapIndexed { idx, c -> c.copy(orderIndex = idx.toLong()) }
            onCreateTournament(
              title,
              gameTitle,
              selectedMode,
              configsCopy.map { it.mapName },
              configsCopy,
              entry,
              prize,
              maxP,
              autoDelaySec.roundToLong(),
              true,
            )
            title = ""
          },
          enabled = valid && !isBusy,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("create_tour_publish_button"),
        ) {
          Icon(Icons.Rounded.CheckCircle, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Create & Publish Tournament")
        }
        OutlinedButton(
          onClick = {
            val configsCopy = orderedMapConfigs.mapIndexed { idx, c -> c.copy(orderIndex = idx.toLong()) }
            onCreateTournament(
              title,
              gameTitle,
              selectedMode,
              configsCopy.map { it.mapName },
              configsCopy,
              entry,
              prize,
              maxP,
              autoDelaySec.roundToLong(),
              false,
            )
            title = ""
          },
          enabled = valid && !isBusy,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_tour_draft_button"),
        ) {
          Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Save as Unpublished Draft")
        }
      }
    }
  }
}

@Composable
fun AdminTournamentManagerCard(
  tournament: Tournament,
  isBusy: Boolean,
  onManageMapsAndRooms: () -> Unit,
  onEnterMapResults: () -> Unit,
  onPublishFinalAndDistribute: () -> Unit,
  onEditTournament: () -> Unit,
  onTogglePublish: () -> Unit,
  onDeleteTournament: () -> Unit,
) {
  val rewardStatus = tournament.parsedRewardStatus()
  val sortedMaps = tournament.mapConfigs.sortedBy { it.orderIndex }
  val mapsEnteredCount = sortedMaps.count { it.resultsEntered }

  val (rewardBg, rewardFg) =
    when (rewardStatus) {
      RewardDistributionStatus.NOT_STARTED ->
        MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
      RewardDistributionStatus.IN_PROGRESS ->
        MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.secondary
      RewardDistributionStatus.VERIFIED_COMPLETED ->
        MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.tertiary
    }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier.fillMaxWidth().testTag("admin_tour_card_${tournament.id}"),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
          Text(
            text = tournament.title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
          StatusBadge(
            label = if (tournament.publicListing) "PUBLISHED" else "UNPUBLISHED DRAFT",
            containerColor =
              if (tournament.publicListing) MaterialTheme.colorScheme.tertiaryContainer
              else MaterialTheme.colorScheme.errorContainer,
            contentColor =
              if (tournament.publicListing) MaterialTheme.colorScheme.tertiary
              else MaterialTheme.colorScheme.error,
          )
          StatusBadge(
            label =
              when (rewardStatus) {
                RewardDistributionStatus.NOT_STARTED -> "REWARDS PENDING"
                RewardDistributionStatus.IN_PROGRESS -> "DISTRIBUTING"
                RewardDistributionStatus.VERIFIED_COMPLETED -> "REWARDS VERIFIED"
              },
            containerColor = rewardBg,
            contentColor = rewardFg,
          )
        }
      }

      Text(
        text =
          if (sortedMaps.isEmpty()) "Maps: Not configured yet"
          else
            "Maps (${sortedMaps.size}): ${sortedMaps.joinToString(" → ") { it.mapName }} • Scores entered: $mapsEnteredCount/${sortedMaps.size}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (tournament.leaderboard.isNotEmpty()) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant)
              .padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "Combined Leaderboard (${tournament.prizePoolCoins} Coins Pool)",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.secondary,
          )
          tournament.leaderboard.take(3).forEach { entry ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "#${entry.rank} ${entry.playerName} (${entry.totalPoints} pts / ${entry.totalKills} kills)",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
              )
              Text(
                text =
                  if (entry.rewardCoins > 0L)
                    "+${entry.rewardCoins} ${if (entry.payoutCompleted) "✓" else "⏳"}"
                  else "0",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color =
                  if (entry.payoutCompleted) MaterialTheme.colorScheme.tertiary
                  else MaterialTheme.colorScheme.secondary,
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onManageMapsAndRooms,
          enabled = !isBusy,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).height(46.dp),
        ) {
          Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Maps & Rooms", maxLines = 1)
        }
        OutlinedButton(
          onClick = onEnterMapResults,
          enabled = !isBusy,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).height(46.dp),
        ) {
          Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Map Scores", maxLines = 1)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onEditTournament,
          enabled = !isBusy,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).height(44.dp).testTag("admin_edit_tour_${tournament.id}"),
        ) {
          Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Edit", maxLines = 1)
        }
        OutlinedButton(
          onClick = onTogglePublish,
          enabled = !isBusy,
          shape = RoundedCornerShape(12.dp),
          modifier =
            Modifier.weight(1.2f).height(44.dp).testTag("admin_toggle_publish_${tournament.id}"),
        ) {
          Icon(
            imageVector =
              if (tournament.publicListing) Icons.Rounded.VisibilityOff
              else Icons.Rounded.Visibility,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(if (tournament.publicListing) "Unpublish" else "Publish", maxLines = 1)
        }
        OutlinedButton(
          onClick = onDeleteTournament,
          enabled = !isBusy,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
          modifier = Modifier.weight(1f).height(44.dp).testTag("admin_delete_tour_${tournament.id}"),
        ) {
          Icon(
            Icons.Rounded.Delete,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text("Delete", color = MaterialTheme.colorScheme.error, maxLines = 1)
        }
      }

      val canPublish = tournament.leaderboard.isNotEmpty()
      when {
        !tournament.resultsPublished -> {
          Button(
            onClick = onPublishFinalAndDistribute,
            enabled = !isBusy && canPublish,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
            shape = RoundedCornerShape(12.dp),
            modifier =
              Modifier.fillMaxWidth()
                .height(48.dp)
                .testTag("admin_publish_tour_${tournament.id}"),
          ) {
            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              if (canPublish) "Publish Final Results & Pay Winners"
              else "Enter Map Scores First to Publish",
            )
          }
        }
        rewardStatus != RewardDistributionStatus.VERIFIED_COMPLETED -> {
          Button(
            onClick = onPublishFinalAndDistribute,
            enabled = !isBusy,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
              ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Retry & Verify Coin Distribution")
          }
        }
        else -> {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.tertiaryContainer)
                .padding(horizontal = 12.dp, vertical = 10.dp),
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
              text = "All winner coins verified & transferred (${tournament.paidWinnerUids.size} verified).",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.tertiary,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManageMapsAndRoomsDialog(
  tournament: Tournament,
  onDismiss: () -> Unit,
  onSave: (List<TournamentMapConfig>) -> Unit,
) {
  val initial =
    remember(tournament.id) {
      val existing = tournament.mapConfigs.sortedBy { it.orderIndex }
      if (existing.isNotEmpty()) existing
      else {
        val fallbackNames =
          tournament.selectedMaps.ifEmpty { listOf(FreeFireMap.BERMUDA.displayName) }
        TournamentScoringEngine.buildOrderedMapConfigs(fallbackNames)
      }
    }
  val configs = remember { mutableStateListOf<TournamentMapConfig>().apply { addAll(initial) } }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Maps, Order & Room IDs") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Select 1–5 Free Fire MAX maps & reorder:",
          style = MaterialTheme.typography.labelMedium,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          FreeFireMap.ALL_NAMES.forEach { mapName ->
            val idx = configs.indexOfFirst { it.mapName == mapName }
            val selected = idx >= 0
            FilterChip(
              selected = selected,
              onClick = {
                if (selected) {
                  if (configs.size > 1) {
                    configs.removeAt(idx)
                    reindexConfigs(configs)
                  }
                } else if (configs.size < TournamentScoringEngine.MAX_MAPS_PER_TOURNAMENT) {
                  configs.add(
                    TournamentMapConfig(mapName = mapName, orderIndex = configs.size.toLong())
                  )
                }
              },
              label = { Text(if (selected) "#${idx + 1} $mapName" else mapName) },
            )
          }
        }

        configs.forEachIndexed { index, cfg ->
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "#${index + 1} ${cfg.mapName}",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
                Row {
                  IconButton(
                    onClick = {
                      if (index > 0) {
                        val m = configs.removeAt(index)
                        configs.add(index - 1, m)
                        reindexConfigs(configs)
                      }
                    },
                    enabled = index > 0,
                  ) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up")
                  }
                  IconButton(
                    onClick = {
                      if (index < configs.lastIndex) {
                        val m = configs.removeAt(index)
                        configs.add(index + 1, m)
                        reindexConfigs(configs)
                      }
                    },
                    enabled = index < configs.lastIndex,
                  ) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down")
                  }
                }
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                  value = cfg.roomId,
                  onValueChange = { configs[index] = cfg.copy(roomId = it) },
                  label = { Text("Room ID") },
                  singleLine = true,
                  modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                  value = cfg.roomPassword,
                  onValueChange = { configs[index] = cfg.copy(roomPassword = it) },
                  label = { Text("Password") },
                  singleLine = true,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(configs.mapIndexed { idx, c -> c.copy(orderIndex = idx.toLong()) }) },
        enabled = configs.isNotEmpty(),
      ) {
        Text("Save Maps & Rooms")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
fun EnterMapResultsDialog(
  tournament: Tournament,
  allPlayers: List<com.example.data.model.UserProfile>,
  onDismiss: () -> Unit,
  onSaveMapResults: (mapIndex: Int, entries: List<MapPlayerScore>) -> Unit,
) {
  val sortedMaps =
    remember(tournament.id, tournament.mapConfigs) {
      val list = tournament.mapConfigs.sortedBy { it.orderIndex }
      list.ifEmpty {
        TournamentScoringEngine.buildOrderedMapConfigs(
          tournament.selectedMaps.ifEmpty { listOf(FreeFireMap.BERMUDA.displayName) }
        )
      }
    }
  var selectedMapIndex by remember { mutableIntStateOf(0) }

  val namesMap =
    remember(tournament.id, allPlayers) {
      val combined = mutableMapOf<String, String>()
      combined.putAll(tournament.participantNames)
      allPlayers.forEach { p ->
        if (p.userId.isNotBlank() && !combined.containsKey(p.userId)) {
          combined[p.userId] = p.displayName.ifBlank { p.gamerTag }
        }
      }
      combined
    }

  val participantUids =
    remember(tournament.id, allPlayers) {
      val registered = tournament.participantUids.distinct()
      if (registered.size >= 2) registered
      else (registered + allPlayers.map { it.userId }).distinct().take(16)
    }

  val currentMap = sortedMaps.getOrNull(selectedMapIndex) ?: sortedMaps.first()
  val editableScores =
    remember(selectedMapIndex, tournament.id, tournament.mapConfigs) {
      mutableStateListOf<MapPlayerScore>().apply {
        addAll(
          TournamentScoringEngine.createDefaultEntriesForMap(
            participantUids = participantUids,
            participantNames = namesMap,
            existingEntries = currentMap.entries,
          )
        )
      }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Enter Map Results: ${tournament.title}") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          itemsIndexed(sortedMaps) { idx, mapCfg ->
            FilterChip(
              selected = selectedMapIndex == idx,
              onClick = { selectedMapIndex = idx },
              label = {
                Text("#${idx + 1} ${mapCfg.mapName}${if (mapCfg.resultsEntered) " ✓" else ""}")
              },
            )
          }
        }

        Text(
          text = "Scoring: Placement (#1=12pts..#10=1pt) + 1pt per Kill",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Column(
          modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (editableScores.isEmpty()) {
            Text(
              text = "No players registered in this tournament yet.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.error,
            )
          } else {
            editableScores.forEachIndexed { idx, row ->
              val computedPts = TournamentScoringEngine.calculateMapPoints(row.placement, row.kills)
              Card(
                colors =
                  CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = row.playerName,
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                      text = "$computedPts pts",
                      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                      color = MaterialTheme.colorScheme.secondary,
                    )
                  }
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                      value = row.placement.toString(),
                      onValueChange = { txt ->
                        val p = (txt.toLongOrNull() ?: 1L).coerceIn(1L, 64L)
                        editableScores[idx] =
                          row.copy(
                            placement = p,
                            points = TournamentScoringEngine.calculateMapPoints(p, row.kills),
                          )
                      },
                      label = { Text("Rank #") },
                      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                      singleLine = true,
                      modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                      value = row.kills.toString(),
                      onValueChange = { txt ->
                        val k = (txt.toLongOrNull() ?: 0L).coerceIn(0L, 999L)
                        editableScores[idx] =
                          row.copy(
                            kills = k,
                            points = TournamentScoringEngine.calculateMapPoints(row.placement, k),
                          )
                      },
                      label = { Text("Kills") },
                      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                      singleLine = true,
                      modifier = Modifier.weight(1f),
                    )
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onSaveMapResults(selectedMapIndex, editableScores.toList()) },
        enabled = editableScores.isNotEmpty(),
      ) {
        Text("Save #${selectedMapIndex + 1} ${currentMap.mapName}")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditTournamentDialog(
  tournament: Tournament,
  onDismiss: () -> Unit,
  onSave:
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
    ) -> Unit,
) {
  var title by remember(tournament.id) { mutableStateOf(tournament.title) }
  var gameTitle by remember(tournament.id) { mutableStateOf(tournament.gameTitle) }
  var selectedMode by remember(tournament.id) { mutableStateOf(tournament.parsedMode().label) }
  val orderedMaps =
    remember(tournament.id) {
      mutableStateListOf<TournamentMapConfig>().apply {
        val existing = tournament.mapConfigs.sortedBy { it.orderIndex }
        if (existing.isNotEmpty()) addAll(existing)
        else {
          addAll(
            TournamentScoringEngine.buildOrderedMapConfigs(
              tournament.selectedMaps.ifEmpty { listOf(FreeFireMap.BERMUDA.displayName) }
            )
          )
        }
      }
    }
  var entryFeeText by remember(tournament.id) { mutableStateOf(tournament.entryFeeCoins.toString()) }
  var prizePoolText by remember(tournament.id) { mutableStateOf(tournament.prizePoolCoins.toString()) }
  var maxPlayersText by remember(tournament.id) { mutableStateOf(tournament.maxPlayers.toString()) }
  var autoDelaySec by remember(tournament.id) { mutableFloatStateOf(tournament.autoPublishSeconds.toFloat().coerceIn(5f, 60f)) }

  val entry = entryFeeText.toLongOrNull() ?: -1L
  val prize = prizePoolText.toLongOrNull() ?: -1L
  val maxP = maxPlayersText.toLongOrNull() ?: -1L
  val valid =
    title.trim().length >= 3 &&
      gameTitle.trim().length >= 2 &&
      orderedMaps.isNotEmpty() &&
      entry >= 0L &&
      prize > 0L &&
      maxP in 2L..64L

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Edit Tournament") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Tournament Title") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("edit_tour_title_input"),
        )
        OutlinedTextField(
          value = gameTitle,
          onValueChange = { gameTitle = it },
          label = { Text("Game") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Text(
          text = "Tournament Mode",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          TournamentMode.ALL_LABELS.forEach { modeLabel ->
            FilterChip(
              selected = selectedMode == modeLabel,
              onClick = { selectedMode = modeLabel },
              label = { Text(modeLabel) },
            )
          }
        }
        Text(
          text = "Maps (${orderedMaps.size}/5)",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          FreeFireMap.ALL_NAMES.forEach { mapName ->
            val idx = orderedMaps.indexOfFirst { it.mapName == mapName }
            val selected = idx >= 0
            FilterChip(
              selected = selected,
              onClick = {
                if (selected) {
                  if (orderedMaps.size > 1) {
                    orderedMaps.removeAt(idx)
                    reindexConfigs(orderedMaps)
                  }
                } else if (orderedMaps.size < TournamentScoringEngine.MAX_MAPS_PER_TOURNAMENT) {
                  orderedMaps.add(TournamentMapConfig(mapName = mapName, orderIndex = orderedMaps.size.toLong()))
                }
              },
              label = { Text(if (selected) "#${idx + 1} $mapName" else mapName) },
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = entryFeeText,
            onValueChange = { entryFeeText = it },
            label = { Text("Entry") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = prizePoolText,
            onValueChange = { prizePoolText = it },
            label = { Text("Prize") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = maxPlayersText,
            onValueChange = { maxPlayersText = it },
            label = { Text("Slots") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Column {
          Text(
            text = "Auto-Publish Timer: ${autoDelaySec.roundToLong()}s",
            style = MaterialTheme.typography.labelMedium,
          )
          Slider(value = autoDelaySec, onValueChange = { autoDelaySec = it }, valueRange = 5f..60f)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val configsCopy = orderedMaps.mapIndexed { idx, c -> c.copy(orderIndex = idx.toLong()) }
          onSave(
            title,
            gameTitle,
            selectedMode,
            configsCopy.map { it.mapName },
            configsCopy,
            entry,
            prize,
            maxP,
            autoDelaySec.roundToLong(),
          )
        },
        enabled = valid,
        modifier = Modifier.testTag("edit_tour_save_button"),
      ) {
        Text("Save Changes")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

private fun reindexConfigs(list: MutableList<TournamentMapConfig>) {
  for (i in list.indices) {
    list[i] = list[i].copy(orderIndex = i.toLong())
  }
}
