package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.MilitaryTech
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOutFromRtxBattle
import com.example.data.model.UiState
import com.example.data.repository.TournamentRepository
import com.example.ui.components.CoinBalancePill
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.ArenaScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.EsportsScreen
import com.example.ui.screens.MatchesScreen
import com.example.ui.screens.RtxSplashScreen
import com.example.ui.screens.WalletProfileScreen
import com.example.ui.theme.RtxBattleTheme
import com.example.ui.viewmodel.RtxBattleViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent { RtxBattleTheme { RtxBattleRoot() } }
  }
}

@Composable
fun RtxBattleRoot(auth: FirebaseAuth = Firebase.auth) {
  val currentUser by
    auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  var showSplash by remember { mutableStateOf(true) }

  Crossfade(
    targetState = showSplash,
    animationSpec = tween(durationMillis = 320),
    label = "splash_to_app",
  ) { displayingSplash ->
    if (displayingSplash) {
      RtxSplashScreen(
        onSplashFinished = { showSplash = false },
        durationMillis = 2400L,
      )
    } else {
      val user = currentUser
      if (user == null) {
        AuthScreen(onAuthSuccess = {})
      } else {
        val uid = user.uid
        key(uid) { AuthenticatedRtxBattleShell(user = user) }
      }
    }
  }
}

private enum class RtxTab(
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
) {
  ARENA("Arena", Icons.Rounded.EmojiEvents, Icons.Outlined.EmojiEvents),
  ESPORTS("Esports", Icons.Rounded.MilitaryTech, Icons.Outlined.MilitaryTech),
  MATCHES("Matches", Icons.Rounded.SportsEsports, Icons.Outlined.SportsEsports),
  WALLET("Wallet", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
  ADMIN("Admin", Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedRtxBattleShell(user: FirebaseUser) {
  val uid = user.uid
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val viewModel: RtxBattleViewModel =
    viewModel(
      key = uid,
      factory =
        viewModelFactory {
          initializer {
            val app =
              checkNotNull(this[APPLICATION_KEY]) {
                "APPLICATION_KEY missing from CreationExtras"
              }
            val databaseId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            RtxBattleViewModel(
              repository = TournamentRepository(db),
              currentUserId = uid,
              initialDisplayName = user.displayName ?: "RTX Player",
              initialEmail = user.email ?: "",
              initialPhotoUrl = user.photoUrl?.toString(),
              isEmailVerified = user.isEmailVerified,
            )
          }
        },
    )

  val profileState by viewModel.profileState.collectAsStateWithLifecycle()
  val tournamentsState by viewModel.tournamentsState.collectAsStateWithLifecycle()
  val adminTournamentsState by viewModel.adminTournamentsState.collectAsStateWithLifecycle()
  val esportsState by viewModel.esportsTournamentsState.collectAsStateWithLifecycle()
  val matchesState by viewModel.matchesState.collectAsStateWithLifecycle()
  val userTransactionsState by viewModel.userTransactionsState.collectAsStateWithLifecycle()
  val allPlayersState by viewModel.allPlayersState.collectAsStateWithLifecycle()
  val allTransactionsState by viewModel.allTransactionsState.collectAsStateWithLifecycle()
  val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
  val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
  val nowMillis by viewModel.nowMillis.collectAsStateWithLifecycle()
  val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
  val winnerNotification by viewModel.recentWinnerNotification.collectAsStateWithLifecycle()
  val showWelcomeBonus by viewModel.welcomeBonusNotification.collectAsStateWithLifecycle()

  var selectedTab by remember { mutableStateOf(RtxTab.ARENA) }
  val snackbarHostState = remember { SnackbarHostState() }

  val visibleTabs =
    remember(isAdmin) {
      if (isAdmin) {
        listOf(RtxTab.ARENA, RtxTab.ESPORTS, RtxTab.MATCHES, RtxTab.WALLET, RtxTab.ADMIN)
      } else {
        listOf(RtxTab.ARENA, RtxTab.ESPORTS, RtxTab.MATCHES, RtxTab.WALLET)
      }
    }

  if (selectedTab == RtxTab.ADMIN && !isAdmin) {
    selectedTab = RtxTab.ARENA
  }

  BackHandler(enabled = selectedTab != RtxTab.ARENA) { selectedTab = RtxTab.ARENA }

  LaunchedEffect(feedbackMessage) {
    feedbackMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      viewModel.dismissFeedback()
    }
  }

  val profile = (profileState as? UiState.Success)?.data
  val coinBalance = profile?.coinBalance ?: 0L

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      topBar = {
        TopAppBar(
          colors =
            TopAppBarDefaults.topAppBarColors(
              containerColor = MaterialTheme.colorScheme.background,
              titleContentColor = MaterialTheme.colorScheme.onBackground,
            ),
          title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Image(
                painter = painterResource(id = R.drawable.ic_rtx_emblem),
                contentDescription = "RTXBATTLE logo",
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop,
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = "RTXBATTLE",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              )
            }
          },
          actions = {
            CoinBalancePill(
              coins = coinBalance,
              modifier = Modifier.padding(end = 12.dp).testTag("topbar_coin_pill"),
            )
          },
        )
      },
      bottomBar = {
        if (!useRail) {
          NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            visibleTabs.forEach { tab ->
              val selected = selectedTab == tab
              NavigationBarItem(
                selected = selected,
                onClick = { selectedTab = tab },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.label,
                  )
                },
                label = { Text(tab.label) },
                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxHeight(),
          ) {
            Spacer(modifier = Modifier.weight(0.2f))
            visibleTabs.forEach { tab ->
              val selected = selectedTab == tab
              NavigationRailItem(
                selected = selected,
                onClick = { selectedTab = tab },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.label,
                  )
                },
                label = { Text(tab.label) },
                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}"),
              )
            }
            Spacer(modifier = Modifier.weight(1f))
          }
        }

        Box(
          modifier = Modifier.weight(1f).fillMaxHeight(),
          contentAlignment = Alignment.TopCenter,
        ) {
          Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxSize()) {
            when (selectedTab) {
              RtxTab.ARENA ->
                ArenaScreen(
                  profile = profile,
                  currentUserId = uid,
                  tournamentsState = tournamentsState,
                  isBusy = isBusy,
                  onJoinTournament = { viewModel.joinTournament(it) },
                  onCreateQuickMatch = { opponent, game, entry, prize, delaySec ->
                    viewModel.createQuickMatch(opponent, game, entry, prize, delaySec)
                  },
                  onNavigateToMatches = { selectedTab = RtxTab.MATCHES },
                )
              RtxTab.ESPORTS ->
                EsportsScreen(esportsState = esportsState)
              RtxTab.MATCHES ->
                MatchesScreen(
                  matchesState = matchesState,
                  currentUserId = uid,
                  nowMillis = nowMillis,
                  isBusy = isBusy,
                  onEndMatch = { matchId, p1, p2 -> viewModel.endMatch(matchId, p1, p2) },
                  onPublishNow = { matchId -> viewModel.publishMatchResultNow(matchId) },
                )
              RtxTab.WALLET ->
                WalletProfileScreen(
                  profileState = profileState,
                  transactionsState = userTransactionsState,
                  isAdmin = isAdmin,
                  isBusy = isBusy,
                  onUpdateProfile = { name, tag -> viewModel.updateProfile(name, tag) },
                  onSignOut = {
                    signOutFromRtxBattle(
                      credentialManager = credentialManager,
                      scope = scope,
                    )
                  },
                )
              RtxTab.ADMIN ->
                AdminPanelScreen(
                  playersState = allPlayersState,
                  tournamentsState = adminTournamentsState,
                  esportsState = esportsState,
                  matchesState = matchesState,
                  transactionsState = allTransactionsState,
                  isBusy = isBusy,
                  onAdjustCoins = { targetUid, amount, isCredit, reason ->
                    viewModel.adminAdjustCoins(targetUid, amount, isCredit, reason)
                  },
                  onVerifyMatch = { matchId, note -> viewModel.adminVerifyMatch(matchId, note) },
                  onCorrectMatch = { matchId, p1, p2, winnerUid, note ->
                    viewModel.adminCorrectMatch(matchId, p1, p2, winnerUid, note)
                  },
                  onCreateTournament = {
                    title,
                    game,
                    mode,
                    selectedMaps,
                    mapConfigs,
                    entry,
                    prize,
                    maxPlayers,
                    autoPublishSec,
                    publishImmediately ->
                    viewModel.adminCreateTournament(
                      title = title,
                      gameTitle = game,
                      mode = mode,
                      selectedMaps = selectedMaps,
                      mapConfigs = mapConfigs,
                      entryFeeCoins = entry,
                      prizePoolCoins = prize,
                      maxPlayers = maxPlayers,
                      autoPublishSeconds = autoPublishSec,
                      publishImmediately = publishImmediately,
                    )
                  },
                  onUpdateTournamentDetails = {
                    tournamentId,
                    title,
                    game,
                    mode,
                    selectedMaps,
                    mapConfigs,
                    entry,
                    prize,
                    maxPlayers,
                    autoPublishSec ->
                    viewModel.adminUpdateTournamentDetails(
                      tournamentId = tournamentId,
                      title = title,
                      gameTitle = game,
                      mode = mode,
                      selectedMaps = selectedMaps,
                      mapConfigs = mapConfigs,
                      entryFeeCoins = entry,
                      prizePoolCoins = prize,
                      maxPlayers = maxPlayers,
                      autoPublishSeconds = autoPublishSec,
                    )
                  },
                  onSetTournamentPublished = { tournamentId, published ->
                    viewModel.adminSetTournamentPublished(tournamentId, published)
                  },
                  onDeleteTournament = { tournamentId ->
                    viewModel.adminDeleteTournament(tournamentId)
                  },
                  onUpdateTournamentMapsAndRooms = { tournamentId, mapConfigs ->
                    viewModel.adminUpdateTournamentMapsAndRooms(tournamentId, mapConfigs)
                  },
                  onSaveMapResults = { tournamentId, mapIndex, entries ->
                    viewModel.adminSaveMapResults(tournamentId, mapIndex, entries)
                  },
                  onPublishTournamentResults = { tournamentId ->
                    viewModel.adminPublishFinalResultsAndDistributeRewards(tournamentId)
                  },
                  onCreateEsports = {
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
                    status ->
                    viewModel.adminCreateEsportsTournament(
                      tournamentName = tName,
                      team1Name = t1,
                      team2Name = t2,
                      team1Logo = logo1,
                      team2Logo = logo2,
                      matchFormat = fmt,
                      selectedMap = map,
                      matchDate = date,
                      matchTime = time,
                      entryDetails = entry,
                      prizePool = prize,
                      status = status,
                    )
                  },
                  onUpdateEsports = {
                    id,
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
                    status ->
                    viewModel.adminUpdateEsportsTournament(
                      esportsId = id,
                      tournamentName = tName,
                      team1Name = t1,
                      team2Name = t2,
                      team1Logo = logo1,
                      team2Logo = logo2,
                      matchFormat = fmt,
                      selectedMap = map,
                      matchDate = date,
                      matchTime = time,
                      entryDetails = entry,
                      prizePool = prize,
                      status = status,
                    )
                  },
                  onUpdateEsportsStatus = { id, status ->
                    viewModel.adminUpdateEsportsStatus(id, status)
                  },
                  onPublishEsportsScores = { id, s1, s2, winner, publishFinal ->
                    viewModel.adminPublishEsportsResults(id, s1, s2, winner, publishFinal)
                  },
                  onDeleteEsports = { id -> viewModel.adminDeleteEsportsTournament(id) },
                )
            }
          }
        }
      }
    }

    if (showWelcomeBonus) {
      AlertDialog(
        onDismissRequest = { viewModel.dismissWelcomeBonusNotification() },
        icon = {
          Icon(
            imageVector = Icons.Rounded.MonetizationOn,
            contentDescription = "Welcome Coins",
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(40.dp),
          )
        },
        title = {
          Text(
            text = "Welcome to RTXBATTLE!",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          )
        },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Congratulations! You received 25 welcome coins.",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.tertiary,
            )
            Text(
              text = "+25 Coins credited to your account as your Registration Bonus.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        },
        confirmButton = {
          Button(
            onClick = { viewModel.dismissWelcomeBonusNotification() },
            modifier = Modifier.testTag("dismiss_welcome_bonus_button"),
          ) {
            Text("Let's Play!")
          }
        },
      )
    }

    winnerNotification?.let { winTx ->
      AlertDialog(
        onDismissRequest = { viewModel.dismissWinnerNotification() },
        icon = {
          Icon(
            imageVector = Icons.Rounded.EmojiEvents,
            contentDescription = "Winner Trophy",
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(40.dp),
          )
        },
        title = {
          Text(
            text = "Winner Reward Credited!",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          )
        },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "+${winTx.amount} RTX Coins",
              style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.tertiary,
            )
            Text(
              text = winTx.reason.ifBlank { "Tournament / Match victory reward" },
              style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "Updated Wallet Balance: ${winTx.balanceAfter} Coins",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.secondary,
            )
          }
        },
        confirmButton = {
          Button(
            onClick = { viewModel.dismissWinnerNotification() },
            modifier = Modifier.testTag("dismiss_winner_notification_button"),
          ) {
            Text("Awesome!")
          }
        },
      )
    }
  }
}
