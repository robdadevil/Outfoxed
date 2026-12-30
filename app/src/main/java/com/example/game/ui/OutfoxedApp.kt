package com.example.game.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.game.achievements.AchievementRepository
import com.example.game.audio.SoundEffect
import com.example.game.audio.SoundManager
import com.example.game.leaderboard.LeaderboardRepository
import com.example.game.model.ClueStatus
import com.example.game.notifications.FoxReminderNotifier
import com.example.game.model.GameOutcome
import com.example.game.model.GameState
import com.example.game.model.TurnPhase
import com.example.game.multiplayer.OnlineMultiplayerRepository
import com.example.game.multiplayer.PlayGamesNameProvider
import com.example.game.multiplayer.PlayMode
import com.example.game.multiplayer.attemptAutoSignIn
import com.example.game.multiplayer.authStateFlow
import com.example.game.multiplayer.signOutGoogle
import com.example.game.ui.components.AchievementUnlockBanner
import com.example.game.ui.components.AchievementsDialog
import com.example.game.ui.components.ClueDecoderDialog
import com.example.game.ui.components.FoxTrackBar
import com.example.game.ui.components.HowToPlayDialog
import com.example.game.ui.components.LeaderboardDialog
import com.example.game.ui.components.SuspectDetailDialog
import com.example.game.ui.screens.BoardScreen
import com.example.game.ui.screens.CluesScreen
import com.example.game.ui.screens.GameOverDialog
import com.example.game.ui.screens.MultiplayerLobbyScreen
import com.example.game.ui.screens.SplashLoadingScreen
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun OutfoxedApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val soundManager = remember(context) { SoundManager(context) }
    val audioSettings by soundManager.settings.collectAsStateWithLifecycle()
    val isAudioReady by soundManager.isReady.collectAsStateWithLifecycle()
    val foxNotifier = remember(context) { FoxReminderNotifier(context) }
    val foxAlertState by foxNotifier.state.collectAsStateWithLifecycle()
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var showNotificationPrompt by remember { mutableStateOf(false) }
    var showNotificationSettingsHint by remember { mutableStateOf(false) }
    var latestGameForLifecycle by remember { mutableStateOf(GameState()) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        foxNotifier.markPrompted()
        foxNotifier.refreshPermissionState()
        if (granted) {
            foxNotifier.setAlertsEnabled(true)
        } else {
            showNotificationSettingsHint = true
        }
    }

    val requestOrToggleFoxAlerts = {
        foxNotifier.refreshPermissionState()
        val hasPermission = FoxReminderNotifier.hasPostNotificationPermission(context)
        when {
            hasPermission -> {
                foxNotifier.setAlertsEnabled(!foxNotifier.state.value.alertsEnabled)
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !foxNotifier.state.value.hasPromptedOnce -> {
                showNotificationPrompt = true
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                showNotificationSettingsHint = true
            }
            else -> {
                showNotificationSettingsHint = true
            }
        }
    }

    DisposableEffect(lifecycleOwner, soundManager, foxNotifier) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    soundManager.onForegroundChanged(true)
                    foxNotifier.refreshPermissionState()
                    foxNotifier.recordActivity()
                    foxNotifier.dismissActiveAlerts()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    soundManager.onForegroundChanged(false)
                    val g = latestGameForLifecycle
                    foxNotifier.scheduleBackgroundReminderIfNeeded(
                        isStarted = g.isStarted,
                        outcome = g.outcome,
                        foxPosition = g.foxPosition,
                        foxTrackLength = g.foxTrackLength,
                    )
                    foxNotifier.scheduleInactivityReminder()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            soundManager.release()
        }
    }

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
                    achievementRepository = AchievementRepository(appContext = app, db = db, auth = auth),
                    leaderboardRepository = LeaderboardRepository(appContext = app, db = db, auth = auth),
                )
            }
        },
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val game = uiState.game
    var showLeaveConfirm by remember { mutableStateOf(false) }
    var showAudioMenu by remember { mutableStateOf(false) }
    var previousGame by remember { mutableStateOf<GameState?>(null) }

    // Play tactile sound effects and fox escape reminders on game state transitions across all modes
    LaunchedEffect(game) {
        latestGameForLifecycle = game
        val prev = previousGame
        previousGame = game
        if (!game.isStarted) {
            foxNotifier.dismissActiveAlerts()
            return@LaunchedEffect
        }

        // First match started: gently offer Fox Escape Alerts permission once on Android 13+
        if (prev?.isStarted != true &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !FoxReminderNotifier.hasPostNotificationPermission(context) &&
            !foxAlertState.hasPromptedOnce
        ) {
            showNotificationPrompt = true
        }

        if (prev == null || prev.culpritId != game.culpritId) {
            foxNotifier.resetTrackingForNewMatch(game.culpritId)
        }

        if (game.outcome != GameOutcome.ONGOING) {
            foxNotifier.dismissActiveAlerts()
        } else if (prev != null && game.foxPosition > prev.foxPosition) {
            foxNotifier.maybeNotifyFoxGettingClose(
                culpritId = game.culpritId,
                foxPosition = game.foxPosition,
                foxTrackLength = game.foxTrackLength,
                outcome = game.outcome,
            )
        }

        if (prev == null) return@LaunchedEffect

        if (game.outcome != prev.outcome && game.outcome != GameOutcome.ONGOING) {
            if (game.outcome == GameOutcome.WON) {
                soundManager.playSfx(SoundEffect.GAME_WIN)
            } else {
                soundManager.playSfx(SoundEffect.GAME_LOSE)
            }
            return@LaunchedEffect
        }

        val rolledNow = game.rollSerial != prev.rollSerial && game.rollSerial > 0
        if (rolledNow) {
            soundManager.playSfx(SoundEffect.DICE_ROLL)
            if (game.phase == TurnPhase.MOVING_DETECTIVE || game.phase == TurnPhase.REVEALING_SUSPECTS) {
                delay(240L)
                soundManager.playSfx(SoundEffect.DICE_MATCH)
            } else if (game.foxPosition > prev.foxPosition) {
                delay(240L)
                soundManager.playSfx(SoundEffect.FOX_ADVANCE)
            }
            return@LaunchedEffect
        }

        if (game.decoderRevealed && !prev.decoderRevealed) {
            val trait = game.activeDecoderTrait
            val matched = trait != null && game.decodedTraits[trait] == ClueStatus.PRESENT
            soundManager.playSfx(if (matched) SoundEffect.DECODER_MATCH else SoundEffect.DECODER_MISS)
        } else if (game.phase == TurnPhase.DECODING_CLUE && prev.phase != TurnPhase.DECODING_CLUE) {
            soundManager.playSfx(SoundEffect.CLUE_PICKUP)
        } else if (game.detectives.map { it.position } != prev.detectives.map { it.position } &&
            prev.isStarted && prev.culpritId == game.culpritId
        ) {
            soundManager.playSfx(SoundEffect.PAWN_STEP)
        } else if (game.revealedSuspectCount > prev.revealedSuspectCount && prev.culpritId == game.culpritId) {
            soundManager.playSfx(SoundEffect.SUSPECT_FLIP)
        } else if (game.suspects.count { it.isRuledOut } > prev.suspects.count { it.isRuledOut } &&
            prev.culpritId == game.culpritId
        ) {
            soundManager.playSfx(SoundEffect.RULE_OUT)
        } else if (game.foxPosition > prev.foxPosition && prev.culpritId == game.culpritId) {
            soundManager.playSfx(SoundEffect.FOX_ADVANCE)
        }
    }

    LaunchedEffect(uiState.achievements.activeToast) {
        if (uiState.achievements.activeToast != null) {
            soundManager.playSfx(SoundEffect.ACHIEVEMENT_UNLOCK)
        }
    }

    LaunchedEffect(currentUser?.uid) {
        if (currentUser != null) {
            viewModel.syncAchievementsWithCloud()
            if (uiState.showLeaderboard) {
                viewModel.refreshLeaderboard()
            }
        } else {
            viewModel.stopLeaderboardObserver()
        }
    }

    LaunchedEffect(currentUser?.uid, uiState.playMode) {
        if (currentUser != null) {
            val identity = PlayGamesNameProvider.resolveOnlineName(
                context = context,
                firebaseUser = currentUser,
                promptSignInIfNeeded = false,
            )
            viewModel.updateOnlineIdentity(identity)
            viewModel.syncLeaderboardWithCloud()
        } else {
            viewModel.updateOnlineIdentity(
                PlayGamesNameProvider.fallbackFromGoogleUser(context, null)
            )
        }
    }

    Crossfade(
        targetState = showSplash,
        animationSpec = tween(durationMillis = 480),
        label = "splash_to_app_crossfade",
    ) { showingSplash ->
        if (showingSplash) {
            SplashLoadingScreen(
                isAudioReady = isAudioReady,
                onFinished = { showSplash = false },
            )
            return@Crossfade
        }

        when (uiState.screen) {
        ScreenDestination.TITLE -> {
            TitleScreen(
                selectedPlayMode = uiState.playMode,
                selectedPlayerCount = uiState.selectedPlayerCount,
                selectedDifficulty = uiState.selectedDifficulty,
                onSelectPlayMode = {
                    soundManager.playSfx(SoundEffect.UI_TAP)
                    viewModel.selectPlayMode(it)
                },
                onSelectPlayerCount = {
                    soundManager.playSfx(SoundEffect.UI_TAP)
                    viewModel.setPlayerCount(it)
                },
                onSelectDifficulty = {
                    soundManager.playSfx(SoundEffect.UI_TAP)
                    viewModel.setDifficulty(it)
                },
                onStartLocalGame = {
                    soundManager.playSfx(SoundEffect.UI_TAP)
                    viewModel.startLocalGame()
                },
                onOpenLobby = { mode ->
                    soundManager.playSfx(SoundEffect.UI_TAP)
                    viewModel.openLobby(mode)
                },
                onShowRules = {
                    soundManager.playSfx(SoundEffect.UI_TAP)
                    viewModel.toggleHowToPlay(true)
                },
                localPlayerNames = uiState.localPlayerNames,
                onLocalPlayerNameChange = viewModel::setLocalPlayerName,
                unlockedAchievements = uiState.achievements.unlockedCount,
                totalAchievements = uiState.achievements.totalCount,
                onShowAchievements = {
                    soundManager.playSfx(SoundEffect.UI_TAP)
                    viewModel.toggleAchievements(true)
                },
                onShowLeaderboard = {
                    soundManager.playSfx(SoundEffect.UI_TAP)
                    viewModel.toggleLeaderboard(true)
                },
                musicMuted = audioSettings.musicMuted,
                sfxMuted = audioSettings.sfxMuted,
                alertsActive = foxAlertState.isActive,
                onToggleMusicMute = soundManager::toggleMusicMute,
                onToggleSfxMute = soundManager::toggleSfxMute,
                onToggleAlerts = {
                    soundManager.playSfx(SoundEffect.UI_TAP)
                    requestOrToggleFoxAlerts()
                },
            )
        }

        ScreenDestination.LOBBY -> {
            MultiplayerLobbyScreen(
                uiState = uiState,
                isSignedIn = currentUser != null,
                signedInEmail = currentUser?.email,
                onAuthSuccess = {
                    scope.launch {
                        val identity = PlayGamesNameProvider.resolveOnlineName(
                            context = context,
                            firebaseUser = auth.currentUser,
                            promptSignInIfNeeded = true,
                        )
                        viewModel.updateOnlineIdentity(identity)
                    }
                },
                onSignOut = {
                    viewModel.stopLeaderboardObserver()
                    viewModel.leaveMultiplayerSession(goHome = false)
                    signOutGoogle(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = { viewModel.returnToTitle() },
                    )
                },
                onPlayerNameChange = viewModel::setPlayerName,
                onRenameWifiPlayer = viewModel::renameWifiPlayer,
                onRefreshPlayGamesName = {
                    scope.launch {
                        val identity = PlayGamesNameProvider.resolveOnlineName(
                            context = context,
                            firebaseUser = auth.currentUser,
                            promptSignInIfNeeded = true,
                        )
                        viewModel.updateOnlineIdentity(identity)
                    }
                },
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
                allSoundsMuted = audioSettings.allMuted,
                onToggleMuteAll = soundManager::toggleMuteAll,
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
                                        Box {
                                            IconButton(
                                                onClick = { showAudioMenu = true },
                                                modifier = Modifier.testTag("toolbar_audio_button"),
                                            ) {
                                                Icon(
                                                    imageVector = if (audioSettings.allMuted) {
                                                        Icons.AutoMirrored.Rounded.VolumeOff
                                                    } else {
                                                        Icons.AutoMirrored.Rounded.VolumeUp
                                                    },
                                                    contentDescription = if (audioSettings.allMuted) "Audio muted" else "Audio settings",
                                                    tint = if (audioSettings.allMuted) ParchmentCream.copy(alpha = 0.55f) else BrassGoldBright,
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = showAudioMenu,
                                                onDismissRequest = { showAudioMenu = false },
                                                containerColor = ParchmentCream,
                                            ) {
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            if (audioSettings.musicMuted) "Unmute Music" else "Mute Music",
                                                            color = EspressoInk,
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = if (audioSettings.musicMuted) Icons.Rounded.MusicOff else Icons.Rounded.MusicNote,
                                                            contentDescription = null,
                                                            tint = ForestGreenDeep,
                                                        )
                                                    },
                                                    onClick = { soundManager.toggleMusicMute() },
                                                    modifier = Modifier.testTag("audio_menu_music_toggle"),
                                                )
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            if (audioSettings.sfxMuted) "Unmute Sound FX" else "Mute Sound FX",
                                                            color = EspressoInk,
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = if (audioSettings.sfxMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                                            contentDescription = null,
                                                            tint = ForestGreenDeep,
                                                        )
                                                    },
                                                    onClick = { soundManager.toggleSfxMute() },
                                                    modifier = Modifier.testTag("audio_menu_sfx_toggle"),
                                                )
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            if (audioSettings.allMuted) "Unmute All" else "Mute All",
                                                            color = FoxRusset,
                                                            fontWeight = FontWeight.Bold,
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = if (audioSettings.allMuted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                                            contentDescription = null,
                                                            tint = FoxRusset,
                                                        )
                                                    },
                                                    onClick = {
                                                        soundManager.toggleMuteAll()
                                                        showAudioMenu = false
                                                    },
                                                    modifier = Modifier.testTag("audio_menu_all_toggle"),
                                                )
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            if (foxAlertState.isActive) "Mute Fox Alerts" else "Enable Fox Alerts",
                                                            color = ForestGreenDeep,
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = if (foxAlertState.isActive) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                                                            contentDescription = null,
                                                            tint = ForestGreenDeep,
                                                        )
                                                    },
                                                    onClick = {
                                                        showAudioMenu = false
                                                        requestOrToggleFoxAlerts()
                                                    },
                                                    modifier = Modifier.testTag("alerts_menu_toggle"),
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { viewModel.toggleLeaderboard(true) },
                                            modifier = Modifier.testTag("toolbar_leaderboard_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Leaderboard,
                                                contentDescription = "Live leaderboard",
                                                tint = BrassGoldBright,
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.toggleAchievements(true) },
                                            modifier = Modifier.testTag("toolbar_achievements_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.EmojiEvents,
                                                contentDescription = "Achievements",
                                                tint = BrassGoldBright,
                                            )
                                        }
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
            earnedAchievements = uiState.achievements.newlyUnlockedThisMatch,
            onViewAchievements = { viewModel.toggleAchievements(true) },
            onPlayAgain = viewModel::handlePlayAgain,
            onReturnToTitle = viewModel::returnToTitle,
        )
    }

    // Achievements Modal
    if (uiState.showAchievements) {
        AchievementsDialog(
            snapshot = uiState.achievements,
            isCloudSynced = currentUser != null,
            onDismiss = { viewModel.toggleAchievements(false) },
        )
    }

    // Live Leaderboard Modal
    if (uiState.showLeaderboard) {
        val syncPlayGamesTag = {
            scope.launch {
                val identity = PlayGamesNameProvider.resolveOnlineName(
                    context = context,
                    firebaseUser = auth.currentUser,
                    promptSignInIfNeeded = true,
                )
                viewModel.updateOnlineIdentity(identity)
                viewModel.refreshLeaderboard()
            }
        }
        LaunchedEffect(currentUser?.uid, uiState.isPlayGamesConfigured) {
            if (currentUser != null && uiState.isPlayGamesConfigured &&
                uiState.onlineNameSource != com.example.game.multiplayer.OnlineNameSource.PLAY_GAMES
            ) {
                val identity = PlayGamesNameProvider.resolveOnlineName(
                    context = context,
                    firebaseUser = auth.currentUser,
                    promptSignInIfNeeded = true,
                )
                viewModel.updateOnlineIdentity(identity)
            }
        }
        LeaderboardDialog(
            state = uiState.leaderboard,
            isSignedIn = currentUser != null,
            currentUid = currentUser?.uid,
            publicDisplayName = viewModel.resolveLeaderboardDisplayName(currentUser?.uid.orEmpty()),
            nameSource = uiState.onlineNameSource,
            isPlayGamesConfigured = uiState.isPlayGamesConfigured,
            onSyncPlayGamesName = { syncPlayGamesTag() },
            onSelectCategory = viewModel::selectLeaderboardCategory,
            onRefresh = { syncPlayGamesTag() },
            onAuthSuccess = { syncPlayGamesTag() },
            onAuthError = viewModel::setLeaderboardError,
            onDismiss = { viewModel.toggleLeaderboard(false) },
        )
    }

    // Floating Achievement Unlock Toast Banner
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        AchievementUnlockBanner(
            achievementId = uiState.achievements.activeToast,
            onClick = {
                viewModel.dismissAchievementToast()
                viewModel.toggleAchievements(true)
            },
            onDismiss = viewModel::dismissAchievementToast,
        )
    }

    // How To Play Modal
    if (uiState.showHowToPlay) {
        HowToPlayDialog(onDismiss = { viewModel.toggleHowToPlay(false) })
    }

    // Fox Escape Alerts Permission Prompt Dialog
    if (showNotificationPrompt) {
        AlertDialog(
            onDismissRequest = {
                showNotificationPrompt = false
                foxNotifier.markPrompted()
            },
            containerColor = ParchmentCream,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = FoxRusset,
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.fox_alert_permission_title),
                    color = EspressoInk,
                    style = MaterialTheme.typography.headlineMedium,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.fox_alert_permission_body),
                    color = WalnutMuted,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNotificationPrompt = false
                        foxNotifier.markPrompted()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            foxNotifier.setAlertsEnabled(true)
                        }
                    },
                    modifier = Modifier.testTag("fox_alerts_allow_button"),
                    colors = ButtonDefaults.textButtonColors(contentColor = ForestGreenLight),
                ) {
                    Text(stringResource(R.string.fox_alert_allow), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showNotificationPrompt = false
                        foxNotifier.markPrompted()
                    },
                    modifier = Modifier.testTag("fox_alerts_not_now_button"),
                    colors = ButtonDefaults.textButtonColors(contentColor = WalnutMuted),
                ) {
                    Text(stringResource(R.string.fox_alert_not_now))
                }
            },
        )
    }

    // Gentle Settings Shortcut if Notification Permission is Denied
    if (showNotificationSettingsHint) {
        AlertDialog(
            onDismissRequest = { showNotificationSettingsHint = false },
            containerColor = ParchmentCream,
            title = {
                Text(
                    text = stringResource(R.string.fox_alert_permission_title),
                    color = EspressoInk,
                    style = MaterialTheme.typography.headlineMedium,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.fox_alert_settings_hint),
                    color = WalnutMuted,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNotificationSettingsHint = false
                        foxNotifier.openSystemNotificationSettings(context)
                    },
                    modifier = Modifier.testTag("fox_alerts_open_settings_button"),
                    colors = ButtonDefaults.textButtonColors(contentColor = ForestGreenLight),
                ) {
                    Text(stringResource(R.string.fox_alert_open_settings), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showNotificationSettingsHint = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = WalnutMuted),
                ) {
                    Text("Close")
                }
            },
        )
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
