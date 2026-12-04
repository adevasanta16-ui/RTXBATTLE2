package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Scoreboard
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.EsportsMatchFormat
import com.example.data.model.EsportsStatus
import com.example.data.model.EsportsTournament
import com.example.data.model.FreeFireMap
import com.example.data.model.UiState
import com.example.ui.components.ESPORTS_LOGO_PRESETS
import com.example.ui.components.StatusBadge
import com.example.ui.components.TeamLogoBadge
import com.example.ui.components.encodeUriToLogoDataUri

@Composable
fun AdminEsportsTab(
  esportsState: UiState<List<EsportsTournament>>,
  isBusy: Boolean,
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
  onUpdateStatus: (esportsId: String, status: String) -> Unit,
  onPublishScores:
    (
      esportsId: String,
      team1Score: Long,
      team2Score: Long,
      winnerTeamName: String,
      publishFinal: Boolean,
    ) -> Unit,
  onDeleteEsports: (esportsId: String) -> Unit,
) {
  var showCreateDialog by remember { mutableStateOf(false) }
  var editingMatch by remember { mutableStateOf<EsportsTournament?>(null) }
  var scoringMatch by remember { mutableStateOf<EsportsTournament?>(null) }
  var deletingMatch by remember { mutableStateOf<EsportsTournament?>(null) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Button(
        onClick = { showCreateDialog = true },
        enabled = !isBusy,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("admin_create_esports_button"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Create Esports Match")
      }
    }

    when (esportsState) {
      is UiState.Loading -> {
        item {
          Box(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator()
          }
        }
      }
      is UiState.Error -> {
        item {
          Text(
            text = esportsState.message,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
      is UiState.Success -> {
        if (esportsState.data.isEmpty()) {
          item {
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "No esports matches created yet. Tap 'Create Esports Match' above to schedule one.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        } else {
          items(esportsState.data, key = { it.id }) { match ->
            AdminEsportsManagerCard(
              match = match,
              isBusy = isBusy,
              onEdit = { editingMatch = match },
              onChangeStatus = { newStatus -> onUpdateStatus(match.id, newStatus.name) },
              onOpenScores = { scoringMatch = match },
              onDelete = { deletingMatch = match },
            )
          }
        }
      }
    }
  }

  if (showCreateDialog) {
    EsportsFormDialog(
      initial = null,
      onDismiss = { showCreateDialog = false },
      onSave = { tName, t1, t2, logo1, logo2, fmt, map, date, time, entry, prize, status ->
        showCreateDialog = false
        onCreateEsports(tName, t1, t2, logo1, logo2, fmt, map, date, time, entry, prize, status)
      },
    )
  }

  editingMatch?.let { match ->
    EsportsFormDialog(
      initial = match,
      onDismiss = { editingMatch = null },
      onSave = { tName, t1, t2, logo1, logo2, fmt, map, date, time, entry, prize, status ->
        editingMatch = null
        onUpdateEsports(
          match.id,
          tName,
          t1,
          t2,
          logo1,
          logo2,
          fmt,
          map,
          date,
          time,
          entry,
          prize,
          status,
        )
      },
    )
  }

  scoringMatch?.let { match ->
    EsportsScoresDialog(
      match = match,
      onDismiss = { scoringMatch = null },
      onConfirm = { s1, s2, winner, publishFinal ->
        scoringMatch = null
        onPublishScores(match.id, s1, s2, winner, publishFinal)
      },
    )
  }

  deletingMatch?.let { match ->
    AlertDialog(
      onDismissRequest = { deletingMatch = null },
      title = { Text("Delete Esports Match?") },
      text = {
        Text(
          "Delete '${match.team1Name} vs ${match.team2Name}' (${match.tournamentName}) permanently?"
        )
      },
      confirmButton = {
        Button(
          onClick = {
            deletingMatch = null
            onDeleteEsports(match.id)
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
        ) {
          Text("Delete")
        }
      },
      dismissButton = { TextButton(onClick = { deletingMatch = null }) { Text("Cancel") } },
    )
  }
}

@Composable
private fun AdminEsportsManagerCard(
  match: EsportsTournament,
  isBusy: Boolean,
  onEdit: () -> Unit,
  onChangeStatus: (EsportsStatus) -> Unit,
  onOpenScores: () -> Unit,
  onDelete: () -> Unit,
) {
  val status = match.parsedStatus()
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier.fillMaxWidth().testTag("admin_esports_card_${match.id}"),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${match.tournamentName} • ${match.parsedFormat().label}",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
          Text(
            text = "${match.selectedMap} • ${match.matchDate} ${match.matchTime}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        StatusBadge(
          label = status.label.uppercase(),
          containerColor =
            when (status) {
              EsportsStatus.LIVE -> MaterialTheme.colorScheme.errorContainer
              EsportsStatus.UPCOMING -> MaterialTheme.colorScheme.secondaryContainer
              EsportsStatus.COMPLETED -> MaterialTheme.colorScheme.tertiaryContainer
            },
          contentColor =
            when (status) {
              EsportsStatus.LIVE -> MaterialTheme.colorScheme.error
              EsportsStatus.UPCOMING -> MaterialTheme.colorScheme.secondary
              EsportsStatus.COMPLETED -> MaterialTheme.colorScheme.tertiary
            },
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          TeamLogoBadge(logoValue = match.team1Logo, teamName = match.team1Name, size = 36.dp)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = match.team1Name,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
          )
        }
        Text(
          text = "${match.team1Score} - ${match.team2Score}",
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(horizontal = 8.dp),
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.End,
          modifier = Modifier.weight(1f),
        ) {
          Text(
            text = match.team2Name,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
          )
          Spacer(modifier = Modifier.width(8.dp))
          TeamLogoBadge(logoValue = match.team2Logo, teamName = match.team2Name, size = 36.dp)
        }
      }

      Text(
        text = "Prize: ${match.prizePool} • Entry: ${match.entryDetails}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (match.resultsPublished && match.winnerTeamName.isNotBlank()) {
        Text(
          text = "Published Winner: ${match.winnerTeamName}",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.tertiary,
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        EsportsStatus.ALL.forEach { st ->
          FilterChip(
            selected = status == st,
            onClick = { if (status != st && !isBusy) onChangeStatus(st) },
            label = { Text(st.label) },
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onEdit,
          enabled = !isBusy,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).height(44.dp),
        ) {
          Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Edit", maxLines = 1)
        }
        Button(
          onClick = onOpenScores,
          enabled = !isBusy,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1.3f).height(44.dp),
        ) {
          Icon(Icons.Rounded.Scoreboard, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Scores & Publish", maxLines = 1)
        }
        OutlinedButton(
          onClick = onDelete,
          enabled = !isBusy,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
          modifier = Modifier.height(44.dp),
        ) {
          Icon(
            Icons.Rounded.Delete,
            contentDescription = "Delete esports match",
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EsportsFormDialog(
  initial: EsportsTournament?,
  onDismiss: () -> Unit,
  onSave:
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
) {
  val context = LocalContext.current
  var tournamentName by remember(initial?.id) { mutableStateOf(initial?.tournamentName ?: "") }
  var team1Name by remember(initial?.id) { mutableStateOf(initial?.team1Name ?: "") }
  var team2Name by remember(initial?.id) { mutableStateOf(initial?.team2Name ?: "") }
  var team1Logo by remember(initial?.id) { mutableStateOf(initial?.team1Logo ?: "crest:phoenix") }
  var team2Logo by remember(initial?.id) { mutableStateOf(initial?.team2Logo ?: "crest:wolf") }
  var matchFormat by
    remember(initial?.id) {
      mutableStateOf(initial?.parsedFormat()?.name ?: EsportsMatchFormat.BO3.name)
    }
  var selectedMap by
    remember(initial?.id) { mutableStateOf(initial?.selectedMap ?: FreeFireMap.BERMUDA.displayName) }
  var matchDate by remember(initial?.id) { mutableStateOf(initial?.matchDate ?: "10 Dec 2026") }
  var matchTime by remember(initial?.id) { mutableStateOf(initial?.matchTime ?: "8:00 PM IST") }
  var entryDetails by
    remember(initial?.id) { mutableStateOf(initial?.entryDetails ?: "Pro Invite • Free Entry") }
  var prizePool by remember(initial?.id) { mutableStateOf(initial?.prizePool ?: "2,500 Coins") }
  var status by
    remember(initial?.id) { mutableStateOf(initial?.parsedStatus()?.name ?: EsportsStatus.UPCOMING.name) }

  val team1PhotoPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        encodeUriToLogoDataUri(context, uri)?.let { encoded -> team1Logo = encoded }
      }
    }
  val team2PhotoPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        encodeUriToLogoDataUri(context, uri)?.let { encoded -> team2Logo = encoded }
      }
    }

  val valid =
    tournamentName.trim().length >= 2 &&
      team1Name.trim().length >= 2 &&
      team2Name.trim().length >= 2 &&
      selectedMap.trim().length >= 2 &&
      matchDate.trim().length >= 2 &&
      matchTime.trim().length >= 2 &&
      prizePool.trim().isNotEmpty()

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(if (initial == null) "Create Esports Tournament" else "Edit Esports Tournament")
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = tournamentName,
          onValueChange = { tournamentName = it },
          label = { Text("1. Tournament Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("esports_tournament_name_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = team1Name,
            onValueChange = { team1Name = it },
            label = { Text("2. Team Name 1") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("esports_team1_input"),
          )
          OutlinedTextField(
            value = team2Name,
            onValueChange = { team2Name = it },
            label = { Text("3. Team Name 2") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("esports_team2_input"),
          )
        }

        // Team 1 Logo selector
        TeamLogoSelectorSection(
          title = "4a. Team 1 Logo",
          currentLogo = team1Logo,
          teamName = team1Name.ifBlank { "Team 1" },
          onLogoSelected = { team1Logo = it },
          onPickImage = {
            team1PhotoPicker.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          },
        )

        // Team 2 Logo selector
        TeamLogoSelectorSection(
          title = "4b. Team 2 Logo",
          currentLogo = team2Logo,
          teamName = team2Name.ifBlank { "Team 2" },
          onLogoSelected = { team2Logo = it },
          onPickImage = {
            team2PhotoPicker.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          },
        )

        Text(
          text = "5. Match Format",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          EsportsMatchFormat.entries.forEach { fmt ->
            FilterChip(
              selected = matchFormat == fmt.name,
              onClick = { matchFormat = fmt.name },
              label = { Text(fmt.label) },
            )
          }
        }

        Text(
          text = "6. Selected Map",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          FreeFireMap.ALL_NAMES.forEach { map ->
            FilterChip(
              selected = selectedMap.equals(map, ignoreCase = true),
              onClick = { selectedMap = map },
              label = { Text(map) },
            )
          }
        }
        OutlinedTextField(
          value = selectedMap,
          onValueChange = { selectedMap = it },
          label = { Text("Map Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = matchDate,
            onValueChange = { matchDate = it },
            label = { Text("7. Match Date") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = matchTime,
            onValueChange = { matchTime = it },
            label = { Text("8. Match Time") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }

        OutlinedTextField(
          value = entryDetails,
          onValueChange = { entryDetails = it },
          label = { Text("9. Entry Details") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = prizePool,
          onValueChange = { prizePool = it },
          label = { Text("10. Prize Pool") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        Text(
          text = "11. Tournament Status",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          EsportsStatus.ALL.forEach { st ->
            FilterChip(
              selected = status == st.name,
              onClick = { status = st.name },
              label = { Text(st.label) },
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            tournamentName,
            team1Name,
            team2Name,
            team1Logo,
            team2Logo,
            matchFormat,
            selectedMap,
            matchDate,
            matchTime,
            entryDetails,
            prizePool,
            status,
          )
        },
        enabled = valid,
        modifier = Modifier.testTag("esports_form_save_button"),
      ) {
        Text(if (initial == null) "Publish Match" else "Save Changes")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun TeamLogoSelectorSection(
  title: String,
  currentLogo: String,
  teamName: String,
  onLogoSelected: (String) -> Unit,
  onPickImage: () -> Unit,
) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant)
        .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        TeamLogoBadge(logoValue = currentLogo, teamName = teamName, size = 36.dp)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = title,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        )
      }
      OutlinedButton(onClick = onPickImage, shape = RoundedCornerShape(10.dp)) {
        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("Gallery")
      }
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      items(ESPORTS_LOGO_PRESETS) { preset ->
        val selected = currentLogo.equals(preset.id, ignoreCase = true)
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(10.dp))
              .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                else MaterialTheme.colorScheme.surface
              )
              .clickable { onLogoSelected(preset.id) }
              .padding(6.dp),
          contentAlignment = Alignment.Center,
        ) {
          TeamLogoBadge(logoValue = preset.id, teamName = preset.label, size = 32.dp)
        }
      }
    }
  }
}

@Composable
private fun EsportsScoresDialog(
  match: EsportsTournament,
  onDismiss: () -> Unit,
  onConfirm: (team1Score: Long, team2Score: Long, winnerTeamName: String, publishFinal: Boolean) -> Unit,
) {
  var s1Text by remember(match.id) { mutableStateOf(match.team1Score.toString()) }
  var s2Text by remember(match.id) { mutableStateOf(match.team2Score.toString()) }
  var selectedWinner by
    remember(match.id) {
      mutableStateOf(
        match.winnerTeamName.ifBlank { match.team1Name }
      )
    }

  val s1 = s1Text.toLongOrNull() ?: -1L
  val s2 = s2Text.toLongOrNull() ?: -1L
  val valid = s1 >= 0L && s2 >= 0L

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Esports Scores & Winner") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "${match.tournamentName} (${match.parsedFormat().label})",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = s1Text,
            onValueChange = { txt ->
              s1Text = txt
              val n1 = txt.toLongOrNull() ?: 0L
              if (n1 > s2.coerceAtLeast(0L)) selectedWinner = match.team1Name
            },
            label = { Text(match.team1Name) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = s2Text,
            onValueChange = { txt ->
              s2Text = txt
              val n2 = txt.toLongOrNull() ?: 0L
              if (n2 > s1.coerceAtLeast(0L)) selectedWinner = match.team2Name
            },
            label = { Text(match.team2Name) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Text("Declare Winning Team:", style = MaterialTheme.typography.labelMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
          RadioButton(
            selected = selectedWinner == match.team1Name,
            onClick = { selectedWinner = match.team1Name },
          )
          Text(match.team1Name)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          RadioButton(
            selected = selectedWinner == match.team2Name,
            onClick = { selectedWinner = match.team2Name },
          )
          Text(match.team2Name)
        }
      }
    },
    confirmButton = {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.End) {
        Button(
          onClick = { onConfirm(s1, s2, selectedWinner, true) },
          enabled = valid && selectedWinner.isNotBlank(),
        ) {
          Icon(Icons.Rounded.EmojiEvents, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Publish Final Results")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          TextButton(onClick = onDismiss) { Text("Cancel") }
          OutlinedButton(
            onClick = { onConfirm(s1, s2, selectedWinner, false) },
            enabled = valid,
          ) {
            Text("Save Live Score")
          }
        }
      }
    },
  )
}
