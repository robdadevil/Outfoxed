package com.example.game.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.achievements.AchievementEvaluator
import com.example.game.achievements.AchievementId
import com.example.game.achievements.AchievementRepository
import com.example.game.achievements.AchievementSnapshot
import com.example.game.leaderboard.LeaderboardCalculator
import com.example.game.leaderboard.LeaderboardCategory
import com.example.game.leaderboard.LeaderboardPeriodClock
import com.example.game.leaderboard.LeaderboardRepository
import com.example.game.leaderboard.LeaderboardUiState
import com.example.game.logic.GameEngine
import com.example.game.model.Difficulty
import com.example.game.model.GameOutcome
import com.example.game.model.GameState
import com.example.game.model.GridPos
import com.example.game.model.TurnAction
import com.example.game.model.TurnPhase
import com.example.game.multiplayer.ActionType
import com.example.game.multiplayer.DEFAULT_LOCAL_DETECTIVE_NAMES
import com.example.game.multiplayer.DiscoveredLanRoom
import com.example.game.multiplayer.LanEvent
import com.example.game.multiplayer.LobbyPlayer
import com.example.game.multiplayer.MAX_PLAYER_NAME_LENGTH
import com.example.game.multiplayer.OnlineMultiplayerRepository
import com.example.game.multiplayer.OnlineNameSource
import com.example.game.multiplayer.OnlineProfileIdentity
import com.example.game.multiplayer.PlayMode
import com.example.game.multiplayer.PlayerAction
import com.example.game.multiplayer.PlayerNameStore
import com.example.game.multiplayer.WifiLanManager
import com.example.game.multiplayer.sanitizePlayerName
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    BOARD("Board"),
    SUSPECTS("Suspects"),
    CLUES("Clues"),
}

enum class ScreenDestination {
    TITLE,
    LOBBY,
    GAME,
}

data class OutfoxedUiState(
    val screen: ScreenDestination = ScreenDestination.TITLE,
    val playMode: PlayMode = PlayMode.LOCAL,
    val game: GameState = GameState(),
    val selectedTab: AppTab = AppTab.BOARD,
    val selectedPlayerCount: Int = 2,
    val selectedDifficulty: Difficulty = Difficulty.STANDARD,
    val inspectedSuspectId: String? = null,
    val showHowToPlay: Boolean = false,
    val showAchievements: Boolean = false,
    val achievements: AchievementSnapshot = AchievementSnapshot(),
    val showLeaderboard: Boolean = false,
    val leaderboard: LeaderboardUiState = LeaderboardUiState(),
    // Player naming & profile state
    val localPlayerNames: List<String> = DEFAULT_LOCAL_DETECTIVE_NAMES,
    val playerName: String = "",
    val onlinePlayerName: String = "Detective",
    val onlineNameSource: OnlineNameSource = OnlineNameSource.DEFAULT,
    val isPlayGamesConfigured: Boolean = false,
    // Multiplayer lobby & session state
    val roomCode: String = "",
    val lanHostAddress: String = "",
    val isInLobby: Boolean = false,
    val isHost: Boolean = false,
    val mySeatIndex: Int = 0,
    val lobbyPlayers: List<LobbyPlayer> = emptyList(),
    val discoveredLanRooms: List<DiscoveredLanRoom> = emptyList(),
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
) {
    val isMultiplayer: Boolean
        get() = playMode != PlayMode.LOCAL

    val isMyTurn: Boolean
        get() = !isMultiplayer || game.currentDetectiveIndex == mySeatIndex

    val myPlayerName: String
        get() = lobbyPlayers.firstOrNull { it.seatIndex == mySeatIndex }?.displayName
            ?: game.detectives.getOrNull(mySeatIndex)?.name
            ?: "You"
}

class GameViewModel(
    appContext: Context,
    private val onlineRepository: OnlineMultiplayerRepository,
    private val achievementRepository: AchievementRepository,
    private val leaderboardRepository: LeaderboardRepository,
    private val engine: GameEngine = GameEngine(),
) : ViewModel() {

    private val nameStore = PlayerNameStore(appContext)
    private val _uiState = MutableStateFlow(
        OutfoxedUiState(
            localPlayerNames = nameStore.loadLocalNames(),
            playerName = nameStore.loadWifiName(),
        )
    )
    val uiState: StateFlow<OutfoxedUiState> = _uiState.asStateFlow()

    private val lanManager = WifiLanManager(
        context = appContext.applicationContext,
        scope = viewModelScope,
        onEvent = ::handleLanEvent,
    )

    private var onlineRoomJob: Job? = null
    private var onlineActionsJob: Job? = null
    private var lanDiscoveryJob: Job? = null
    private var achievementToastJob: Job? = null
    private var leaderboardJob: Job? = null
    private val processedActionIds = mutableSetOf<String>()
    private val awardedInCurrentMatch = mutableSetOf<AchievementId>()
    private val toastQueue = ArrayDeque<AchievementId>()
    private var lastMatchCulpritId: String = ""
    private var recordedOutcomeCulpritId: String = ""

    init {
        lanDiscoveryJob = viewModelScope.launch {
            lanManager.discoveredRooms.collect { rooms ->
                _uiState.update { it.copy(discoveredLanRooms = rooms) }
            }
        }
        viewModelScope.launch {
            achievementRepository.records.collect { records ->
                _uiState.update { current ->
                    current.copy(achievements = current.achievements.copy(records = records))
                }
            }
        }
        viewModelScope.launch {
            leaderboardRepository.localStats.collect { stats ->
                _uiState.update { current ->
                    current.copy(
                        leaderboard = current.leaderboard.copy(
                            localStats = stats,
                            currentWeekKey = LeaderboardPeriodClock.utcWeekKey(),
                            currentMonthKey = LeaderboardPeriodClock.utcMonthKey(),
                        )
                    )
                }
            }
        }
    }

    fun syncAchievementsWithCloud() {
        viewModelScope.launch {
            achievementRepository.syncWithCloud()
        }
    }

    private fun resetMatchAchievements(culpritId: String = "") {
        awardedInCurrentMatch.clear()
        lastMatchCulpritId = culpritId
        recordedOutcomeCulpritId = ""
        _uiState.update { current ->
            current.copy(achievements = current.achievements.copy(newlyUnlockedThisMatch = emptyList()))
        }
    }

    fun resolveLeaderboardDisplayName(userId: String = Firebase.auth.currentUser?.uid.orEmpty()): String {
        val current = _uiState.value
        return LeaderboardCalculator.resolvePublicLeaderboardName(
            nameSource = current.onlineNameSource,
            onlinePlayerName = current.onlinePlayerName,
            userId = userId,
        )
    }

    private fun evaluateAchievementsForGame(state: GameState) {
        if (!state.isStarted) return
        if (state.culpritId.isNotBlank() && state.culpritId != lastMatchCulpritId) {
            resetMatchAchievements(state.culpritId)
        }

        if (state.outcome != GameOutcome.ONGOING && state.culpritId.isNotBlank() &&
            recordedOutcomeCulpritId != state.culpritId
        ) {
            recordedOutcomeCulpritId = state.culpritId
            val won = state.outcome == GameOutcome.WON
            val displayName = resolveLeaderboardDisplayName()
            viewModelScope.launch {
                leaderboardRepository.recordMatchResult(won = won, displayName = displayName)
            }
        }

        val decoded = state.decodedCount
        if (decoded > 0) {
            viewModelScope.launch {
                achievementRepository.updateBestProgress(AchievementId.ALL_CLUES_FOUND, decoded)
            }
        }

        val newlyEarned = AchievementEvaluator.evaluate(state)
            .filter { awardedInCurrentMatch.add(it) }
        if (newlyEarned.isEmpty()) return

        _uiState.update { current ->
            val combined = (current.achievements.newlyUnlockedThisMatch + newlyEarned).distinct()
            current.copy(
                achievements = current.achievements.copy(newlyUnlockedThisMatch = combined)
            )
        }

        viewModelScope.launch {
            newlyEarned.forEach { id ->
                val progress = if (id == AchievementId.ALL_CLUES_FOUND) state.decodedCount else (id.targetProgress ?: 0)
                val (_, firstTime) = achievementRepository.recordUnlock(id, progress = progress)
                if (firstTime) {
                    enqueueAchievementToast(id)
                }
            }
        }
    }

    private fun enqueueAchievementToast(id: AchievementId) {
        toastQueue.addLast(id)
        if (achievementToastJob?.isActive != true) {
            achievementToastJob = viewModelScope.launch {
                while (toastQueue.isNotEmpty()) {
                    val next = toastQueue.removeFirst()
                    _uiState.update { current ->
                        current.copy(achievements = current.achievements.copy(activeToast = next))
                    }
                    delay(3500L)
                    _uiState.update { current ->
                        if (current.achievements.activeToast == next) {
                            current.copy(achievements = current.achievements.copy(activeToast = null))
                        } else current
                    }
                    delay(200L)
                }
            }
        }
    }

    fun dismissAchievementToast() {
        toastQueue.clear()
        achievementToastJob?.cancel()
        _uiState.update { current ->
            current.copy(achievements = current.achievements.copy(activeToast = null))
        }
    }

    fun toggleAchievements(show: Boolean) {
        _uiState.update { it.copy(showAchievements = show) }
    }

    fun toggleLeaderboard(show: Boolean) {
        _uiState.update { current ->
            current.copy(
                showLeaderboard = show,
                leaderboard = current.leaderboard.copy(
                    currentWeekKey = LeaderboardPeriodClock.utcWeekKey(),
                    currentMonthKey = LeaderboardPeriodClock.utcMonthKey(),
                    errorMessage = if (show) null else current.leaderboard.errorMessage,
                ),
            )
        }
        if (show) {
            syncLeaderboardWithCloud()
            startLeaderboardObserver()
        } else {
            stopLeaderboardObserver()
        }
    }

    fun selectLeaderboardCategory(category: LeaderboardCategory) {
        _uiState.update { current ->
            current.copy(
                leaderboard = current.leaderboard.copy(
                    selectedCategory = category,
                    currentWeekKey = LeaderboardPeriodClock.utcWeekKey(),
                    currentMonthKey = LeaderboardPeriodClock.utcMonthKey(),
                ),
            )
        }
    }

    fun syncLeaderboardWithCloud() {
        val displayName = resolveLeaderboardDisplayName()
        viewModelScope.launch {
            leaderboardRepository.syncWithCloud(displayName)
        }
    }

    fun refreshLeaderboard() {
        syncLeaderboardWithCloud()
        startLeaderboardObserver()
    }

    private fun startLeaderboardObserver() {
        leaderboardJob?.cancel()
        if (Firebase.auth.currentUser == null) {
            _uiState.update { current ->
                current.copy(
                    leaderboard = current.leaderboard.copy(
                        isLoading = false,
                        isLiveConnected = false,
                        entries = emptyList(),
                        errorMessage = null,
                    )
                )
            }
            return
        }
        _uiState.update { current ->
            current.copy(
                leaderboard = current.leaderboard.copy(
                    isLoading = true,
                    errorMessage = null,
                )
            )
        }
        leaderboardJob = viewModelScope.launch {
            leaderboardRepository.observeLeaderboard()
                .catch { error ->
                    if (error is CancellationException && error.cause == null) throw error
                    _uiState.update { current ->
                        current.copy(
                            leaderboard = current.leaderboard.copy(
                                isLoading = false,
                                isLiveConnected = false,
                                errorMessage = "Unable to sync live leaderboard. Please try again.",
                            )
                        )
                    }
                }
                .collect { entries ->
                    _uiState.update { current ->
                        current.copy(
                            leaderboard = current.leaderboard.copy(
                                entries = entries,
                                isLoading = false,
                                isLiveConnected = true,
                                errorMessage = null,
                                currentWeekKey = LeaderboardPeriodClock.utcWeekKey(),
                                currentMonthKey = LeaderboardPeriodClock.utcMonthKey(),
                            )
                        )
                    }
                }
        }
    }

    fun stopLeaderboardObserver() {
        leaderboardJob?.cancel()
        leaderboardJob = null
        _uiState.update { current ->
            current.copy(
                leaderboard = current.leaderboard.copy(
                    isLoading = false,
                    isLiveConnected = false,
                )
            )
        }
    }

    fun setLeaderboardError(message: String) {
        _uiState.update { current ->
            current.copy(
                leaderboard = current.leaderboard.copy(
                    isLoading = false,
                    errorMessage = message,
                )
            )
        }
    }

    fun selectPlayMode(mode: PlayMode) {
        _uiState.update {
            it.copy(
                playMode = mode,
                errorMessage = null,
            )
        }
    }

    fun setPlayerName(name: String) {
        val cleaned = name.replace(Regex("[\\r\\n\\t]+"), " ").take(MAX_PLAYER_NAME_LENGTH)
        nameStore.saveWifiName(cleaned)
        _uiState.update { it.copy(playerName = cleaned, errorMessage = null) }
    }

    fun setLocalPlayerName(seatIndex: Int, name: String) {
        if (seatIndex !in 0 until 4) return
        val cleaned = name.replace(Regex("[\\r\\n\\t]+"), " ").take(MAX_PLAYER_NAME_LENGTH)
        val updatedList = _uiState.value.localPlayerNames.toMutableList().apply {
            while (size < 4) add(DEFAULT_LOCAL_DETECTIVE_NAMES.getOrElse(size) { "Detective ${size + 1}" })
            this[seatIndex] = cleaned
        }
        nameStore.saveLocalName(seatIndex, cleaned)
        _uiState.update { it.copy(localPlayerNames = updatedList) }
    }

    fun renameWifiPlayer(rawName: String) {
        val safeName = sanitizePlayerName(
            rawName,
            fallback = if (_uiState.value.isHost) "Host" else "Detective",
        )
        nameStore.saveWifiName(safeName)
        _uiState.update { it.copy(playerName = safeName, errorMessage = null) }
        if (_uiState.value.playMode == PlayMode.WIFI_LAN && _uiState.value.isInLobby) {
            lanManager.updateMyName(safeName)
        }
    }

    fun updateOnlineIdentity(identity: OnlineProfileIdentity) {
        _uiState.update {
            it.copy(
                onlinePlayerName = sanitizePlayerName(identity.displayName, fallback = "Detective"),
                onlineNameSource = identity.source,
                isPlayGamesConfigured = identity.isPlayGamesConfigured,
            )
        }
        if (Firebase.auth.currentUser != null) {
            syncLeaderboardWithCloud()
        }
    }

    fun setPlayerCount(count: Int) {
        _uiState.update { it.copy(selectedPlayerCount = count.coerceIn(1, 4)) }
    }

    fun setDifficulty(difficulty: Difficulty) {
        val current = _uiState.value
        _uiState.update { it.copy(selectedDifficulty = difficulty) }
        if (current.isInLobby && current.isHost) {
            if (current.playMode == PlayMode.WIFI_LAN) {
                lanManager.updateDifficulty(difficulty)
            } else if (current.playMode == PlayMode.ONLINE && current.roomCode.isNotBlank()) {
                viewModelScope.launch {
                    onlineRepository.updateLobbySettings(current.roomCode, difficulty, maxPlayers = 4)
                        .onFailure { e -> _uiState.update { it.copy(errorMessage = e.localizedMessage) } }
                }
            }
        }
    }

    fun openLobby(mode: PlayMode) {
        leaveMultiplayerSession(goHome = false)
        _uiState.update {
            it.copy(
                playMode = mode,
                screen = ScreenDestination.LOBBY,
                playerName = if (mode == PlayMode.WIFI_LAN) {
                    it.playerName.ifBlank { nameStore.loadWifiName() }
                } else it.playerName,
                isInLobby = false,
                isHost = false,
                roomCode = "",
                lanHostAddress = "",
                lobbyPlayers = emptyList(),
                errorMessage = null,
            )
        }
        if (mode == PlayMode.WIFI_LAN) {
            lanManager.startDiscovery()
        }
    }

    fun refreshLanDiscovery() {
        if (_uiState.value.playMode == PlayMode.WIFI_LAN) {
            lanManager.startDiscovery()
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    // --- Local Pass & Play ---

    fun startLocalGame() {
        leaveMultiplayerSession(goHome = false)
        val current = _uiState.value
        val rawGame = engine.startNewGame(
            playerCount = current.selectedPlayerCount,
            difficulty = current.selectedDifficulty,
        )
        val renamedDetectives = rawGame.detectives.mapIndexed { idx, det ->
            val custom = sanitizePlayerName(
                current.localPlayerNames.getOrElse(idx) { det.name },
                fallback = det.name,
            )
            det.copy(name = custom)
        }
        val firstName = renamedDetectives.firstOrNull()?.name ?: "Detective"
        val newGame = rawGame.copy(
            detectives = renamedDetectives,
            statusBanner = "$firstName's turn — Search Clues or Reveal Suspects.",
        )
        resetMatchAchievements(newGame.culpritId)
        _uiState.update {
            it.copy(
                playMode = PlayMode.LOCAL,
                screen = ScreenDestination.GAME,
                game = newGame,
                selectedTab = AppTab.BOARD,
                inspectedSuspectId = null,
                errorMessage = null,
            )
        }
    }

    // --- Wi-Fi LAN Host & Join ---

    fun hostWifiRoom() {
        val current = _uiState.value
        val name = sanitizePlayerName(current.playerName, fallback = "Host")
        nameStore.saveWifiName(name)
        _uiState.update {
            it.copy(
                playerName = name,
                isHost = true,
                isInLobby = true,
                mySeatIndex = 0,
                errorMessage = null,
            )
        }
        lanManager.startHosting(name, current.selectedDifficulty)
    }

    fun joinWifiRoom(host: String, port: Int) {
        val name = sanitizePlayerName(_uiState.value.playerName, fallback = "Detective")
        nameStore.saveWifiName(name)
        _uiState.update { it.copy(playerName = name, isBusy = true, isHost = false, errorMessage = null) }
        lanManager.joinRoom(host, port, name)
    }

    fun joinWifiManualAddress(address: String) {
        val trimmed = address.trim()
        val parts = trimmed.split(":")
        if (parts.size != 2) {
            _uiState.update { it.copy(errorMessage = "Enter address as IP:Port (e.g., 192.168.1.12:41234)") }
            return
        }
        val port = parts[1].toIntOrNull()
        if (port == null || port !in 1..65535) {
            _uiState.update { it.copy(errorMessage = "Port number must be between 1 and 65535.") }
            return
        }
        joinWifiRoom(parts[0], port)
    }

    // --- Online Firestore Host & Join ---

    fun hostOnlineRoom() {
        val current = _uiState.value
        val name = sanitizePlayerName(current.onlinePlayerName, fallback = "Detective")
        _uiState.update { it.copy(isBusy = true, errorMessage = null) }
        viewModelScope.launch {
            onlineRepository.createRoom(name, current.selectedDifficulty, maxPlayers = 4)
                .onSuccess { code ->
                    _uiState.update {
                        it.copy(
                            roomCode = code,
                            isHost = true,
                            isInLobby = true,
                            mySeatIndex = 0,
                            isBusy = false,
                        )
                    }
                    observeOnlineRoom(code, amHost = true)
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = e.localizedMessage ?: "Failed to create online room.",
                        )
                    }
                }
        }
    }

    fun joinOnlineRoom(code: String) {
        val name = sanitizePlayerName(_uiState.value.onlinePlayerName, fallback = "Detective")
        _uiState.update { it.copy(isBusy = true, errorMessage = null) }
        viewModelScope.launch {
            onlineRepository.joinRoom(code, name)
                .onSuccess { normalized ->
                    _uiState.update {
                        it.copy(
                            roomCode = normalized,
                            isHost = false,
                            isInLobby = true,
                            isBusy = false,
                        )
                    }
                    observeOnlineRoom(normalized, amHost = false)
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = e.localizedMessage ?: "Could not join room.",
                        )
                    }
                }
        }
    }

    private fun observeOnlineRoom(roomCode: String, amHost: Boolean) {
        onlineRoomJob?.cancel()
        onlineActionsJob?.cancel()
        processedActionIds.clear()

        val myUid = Firebase.auth.currentUser?.uid ?: return

        onlineRoomJob = viewModelScope.launch {
            onlineRepository.observeRoom(roomCode)
                .catch { error ->
                    if (error is CancellationException && error.cause == null) throw error
                    _uiState.update { it.copy(errorMessage = "Connection issue: ${error.cause?.message ?: error.message}") }
                }
                .collect { room ->
                    if (room == null) {
                        _uiState.update {
                            it.copy(
                                isInLobby = false,
                                roomCode = "",
                                screen = ScreenDestination.LOBBY,
                                errorMessage = "Room was closed by the host.",
                            )
                        }
                        return@collect
                    }

                    val players = room.toLobbyPlayers()
                    val mySeat = players.firstOrNull { it.id == myUid }?.seatIndex ?: 0
                    val remoteGame = room.toGameState()
                    val isNowHost = room.hostId == myUid

                    _uiState.update { current ->
                        val nextScreen = when {
                            room.status == "PLAYING" || room.status == "FINISHED" -> ScreenDestination.GAME
                            current.isInLobby -> ScreenDestination.LOBBY
                            else -> current.screen
                        }
                        val autoSwitchTab = if (
                            remoteGame != null &&
                            remoteGame.phase == TurnPhase.REVEALING_SUSPECTS &&
                            current.game.phase != TurnPhase.REVEALING_SUSPECTS &&
                            remoteGame.currentDetectiveIndex == mySeat
                        ) AppTab.SUSPECTS else current.selectedTab

                        current.copy(
                            isHost = isNowHost,
                            mySeatIndex = mySeat,
                            lobbyPlayers = players,
                            selectedDifficulty = room.toDifficulty(),
                            screen = nextScreen,
                            game = remoteGame ?: current.game,
                            selectedTab = autoSwitchTab,
                        )
                    }
                    if (remoteGame != null) {
                        evaluateAchievementsForGame(remoteGame)
                    }
                }
        }

        if (amHost) {
            onlineActionsJob = viewModelScope.launch {
                onlineRepository.observePendingActions(roomCode, myUid)
                    .catch { error ->
                        if (error is CancellationException && error.cause == null) throw error
                    }
                    .collect { actions ->
                        actions.forEach { doc ->
                            if (doc.id.isBlank() || !processedActionIds.add(doc.id)) return@forEach
                            val action = doc.toPlayerAction()
                            if (action != null) {
                                processHostAction(action)
                            }
                            onlineRepository.deleteAction(roomCode, doc.id)
                        }
                    }
            }
        }
    }

    // --- Starting a Multiplayer Match (Host) ---

    fun startMultiplayerMatch() {
        val current = _uiState.value
        if (!current.isHost) return

        val orderedPlayers = current.lobbyPlayers.sortedBy { it.seatIndex }
        val count = orderedPlayers.size.coerceIn(1, 4)
        val rawGame = engine.startNewGame(
            playerCount = count,
            difficulty = current.selectedDifficulty,
        )
        // Map detective names directly to joined players
        val renamedDetectives = rawGame.detectives.mapIndexed { idx, det ->
            val pName = orderedPlayers.getOrNull(idx)?.displayName
            if (!pName.isNullOrBlank()) det.copy(name = pName) else det
        }
        val firstName = renamedDetectives.firstOrNull()?.name ?: "Host"
        val game = rawGame.copy(
            detectives = renamedDetectives,
            statusBanner = "$firstName's turn — Search Clues or Reveal Suspects.",
        )

        resetMatchAchievements(game.culpritId)
        when (current.playMode) {
            PlayMode.WIFI_LAN -> {
                lanManager.stopDiscovery()
                _uiState.update {
                    it.copy(
                        screen = ScreenDestination.GAME,
                        game = game,
                        selectedTab = AppTab.BOARD,
                        inspectedSuspectId = null,
                    )
                }
                lanManager.broadcastGameState(game)
            }
            PlayMode.ONLINE -> {
                val seatUid = orderedPlayers.firstOrNull { it.seatIndex == game.currentDetectiveIndex }?.id
                    ?: Firebase.auth.currentUser?.uid
                    ?: return
                _uiState.update { it.copy(isBusy = true) }
                viewModelScope.launch {
                    onlineRepository.startMatch(current.roomCode, game, seatUid)
                        .onSuccess {
                            _uiState.update {
                                it.copy(
                                    isBusy = false,
                                    screen = ScreenDestination.GAME,
                                    game = game,
                                    selectedTab = AppTab.BOARD,
                                    inspectedSuspectId = null,
                                )
                            }
                        }
                        .onFailure { e ->
                            _uiState.update {
                                it.copy(
                                    isBusy = false,
                                    errorMessage = e.localizedMessage ?: "Failed to start online game.",
                                )
                            }
                        }
                }
            }
            PlayMode.LOCAL -> startLocalGame()
        }
    }

    // --- Unified Action Dispatch ---

    private fun dispatchAction(actionType: ActionType, targetValue: String? = null) {
        val current = _uiState.value
        val cooperative = actionType == ActionType.TOGGLE_RULE_OUT || actionType == ActionType.AUTO_RULE_OUT
        if (current.isMultiplayer && !cooperative && !current.isMyTurn) {
            return
        }

        val myId = when (current.playMode) {
            PlayMode.ONLINE -> Firebase.auth.currentUser?.uid ?: ""
            PlayMode.WIFI_LAN -> current.lobbyPlayers.firstOrNull { it.seatIndex == current.mySeatIndex }?.id ?: ""
            PlayMode.LOCAL -> "local"
        }
        val action = PlayerAction(actionType, targetValue, myId)

        when (current.playMode) {
            PlayMode.LOCAL -> {
                val updated = applyActionToState(current.game, action)
                val nextTab = autoTabFor(current.game, updated, current.selectedTab)
                _uiState.update { it.copy(game = updated, selectedTab = nextTab) }
                evaluateAchievementsForGame(updated)
            }
            PlayMode.WIFI_LAN -> {
                if (current.isHost) {
                    processHostAction(action)
                } else {
                    lanManager.sendActionToHost(action)
                }
            }
            PlayMode.ONLINE -> {
                if (current.isHost) {
                    processHostAction(action)
                } else {
                    val memberUids = current.lobbyPlayers.map { it.id }
                    viewModelScope.launch {
                        onlineRepository.submitAction(current.roomCode, memberUids, action)
                            .onFailure { e ->
                                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed to send move.") }
                            }
                    }
                }
            }
        }
    }

    private fun processHostAction(action: PlayerAction) {
        val current = _uiState.value
        if (!current.isHost) return

        val cooperative = action.actionType == ActionType.TOGGLE_RULE_OUT || action.actionType == ActionType.AUTO_RULE_OUT
        if (!cooperative && action.senderId.isNotBlank()) {
            val activeUid = current.lobbyPlayers
                .firstOrNull { it.seatIndex == current.game.currentDetectiveIndex }?.id
            if (activeUid != null && action.senderId != activeUid) {
                return
            }
        }

        val updated = applyActionToState(current.game, action)
        if (updated == current.game) return

        val nextTab = if (current.isMyTurn) {
            autoTabFor(current.game, updated, current.selectedTab)
        } else {
            current.selectedTab
        }
        _uiState.update { it.copy(game = updated, selectedTab = nextTab) }
        evaluateAchievementsForGame(updated)

        if (current.playMode == PlayMode.WIFI_LAN) {
            lanManager.broadcastGameState(updated)
        } else if (current.playMode == PlayMode.ONLINE && current.roomCode.isNotBlank()) {
            val nextSeatUid = current.lobbyPlayers
                .firstOrNull { it.seatIndex == updated.currentDetectiveIndex }?.id
                ?: current.lobbyPlayers.firstOrNull()?.id
                ?: return
            viewModelScope.launch {
                onlineRepository.publishGameState(current.roomCode, updated, nextSeatUid)
                    .onFailure { e ->
                        _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Sync error.") }
                    }
            }
        }
    }

    private fun applyActionToState(state: GameState, action: PlayerAction): GameState {
        return when (action.actionType) {
            ActionType.CHOOSE_ACTION -> {
                val chosen = enumValues<TurnAction>().firstOrNull { it.name == action.targetValue } ?: return state
                engine.chooseAction(state, chosen)
            }
            ActionType.ROLL_DICE -> engine.rollDice(state)
            ActionType.MOVE_DETECTIVE -> {
                val parts = action.targetValue?.split(",") ?: return state
                if (parts.size != 2) return state
                val row = parts[0].toIntOrNull() ?: return state
                val col = parts[1].toIntOrNull() ?: return state
                engine.moveDetectiveTo(state, GridPos(row, col))
            }
            ActionType.REVEAL_DECODER -> engine.revealDecoderResult(state)
            ActionType.CLOSE_DECODER -> engine.closeDecoder(state)
            ActionType.REVEAL_SUSPECT -> {
                val id = action.targetValue ?: return state
                engine.revealSuspect(state, id)
            }
            ActionType.TOGGLE_RULE_OUT -> {
                val id = action.targetValue ?: return state
                engine.toggleRuleOutSuspect(state, id)
            }
            ActionType.AUTO_RULE_OUT -> engine.autoRuleOutConflicts(state)
            ActionType.ACCUSE_SUSPECT -> {
                val id = action.targetValue ?: return state
                engine.accuseSuspect(state, id)
            }
            ActionType.ACKNOWLEDGE_FOX -> engine.acknowledgeFoxAdvance(state)
            ActionType.FINISH_TURN -> engine.finishTurnEarly(state)
        }
    }

    private fun autoTabFor(before: GameState, after: GameState, currentTab: AppTab): AppTab {
        return when {
            after.phase == TurnPhase.REVEALING_SUSPECTS && before.phase != TurnPhase.REVEALING_SUSPECTS -> AppTab.SUSPECTS
            after.phase == TurnPhase.CHOOSE_ACTION && before.phase == TurnPhase.MOVING_DETECTIVE -> AppTab.BOARD
            else -> currentTab
        }
    }

    private fun handleLanEvent(event: LanEvent) {
        when (event) {
            is LanEvent.LobbyUpdated -> {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        isInLobby = true,
                        lobbyPlayers = event.players,
                        selectedDifficulty = event.difficulty,
                        mySeatIndex = event.mySeatIndex,
                        lanHostAddress = event.hostAddress,
                    )
                }
            }
            is LanEvent.StateReceived -> {
                _uiState.update { current ->
                    val autoTab = if (event.state.currentDetectiveIndex == current.mySeatIndex) {
                        autoTabFor(current.game, event.state, current.selectedTab)
                    } else {
                        current.selectedTab
                    }
                    current.copy(
                        isBusy = false,
                        screen = ScreenDestination.GAME,
                        game = event.state,
                        lobbyPlayers = event.players,
                        selectedTab = autoTab,
                    )
                }
                evaluateAchievementsForGame(event.state)
            }
            is LanEvent.ActionReceived -> processHostAction(event.action)
            is LanEvent.Error -> _uiState.update { it.copy(isBusy = false, errorMessage = event.message) }
            is LanEvent.Disconnected -> {
                _uiState.update {
                    if (it.playMode == PlayMode.WIFI_LAN && it.screen != ScreenDestination.TITLE) {
                        it.copy(
                            isInLobby = false,
                            screen = ScreenDestination.LOBBY,
                            errorMessage = "Disconnected from Wi-Fi host.",
                        )
                    } else it
                }
            }
        }
    }

    // --- Public UI Handlers ---

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun toggleHowToPlay(show: Boolean) {
        _uiState.update { it.copy(showHowToPlay = show) }
    }

    fun chooseAction(action: TurnAction) = dispatchAction(ActionType.CHOOSE_ACTION, action.name)

    fun rollDice() = dispatchAction(ActionType.ROLL_DICE)

    fun acknowledgeFoxAdvance() = dispatchAction(ActionType.ACKNOWLEDGE_FOX)

    fun moveDetectiveTo(pos: GridPos) = dispatchAction(ActionType.MOVE_DETECTIVE, "${pos.row},${pos.col}")

    fun revealDecoder() = dispatchAction(ActionType.REVEAL_DECODER)

    fun closeDecoder() = dispatchAction(ActionType.CLOSE_DECODER)

    fun onSuspectClicked(suspectId: String) {
        val current = _uiState.value
        val suspectState = current.game.suspects.firstOrNull { it.suspect.id == suspectId } ?: return
        if (current.game.phase == TurnPhase.REVEALING_SUSPECTS && !suspectState.isRevealed) {
            if (current.isMyTurn) {
                dispatchAction(ActionType.REVEAL_SUSPECT, suspectId)
            }
            return
        }
        if (suspectState.isRevealed) {
            _uiState.update { it.copy(inspectedSuspectId = suspectId) }
        }
    }

    fun dismissSuspectDetail() {
        _uiState.update { it.copy(inspectedSuspectId = null) }
    }

    fun toggleRuleOut(suspectId: String) = dispatchAction(ActionType.TOGGLE_RULE_OUT, suspectId)

    fun autoRuleOutConflicts() = dispatchAction(ActionType.AUTO_RULE_OUT)

    fun accuseSuspect(suspectId: String) {
        _uiState.update { it.copy(inspectedSuspectId = null) }
        dispatchAction(ActionType.ACCUSE_SUSPECT, suspectId)
    }

    fun finishTurnEarly() {
        dispatchAction(ActionType.FINISH_TURN)
        _uiState.update { it.copy(selectedTab = AppTab.BOARD) }
    }

    fun handlePlayAgain() {
        val current = _uiState.value
        when (current.playMode) {
            PlayMode.LOCAL -> startLocalGame()
            PlayMode.WIFI_LAN -> {
                if (current.isHost) startMultiplayerMatch()
                else returnToTitle()
            }
            PlayMode.ONLINE -> {
                // Finished online rooms are locked; return to lobby to start a fresh room code
                openLobby(PlayMode.ONLINE)
            }
        }
    }

    fun leaveMultiplayerSession(goHome: Boolean = true) {
        val current = _uiState.value
        onlineRoomJob?.cancel()
        onlineRoomJob = null
        onlineActionsJob?.cancel()
        onlineActionsJob = null
        processedActionIds.clear()

        if (current.playMode == PlayMode.ONLINE && current.isInLobby && current.roomCode.isNotBlank() &&
            current.game.outcome == GameOutcome.ONGOING && current.screen == ScreenDestination.LOBBY
        ) {
            val code = current.roomCode
            val host = current.isHost
            viewModelScope.launch {
                onlineRepository.leaveWaitingRoom(code, host)
            }
        }
        lanManager.stopAll()

        if (goHome) {
            _uiState.update {
                it.copy(
                    screen = ScreenDestination.TITLE,
                    game = GameState(
                        playerCount = it.selectedPlayerCount,
                        difficulty = it.selectedDifficulty,
                    ),
                    isInLobby = false,
                    isHost = false,
                    roomCode = "",
                    lanHostAddress = "",
                    lobbyPlayers = emptyList(),
                    inspectedSuspectId = null,
                    errorMessage = null,
                    selectedTab = AppTab.BOARD,
                )
            }
        }
    }

    fun returnToTitle() {
        leaveMultiplayerSession(goHome = true)
    }

    override fun onCleared() {
        super.onCleared()
        lanDiscoveryJob?.cancel()
        onlineRoomJob?.cancel()
        onlineActionsJob?.cancel()
        achievementToastJob?.cancel()
        leaderboardJob?.cancel()
        lanManager.stopAll()
    }
}
