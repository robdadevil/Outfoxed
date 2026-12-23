package com.example.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.example.R
import com.example.game.model.ClueStatus
import com.example.game.model.GameOutcome
import com.example.game.model.TurnPhase
import com.example.game.multiplayer.OnlineMultiplayerRepository
import com.example.game.multiplayer.PlayMode
import com.example.game.multiplayer.attemptAutoSignIn
import com.example.game.multiplayer.authStateFlow
import com.example.game.multiplayer.signOutGoogle
import com.example.game.ui.components.ClueDecoderDialog
import com.example.game.ui.components.FoxTrackBar
import com.example.game.ui.components.HowToPlayDialog
import com.example.game.ui.components.SuspectDetailDialog
import com.example.game.ui.screens.BoardScreen
import com.example.game.ui.screens.CluesScreen
import com.example.game.ui.screens.GameOverDialog
import com.example.game.ui.screens.MultiplayerLobbyScreen
import com.example.game.ui.screens.SuspectsScreen
import com.example.game.ui.screens.TitleScreen
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.ForestGreenDeep
import com.example.ui.theme.ForestGreenLight
import com.example.ui.theme.FoxRusset
import com.example.ui.theme.ParchmentCream
import com.example.ui.theme.SlateTeal
import com.example.ui.theme.WalnutMuted
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun OutfoxedApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope,
            )
        }
    }

    val viewModelKey = "outfoxed_main_vm"
    val viewModel: GameViewModel = viewModel(
        key = viewModelKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                GameViewModel(
                    appContext = app,
                    onlineRepository = OnlineMultiplayerRepository(db = db, auth = auth),
                )
            }
        },
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val game = uiState.game
    var showLeaveConfirm by remember { mutableStateOf(false) }

    when (uiState.screen) {
        ScreenDestination.TITLE -> {
            TitleScreen(
                selectedPlayMode = uiState.playMode,
                selectedPlayerCount = uiState.selectedPlayerCount,
                selectedDifficulty = uiState.selectedDifficulty,
                onSelectPlayMode = viewModel::selectPlayMode,
                onSelectPlayerCount = viewModel::setPlayerCount,
                onSelectDifficulty = viewModel::setDifficulty,
                onStartLocalGame = viewModel::startLocalGame,
                onOpenLobby = { mode ->
                    val defaultName = if (mode == PlayMode.ONLINE) {
                        currentUser?.displayName?.substringBefore(" ").orEmpty()
                    } else ""
                    viewModel.openLobby(mode, defaultDisplayName = defaultName)
                },
                onShowRules = { viewModel.toggleHowToPlay(true) },
            )
        }

        ScreenDestination.LOBBY -> {
            MultiplayerLobbyScreen(
                uiState = uiState,
                isSignedIn = currentUser != null,
                signedInEmail = currentUser?.email,
                onAuthSuccess = {
                    val first = auth.currentUser?.displayName?.substringBefore(" ").orEmpty()
                    if (first.isNotBlank() && uiState.playerName.isBlank()) {
                        viewModel.setPlayerName(first)
                    }
                },
                onSignOut = {
                    viewModel.leaveMultiplayerSession(goHome = false)
                    signOutGoogle(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = { viewModel.returnToTitle() },
                    )
                },
                onPlayerNameChange = viewModel::setPlayerName,
                onDifficultyChange = viewModel::setDifficulty,
                onHostRoom = {
                    if (uiState.playMode == PlayMode.WIFI_LAN) viewModel.hostWifiRoom()
                    else viewModel.hostOnlineRoom()
                },
                onJoinOnlineCode = viewModel::joinOnlineRoom,
                onJoinLanRoom = viewModel::joinWifiRoom,
                onJoinLanManual = viewModel::joinWifiManualAddress,
                onRefreshLan = viewModel::refreshLanDiscovery,
                onStartMatch = viewModel::startMultiplayerMatch,
                onBack = { viewModel.returnToTitle() },
                onClearError = viewModel::clearError,
            )
        }

        ScreenDestination.GAME -> {
            BackHandler {
                if (uiState.selectedTab != AppTab.BOARD) {
                    viewModel.selectTab(AppTab.BOARD)
                } else {
                    showLeaveConfirm = true
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    painter = painterResource(id = R.drawable.img_parlor_table),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isExpanded = maxWidth >= 700.dp

                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        topBar = {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ForestGreenDeep.copy(alpha = 0.9f))
                                    .windowInsetsPadding(WindowInsets.statusBars)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = "Outfoxed",
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = BrassGoldBright,
                                        )
                                        if (uiState.isMultiplayer) {
                                            val badgeColor = if (uiState.isMyTurn) BrassGoldBright else SlateTeal
                                            val badgeTextColor = if (uiState.isMyTurn) EspressoInk else ParchmentCream
                                            val modeTag = if (uiState.playMode == PlayMode.ONLINE && uiState.roomCode.isNotBlank()) {
                                                uiState.roomCode
                                            } else if (uiState.playMode == PlayMode.WIFI_LAN) "Wi-Fi" else ""
                                            Surface(
                                                color = badgeColor,
                                                shape = RoundedCornerShape(10.dp),
                                            ) {
                                                Text(
                                                    text = if (uiState.isMyTurn) "Your Turn • $modeTag"
                                                    else "${uiState.myPlayerName} • $modeTag",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = badgeTextColor,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                )
                                            }
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { viewModel.toggleHowToPlay(true) },
                                            modifier = Modifier.testTag("toolbar_rules_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.HelpOutline,
                                                contentDescription = "How to play",
                                                tint = ParchmentCream,
                                            )
                                        }
                                        IconButton(
                                            onClick = { showLeaveConfirm = true },
                                            modifier = Modifier.testTag("toolbar_new_game_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = "Leave or restart game",
                                                tint = ParchmentCream,
                                            )
                                        }
                                    }
                                }
                                FoxTrackBar(
                                    foxPosition = game.foxPosition,
                                    trackLength = game.foxTrackLength,
                                )
                            }
                        },
                        bottomBar = {
                            if (!isExpanded) {
                                NavigationBar(
                                    containerColor = ForestGreenDeep.copy(alpha = 0.96f),
                                    contentColor = ParchmentCream,
                                    windowInsets = WindowInsets.navigationBars,
                                ) {
                                    AppTab.entries.forEach { tab ->
                                        val selected = uiState.selectedTab == tab
                                        val icon = when (tab) {
                                            AppTab.BOARD -> Icons.Rounded.GridView
                                            AppTab.SUSPECTS -> Icons.Rounded.People
                                            AppTab.CLUES -> Icons.Rounded.MenuBook
                                        }
                                        val showRevealBadge = tab == AppTab.SUSPECTS &&
                                            uiState.isMyTurn &&
                                            game.phase == TurnPhase.REVEALING_SUSPECTS &&
                                            game.suspectsToReveal > 0

                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { viewModel.selectTab(tab) },
                                            modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                                            icon = {
                                                if (showRevealBadge) {
                                                    BadgedBox(
                                                        badge = {
                                                            Badge(containerColor = FoxRusset) {
                                                                Text("${game.suspectsToReveal}")
                                                            }
                                                        }
                                                    ) {
                                                        Icon(icon, contentDescription = tab.label)
                                                    }
                                                } else {
                                                    Icon(icon, contentDescription = tab.label)
                                                }
                                            },
                                            label = {
                                                Text(
                                                    text = if (tab == AppTab.CLUES && game.decodedCount > 0) {
                                                        "${tab.label} (${game.decodedCount})"
                                                    } else tab.label
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = EspressoInk,
                                                selectedTextColor = BrassGoldBright,
                                                indicatorColor = BrassGoldBright,
                                                unselectedIconColor = ParchmentCream.copy(alpha = 0.72f),
                                                unselectedTextColor = ParchmentCream.copy(alpha = 0.72f),
                                            ),
                                        )
                                    }
                                }
                            }
                        },
                    ) { innerPadding ->
                        if (isExpanded) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                                    .padding(horizontal = 8.dp),
                            ) {
                                BoardScreen(
                                    game = game,
                                    isMyTurn = uiState.isMyTurn,
                                    onTileClick = viewModel::moveDetectiveTo,
                                    onChooseAction = viewModel::chooseAction,
                                    onRollDice = viewModel::rollDice,
                                    onAcknowledgeFox = viewModel::acknowledgeFoxAdvance,
                                    onFinishTurnEarly = viewModel::finishTurnEarly,
                                    onOpenSuspectsTab = {},
                                    modifier = Modifier
                                        .weight(0.46f)
                                        .fillMaxHeight(),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                SuspectsScreen(
                                    game = game,
                                    isMyTurn = uiState.isMyTurn,
                                    onSuspectClick = viewModel::onSuspectClicked,
                                    onAutoRuleOut = viewModel::autoRuleOutConflicts,
                                    modifier = Modifier
                                        .weight(0.54f)
                                        .fillMaxHeight(),
                                )
                            }
                        } else {
                            Crossfade(
                                targetState = uiState.selectedTab,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding),
                                label = "tab_crossfade",
                            ) { tab ->
                                when (tab) {
                                    AppTab.BOARD -> BoardScreen(
                                        game = game,
                                        isMyTurn = uiState.isMyTurn,
                                        onTileClick = viewModel::moveDetectiveTo,
                                        onChooseAction = viewModel::chooseAction,
                                        onRollDice = viewModel::rollDice,
                                        onAcknowledgeFox = viewModel::acknowledgeFoxAdvance,
                                        onFinishTurnEarly = viewModel::finishTurnEarly,
                                        onOpenSuspectsTab = { viewModel.selectTab(AppTab.SUSPECTS) },
                                    )
                                    AppTab.SUSPECTS -> SuspectsScreen(
                                        game = game,
                                        isMyTurn = uiState.isMyTurn,
                                        onSuspectClick = viewModel::onSuspectClicked,
                                        onAutoRuleOut = viewModel::autoRuleOutConflicts,
                                    )
                                    AppTab.CLUES -> CluesScreen(game = game)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Interactive Sliding Brass Clue Decoder Modal
    val decoderTrait = game.activeDecoderTrait
    if (uiState.screen == ScreenDestination.GAME && game.phase == TurnPhase.DECODING_CLUE && decoderTrait != null) {
        val status = game.decodedTraits[decoderTrait] ?: ClueStatus.UNKNOWN
        ClueDecoderDialog(
            trait = decoderTrait,
            isRevealed = game.decoderRevealed,
            status = status,
            isMyTurn = uiState.isMyTurn,
            onReveal = viewModel::revealDecoder,
            onDismiss = viewModel::closeDecoder,
        )
    }

    // Suspect Detail & Accusation Dialog
    val inspectedId = uiState.inspectedSuspectId
    val inspectedSuspect = if (inspectedId != null) {
        game.suspects.firstOrNull { it.suspect.id == inspectedId }
    } else null
    if (uiState.screen == ScreenDestination.GAME && inspectedSuspect != null && game.outcome == GameOutcome.ONGOING) {
        SuspectDetailDialog(
            suspectState = inspectedSuspect,
            decodedTraits = game.decodedTraits,
            canAccuse = uiState.isMyTurn,
            onToggleRuleOut = { viewModel.toggleRuleOut(inspectedSuspect.suspect.id) },
            onAccuse = { viewModel.accuseSuspect(inspectedSuspect.suspect.id) },
            onDismiss = viewModel::dismissSuspectDetail,
        )
    }

    // Game Over Overlay
    if (uiState.screen == ScreenDestination.GAME && game.isStarted && game.outcome != GameOutcome.ONGOING) {
        GameOverDialog(
            game = game,
            onPlayAgain = viewModel::handlePlayAgain,
            onReturnToTitle = viewModel::returnToTitle,
        )
    }

    // How To Play Modal
    if (uiState.showHowToPlay) {
        HowToPlayDialog(onDismiss = { viewModel.toggleHowToPlay(false) })
    }

    // Confirm Leave / Restart
    if (showLeaveConfirm) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirm = false },
            containerColor = ParchmentCream,
            title = {
                Text(
                    if (uiState.isMultiplayer) "Leave Match?" else "Start Fresh?",
                    color = EspressoInk,
                    style = MaterialTheme.typography.headlineMedium,
                )
            },
            text = {
                Text(
                    if (uiState.isMultiplayer) {
                        "Leave this multiplayer room and return to the main menu?"
                    } else {
                        "Do you want to restart the investigation or return to the main menu?"
                    },
                    color = WalnutMuted,
                )
            },
            confirmButton = {
                if (!uiState.isMultiplayer || uiState.playMode == PlayMode.WIFI_LAN && uiState.isHost) {
                    TextButton(
                        onClick = {
                            showLeaveConfirm = false
                            viewModel.handlePlayAgain()
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = ForestGreenLight),
                    ) {
                        Text("Restart")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showLeaveConfirm = false
                        viewModel.returnToTitle()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = FoxRusset),
                ) {
                    Text("Main Menu")
                }
            },
        )
    }
}
