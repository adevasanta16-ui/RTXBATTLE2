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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.MatchStatus
import com.example.data.model.TournamentMatch
import com.example.data.model.UiState
import com.example.domain.MatchResultRules
import com.example.ui.components.StatusBadge

@Composable
fun MatchesScreen(
  matchesState: UiState<List<TournamentMatch>>,
  currentUserId: String,
  nowMillis: Long,
  isBusy: Boolean,
  onEndMatch: (matchId: String, p1Score: Long, p2Score: Long) -> Unit,
  onPublishNow: (matchId: String) -> Unit,
) {
  var matchToEnd by remember { mutableStateOf<TournamentMatch?>(null) }

  when (matchesState) {
    is UiState.Loading -> {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
    }
    is UiState.Error -> {
      Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
        Card(
          colors =
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = matchesState.message,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(16.dp),
          )
        }
      }
    }
    is UiState.Success -> {
      val matches = matchesState.data
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Column {
            Text(
              text = "Match Center & Auto-Results",
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text =
                "Ended matches automatically publish results within 1 minute and transfer winning coins atomically.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (matches.isEmpty()) {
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
                  imageVector = Icons.Rounded.SportsEsports,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(40.dp),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text("No active matches yet", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = "Join a tournament or start a Quick 1v1 Match in the Arena tab.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else {
          items(matches, key = { it.id }) { match ->
            MatchCard(
              match = match,
              currentUserId = currentUserId,
              nowMillis = nowMillis,
              isBusy = isBusy,
              onEndClick = { matchToEnd = match },
              onPublishNow = { onPublishNow(match.id) },
            )
          }
        }
      }
    }
  }

  matchToEnd?.let { target ->
    EndMatchScoreDialog(
      match = target,
      onDismiss = { matchToEnd = null },
      onSubmit = { p1, p2 ->
        matchToEnd = null
        onEndMatch(target.id, p1, p2)
      },
    )
  }
}

@Composable
private fun MatchCard(
  match: TournamentMatch,
  currentUserId: String,
  nowMillis: Long,
  isBusy: Boolean,
  onEndClick: () -> Unit,
  onPublishNow: () -> Unit,
) {
  val status = match.parsedStatus()
  val isParticipant = currentUserId == match.player1Uid || currentUserId == match.player2Uid
  val remainingSeconds = MatchResultRules.computeRemainingSeconds(match, nowMillis)
  val totalSeconds = match.autoPublishDelaySeconds.coerceIn(5L, 60L)

  val (badgeColor, badgeText) =
    when (status) {
      MatchStatus.SCHEDULED ->
        MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
      MatchStatus.LIVE -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
      MatchStatus.ENDED_PENDING_RESULT ->
        MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.secondary
      MatchStatus.RESULT_PUBLISHED ->
        MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.tertiary
      MatchStatus.VERIFIED ->
        MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
    }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(18.dp),
    border =
      BorderStroke(
        width = 1.dp,
        color =
          if (status == MatchStatus.ENDED_PENDING_RESULT)
            MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
          else MaterialTheme.colorScheme.outline,
      ),
    modifier = Modifier.fillMaxWidth().testTag("match_card_${match.id}"),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${match.gameTitle} • ${match.roundName}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = match.tournamentTitle,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        StatusBadge(
          label = status.name.replace('_', ' '),
          containerColor = badgeColor,
          contentColor = badgeText,
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = match.player1Name,
            style = MaterialTheme.typography.titleMedium,
            color =
              if (match.winnerUid == match.player1Uid && match.winnerUid.isNotBlank())
                MaterialTheme.colorScheme.secondary
              else MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = if (match.player1Uid == currentUserId) "You" else "Player 1",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Text(
          text = "${match.player1Score}  :  ${match.player2Score}",
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Column(
          modifier = Modifier.weight(1f),
          horizontalAlignment = Alignment.End,
        ) {
          Text(
            text = match.player2Name,
            style = MaterialTheme.typography.titleMedium,
            color =
              if (match.winnerUid == match.player2Uid && match.winnerUid.isNotBlank())
                MaterialTheme.colorScheme.secondary
              else MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = if (match.player2Uid == currentUserId) "You" else "Player 2",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.EmojiEvents,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Winner Reward: ${match.prizeCoins} Coins",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
          )
        }
        Text(
          text = "Auto <= ${totalSeconds}s",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      when (status) {
        MatchStatus.LIVE -> {
          if (isParticipant) {
            Spacer(modifier = Modifier.height(12.dp))
            Button(
              onClick = onEndClick,
              enabled = !isBusy,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("end_match_${match.id}"),
            ) {
              Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("End Match & Submit Score")
            }
          }
        }
        MatchStatus.ENDED_PENDING_RESULT -> {
          Spacer(modifier = Modifier.height(12.dp))
          val progress =
            ((totalSeconds - remainingSeconds).toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Rounded.HourglassTop,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text =
                  if (remainingSeconds > 0L)
                    "Auto-publishing result in ${remainingSeconds}s..."
                  else "Publishing result & transferring coins...",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
              )
            }
          }
          Spacer(modifier = Modifier.height(6.dp))
          LinearProgressIndicator(
            progress = { progress },
            color = MaterialTheme.colorScheme.secondary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth().height(6.dp),
          )
          Spacer(modifier = Modifier.height(10.dp))
          OutlinedButton(
            onClick = onPublishNow,
            enabled = !isBusy,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("publish_now_${match.id}"),
          ) {
            Text("Publish & Transfer Coins Now")
          }
        }
        MatchStatus.RESULT_PUBLISHED,
        MatchStatus.VERIFIED -> {
          Spacer(modifier = Modifier.height(12.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector =
                  if (status == MatchStatus.VERIFIED) Icons.Rounded.Verified
                  else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint =
                  if (status == MatchStatus.VERIFIED) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text =
                  "Winner: ${match.winnerName} • " +
                    if (match.payoutProcessed) "+${match.paidCoins} Coins Paid"
                    else "Result Published",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary,
              )
            }
          }
          if (match.correctionNote.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "Admin Note: ${match.correctionNote}",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        MatchStatus.SCHEDULED -> Unit
      }
    }
  }
}

@Composable
private fun EndMatchScoreDialog(
  match: TournamentMatch,
  onDismiss: () -> Unit,
  onSubmit: (p1Score: Long, p2Score: Long) -> Unit,
) {
  var p1Text by remember { mutableStateOf("16") }
  var p2Text by remember { mutableStateOf("11") }

  val p1 = p1Text.toLongOrNull() ?: -1L
  val p2 = p2Text.toLongOrNull() ?: -1L

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("End Match & Record Score") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text =
            "Once ended, results will automatically publish within ${match.autoPublishDelaySeconds}s (under 1 minute) and credit ${match.prizeCoins} coins to the winner.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = p1Text,
          onValueChange = { p1Text = it },
          label = { Text("${match.player1Name} Score") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("p1_score_input"),
        )
        OutlinedTextField(
          value = p2Text,
          onValueChange = { p2Text = it },
          label = { Text("${match.player2Name} Score") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("p2_score_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSubmit(p1, p2) },
        enabled = p1 >= 0L && p2 >= 0L,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        modifier = Modifier.testTag("confirm_end_match_button"),
      ) {
        Text("Finish Match")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
