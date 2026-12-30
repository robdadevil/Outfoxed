package com.example.game.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.Difficulty
import com.example.game.multiplayer.GoogleSignInButton
import com.example.game.multiplayer.MAX_PLAYER_NAME_LENGTH
import com.example.game.multiplayer.OnlineNameSource
import com.example.game.multiplayer.PlayMode
import com.example.game.ui.OutfoxedUiState
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.ClueGreenLight
import com.example.ui.theme.ClueRed
import com.example.ui.theme.ClueRedLight
import com.example.ui.theme.DetectiveColors
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.ForestGreenDeep
import com.example.ui.theme.FoxRusset
import com.example.ui.theme.ParchmentCream
import com.example.ui.theme.ParchmentWarm
import com.example.ui.theme.SlateTeal
import com.example.ui.theme.WalnutMuted

@Composable
fun MultiplayerLobbyScreen(
    uiState: OutfoxedUiState,
    isSignedIn: Boolean,
    signedInEmail: String?,
    onAuthSuccess: () -> Unit,
    onSignOut: () -> Unit,
    onPlayerNameChange: (String) -> Unit,
    onRenameWifiPlayer: (String) -> Unit = onPlayerNameChange,
    onRefreshPlayGamesName: () -> Unit = {},
    onDifficultyChange: (Difficulty) -> Unit,
    onHostRoom: () -> Unit,
    onJoinOnlineCode: (String) -> Unit,
    onJoinLanRoom: (String, Int) -> Unit,
    onJoinLanManual: (String) -> Unit,
    onRefreshLan: () -> Unit,
    onStartMatch: () -> Unit,
    onBack: () -> Unit,
    onClearError: () -> Unit,
    allSoundsMuted: Boolean = false,
    onToggleMuteAll: () -> Unit = {},
) {
    BackHandler(onBack = onBack)

    var roomCodeInput by remember { mutableStateOf("") }
    var manualIpInput by remember { mutableStateOf("") }
    var localAuthError by remember { mutableStateOf<String?>(null) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameDraft by remember { mutableStateOf("") }
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var copiedNotice by remember { mutableStateOf(false) }

    val isOnline = uiState.playMode == PlayMode.ONLINE
    val needsSignIn = isOnline && !isSignedIn

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.img_parlor_table),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Top Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("lobby_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = ParchmentCream,
                            )
                        }
                        Icon(
                            imageVector = if (isOnline) Icons.Rounded.Public else Icons.Rounded.Wifi,
                            contentDescription = null,
                            tint = BrassGoldBright,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isOnline) "Online Lobby" else "Wi-Fi Lobby",
                            style = MaterialTheme.typography.headlineMedium,
                            color = ParchmentCream,
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onToggleMuteAll,
                            modifier = Modifier.testTag("lobby_mute_button"),
                        ) {
                            Icon(
                                imageVector = if (allSoundsMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = if (allSoundsMuted) "Unmute sounds" else "Mute sounds",
                                tint = if (allSoundsMuted) ParchmentCream.copy(alpha = 0.55f) else BrassGoldBright,
                            )
                        }
                        if (isOnline && isSignedIn) {
                            IconButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("online_sign_out_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = "Sign out",
                                    tint = ParchmentCream,
                                )
                            }
                        }
                    }
                }

                // Error Banner
                val bannerError = uiState.errorMessage ?: localAuthError
                if (bannerError != null) {
                    Surface(
                        color = ClueRedLight,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ClueRed.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
                    ) {
                        Text(
                            text = bannerError,
                            style = MaterialTheme.typography.bodySmall,
                            color = ClueRed,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                // Online Google Sign-In Gate
                if (needsSignIn) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = ParchmentCream,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, BrassGold, RoundedCornerShape(22.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = ForestGreen,
                                modifier = Modifier.size(44.dp),
                            )
                            Text(
                                text = "Sign in to Play Online",
                                style = MaterialTheme.typography.headlineMedium,
                                color = EspressoInk,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "Online rooms sync in real time with up to 4 players anywhere. Sign in with Google to host or join a room code.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = WalnutMuted,
                                textAlign = TextAlign.Center,
                            )
                            GoogleSignInButton(
                                onAuthSuccess = {
                                    localAuthError = null
                                    onClearError()
                                    onAuthSuccess()
                                },
                                onAuthError = { msg -> localAuthError = msg },
                            )
                        }
                    }
                } else if (uiState.isInLobby) {
                    // --- ACTIVE WAITING ROOM (4 seats) ---
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = ParchmentCream,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(2.dp, BrassGold, RoundedCornerShape(22.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            val shareText = if (isOnline) uiState.roomCode else uiState.lanHostAddress
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(ForestGreenDeep)
                                    .border(1.5.dp, BrassGoldBright, RoundedCornerShape(16.dp))
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = if (isOnline) "ROOM CODE" else "WI-FI ADDRESS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrassGoldBright,
                                    letterSpacing = 1.2.sp,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = shareText.ifBlank { "Starting..." },
                                        style = if (isOnline) MaterialTheme.typography.displayMedium
                                        else MaterialTheme.typography.titleLarge,
                                        color = ParchmentCream,
                                        letterSpacing = if (isOnline) 4.sp else 0.sp,
                                    )
                                    if (shareText.isNotBlank()) {
                                        IconButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(shareText))
                                                copiedNotice = true
                                            },
                                            modifier = Modifier.testTag("copy_room_code_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = "Copy room code",
                                                tint = BrassGoldBright,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }
                                if (copiedNotice) {
                                    Text(
                                        text = "Copied! Share with up to 3 friends.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ClueGreenLight,
                                    )
                                }
                            }

                            // 4 Detective Seats
                            Text(
                                text = "Detectives (${uiState.lobbyPlayers.size}/4)",
                                style = MaterialTheme.typography.titleSmall,
                                color = EspressoInk,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (seat in 0 until 4) {
                                    val player = uiState.lobbyPlayers.firstOrNull { it.seatIndex == seat }
                                    val seatColor = DetectiveColors[seat]
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (player != null) ParchmentWarm else ParchmentWarm.copy(alpha = 0.45f))
                                            .border(
                                                1.dp,
                                                if (player != null) seatColor.copy(alpha = 0.7f) else BrassGold.copy(alpha = 0.25f),
                                                RoundedCornerShape(12.dp),
                                            )
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(if (player != null) seatColor else seatColor.copy(alpha = 0.25f)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = "${seat + 1}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = ParchmentCream,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = player?.displayName ?: "Open Seat",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (player != null) EspressoInk else WalnutMuted.copy(alpha = 0.65f),
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (!isOnline && player != null && seat == uiState.mySeatIndex) {
                                                IconButton(
                                                    onClick = {
                                                        renameDraft = player.displayName
                                                        showRenameDialog = true
                                                    },
                                                    modifier = Modifier.testTag("wifi_lobby_edit_name_button"),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Edit,
                                                        contentDescription = "Edit your Wi-Fi name",
                                                        tint = ForestGreen,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                            if (seat == 0 && player != null) {
                                                Text(
                                                    text = "HOST",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = FoxRusset,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            } else if (player != null && seat == uiState.mySeatIndex) {
                                                Text(
                                                    text = "YOU",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SlateTeal,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Difficulty Picker (host editable)
                            if (uiState.isHost) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Difficulty.entries.forEach { diff ->
                                        val selected = diff == uiState.selectedDifficulty
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (selected) ForestGreen else ParchmentWarm)
                                                .border(
                                                    1.5.dp,
                                                    if (selected) BrassGoldBright else BrassGold.copy(alpha = 0.4f),
                                                    RoundedCornerShape(12.dp),
                                                )
                                                .clickable { onDifficultyChange(diff) },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = diff.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) ParchmentCream else EspressoInk,
                                            )
                                        }
                                    }
                                }

                                Button(
                                    onClick = onStartMatch,
                                    enabled = !uiState.isBusy && uiState.lobbyPlayers.isNotEmpty(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("lobby_start_match_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BrassGoldBright,
                                        contentColor = EspressoInk,
                                    ),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Start Game (${uiState.lobbyPlayers.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            } else {
                                Surface(
                                    color = ParchmentWarm,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = ForestGreen,
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Waiting for host to start (${uiState.selectedDifficulty.label})...",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = WalnutMuted,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // --- HOST OR JOIN SELECTION ---
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = ParchmentCream,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, BrassGold, RoundedCornerShape(22.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (isOnline) {
                                Surface(
                                    color = ParchmentWarm,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, BrassGold.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                        .testTag("online_player_profile_card"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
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
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.SportsEsports,
                                                    contentDescription = null,
                                                    tint = ForestGreen,
                                                    modifier = Modifier.size(24.dp),
                                                )
                                                Column {
                                                    Text(
                                                        text = uiState.onlinePlayerName,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = EspressoInk,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                    Text(
                                                        text = if (uiState.onlineNameSource == OnlineNameSource.PLAY_GAMES) {
                                                            "Google Play Games gamer tag"
                                                        } else {
                                                            "Google Account name"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = ForestGreen,
                                                    )
                                                }
                                            }
                                            if (uiState.isPlayGamesConfigured) {
                                                IconButton(
                                                    onClick = onRefreshPlayGamesName,
                                                    modifier = Modifier.testTag("refresh_play_games_name_button"),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Refresh,
                                                        contentDescription = "Refresh Play Games name",
                                                        tint = ForestGreen,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                        }
                                        if (!signedInEmail.isNullOrBlank()) {
                                            Text(
                                                text = "Signed in as $signedInEmail",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = WalnutMuted,
                                            )
                                        }
                                        if (!uiState.isPlayGamesConfigured) {
                                            Text(
                                                text = "Uses your Google account name until a Play Games Project ID is linked.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = WalnutMuted.copy(alpha = 0.85f),
                                            )
                                        }
                                    }
                                }
                            } else {
                                OutlinedTextField(
                                    value = uiState.playerName,
                                    onValueChange = onPlayerNameChange,
                                    label = { Text("Detective Name") },
                                    singleLine = true,
                                    colors = lobbyTextFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("lobby_player_name_input"),
                                )
                            }

                            Button(
                                onClick = onHostRoom,
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("host_room_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ForestGreen,
                                    contentColor = ParchmentCream,
                                ),
                            ) {
                                if (uiState.isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = ParchmentCream,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(Icons.Rounded.AddCircleOutline, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isOnline) "Create Online Room" else "Host Wi-Fi Room",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                }
                            }
                        }
                    }

                    // Join Card
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = ParchmentCream,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, BrassGold, RoundedCornerShape(22.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (isOnline) {
                                Text(
                                    text = "Join with Room Code",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EspressoInk,
                                )
                                OutlinedTextField(
                                    value = roomCodeInput,
                                    onValueChange = { roomCodeInput = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(6) },
                                    label = { Text("6-Character Code (e.g., FOX482)") },
                                    singleLine = true,
                                    colors = lobbyTextFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("join_room_code_input"),
                                )
                                Button(
                                    onClick = { onJoinOnlineCode(roomCodeInput) },
                                    enabled = !uiState.isBusy && roomCodeInput.length == 6,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("join_online_room_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = FoxRusset,
                                        contentColor = ParchmentCream,
                                    ),
                                ) {
                                    Icon(Icons.Rounded.Group, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Join Room", style = MaterialTheme.typography.titleMedium)
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Nearby Wi-Fi Rooms",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = EspressoInk,
                                    )
                                    IconButton(
                                        onClick = onRefreshLan,
                                        modifier = Modifier.testTag("refresh_lan_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Refresh nearby rooms",
                                            tint = ForestGreen,
                                        )
                                    }
                                }

                                if (uiState.discoveredLanRooms.isEmpty()) {
                                    Text(
                                        text = "Scanning your Wi-Fi network... Or join directly by IP below.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WalnutMuted,
                                    )
                                } else {
                                    uiState.discoveredLanRooms.forEach { room ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(ParchmentWarm)
                                                .border(1.dp, BrassGold.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                                .clickable { onJoinLanRoom(room.hostAddress, room.port) }
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column {
                                                Text(
                                                    text = room.serviceName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = EspressoInk,
                                                )
                                                Text(
                                                    text = "${room.hostAddress}:${room.port}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = WalnutMuted,
                                                )
                                            }
                                            Text(
                                                text = "Join",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = ForestGreen,
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = manualIpInput,
                                    onValueChange = { manualIpInput = it.trim() },
                                    label = { Text("Manual IP:Port (e.g., 192.168.1.12:41234)") },
                                    singleLine = true,
                                    colors = lobbyTextFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("manual_ip_input"),
                                )
                                OutlinedButton(
                                    onClick = { onJoinLanManual(manualIpInput) },
                                    enabled = !uiState.isBusy && manualIpInput.contains(":"),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("join_manual_ip_button"),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Text("Connect by IP", color = EspressoInk)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = ParchmentCream,
            title = {
                Text(
                    text = "Change Wi-Fi Name",
                    style = MaterialTheme.typography.headlineMedium,
                    color = EspressoInk,
                )
            },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it.take(MAX_PLAYER_NAME_LENGTH) },
                    label = { Text("Detective Name") },
                    singleLine = true,
                    colors = lobbyTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wifi_rename_dialog_input"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameWifiPlayer(renameDraft)
                        showRenameDialog = false
                    },
                    modifier = Modifier.testTag("wifi_rename_save_button"),
                ) {
                    Text("Save", color = ForestGreen, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel", color = WalnutMuted)
                }
            },
        )
    }
}

@Composable
private fun lobbyTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = EspressoInk,
    unfocusedTextColor = EspressoInk,
    focusedBorderColor = ForestGreen,
    unfocusedBorderColor = BrassGold.copy(alpha = 0.6f),
    focusedLabelColor = ForestGreen,
    unfocusedLabelColor = WalnutMuted,
    cursorColor = ForestGreen,
)
