package com.example.game.multiplayer

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.util.Log
import com.example.game.model.Difficulty
import com.example.game.model.GameState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

sealed interface LanEvent {
    data class ActionReceived(val action: PlayerAction) : LanEvent
    data class StateReceived(val state: GameState, val players: List<LobbyPlayer>) : LanEvent
    data class LobbyUpdated(
        val players: List<LobbyPlayer>,
        val difficulty: Difficulty,
        val mySeatIndex: Int,
        val hostAddress: String,
    ) : LanEvent
    data class Error(val message: String) : LanEvent
    data object Disconnected : LanEvent
}

/**
 * Local Wi-Fi LAN multiplayer host & client using Android NSD (mDNS) discovery
 * and direct TCP sockets with newline-delimited JSON messages.
 * Supports up to 4 players on the same Wi-Fi network without internet or sign-in.
 */
class WifiLanManager(
    context: Context,
    private val scope: CoroutineScope,
    private val onEvent: (LanEvent) -> Unit,
) {
    private val appContext = context.applicationContext
    private val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private var multicastLock: WifiManager.MulticastLock? = null

    private var serverSocket: ServerSocket? = null
    private var hostAcceptJob: Job? = null
    private var clientSocket: Socket? = null
    private var clientWriter: BufferedWriter? = null
    private var clientReadJob: Job? = null
    private val peerClients = CopyOnWriteArrayList<PeerConnection>()

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    private val _discoveredRooms = MutableStateFlow<List<DiscoveredLanRoom>>(emptyList())
    val discoveredRooms: StateFlow<List<DiscoveredLanRoom>> = _discoveredRooms.asStateFlow()

    private var isHost = false
    private var myPlayerId: String = UUID.randomUUID().toString().take(8)
    private var lobbyPlayers = mutableListOf<LobbyPlayer>()
    private var currentDifficulty: Difficulty = Difficulty.STANDARD
    private var hostPort: Int = 0
    private var registeredServiceName: String = ""

    private data class PeerConnection(
        val playerId: String,
        val socket: Socket,
        val writer: BufferedWriter,
    )

    fun getLocalIpAddress(): String {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                            return ip
                        }
                    }
                }
            }
            "127.0.0.1"
        } catch (_: Exception) {
            "Unavailable"
        }
    }

    fun startHosting(hostName: String, difficulty: Difficulty) {
        stopAll()
        isHost = true
        currentDifficulty = difficulty
        myPlayerId = "host-${UUID.randomUUID().toString().take(6)}"
        val safeName = sanitizePlayerName(hostName, fallback = "Host")
        lobbyPlayers = mutableListOf(LobbyPlayer(myPlayerId, safeName, seatIndex = 0))

        scope.launch(Dispatchers.IO) {
            try {
                val server = ServerSocket(0)
                serverSocket = server
                hostPort = server.localPort
                val address = "${getLocalIpAddress()}:$hostPort"
                registerNsdService("Outfoxed-$safeName", hostPort)
                onEvent(LanEvent.LobbyUpdated(lobbyPlayers.toList(), currentDifficulty, 0, address))

                hostAcceptJob = scope.launch(Dispatchers.IO) {
                    while (!server.isClosed) {
                        val socket = try {
                            server.accept()
                        } catch (_: Exception) {
                            break
                        }
                        handleIncomingPeer(socket)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start LAN host", e)
                onEvent(LanEvent.Error("Couldn't start Wi-Fi room: ${e.localizedMessage ?: "Port error"}"))
            }
        }
    }

    private fun handleIncomingPeer(socket: Socket) {
        scope.launch(Dispatchers.IO) {
            try {
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream()))
                val joinLine = readBoundedLine(reader) ?: run {
                    socket.close(); return@launch
                }
                val joinJson = JSONObject(joinLine)
                if (joinJson.optString("type") != "JOIN") {
                    socket.close(); return@launch
                }
                if (lobbyPlayers.size >= MAX_PLAYERS) {
                    sendLine(writer, JSONObject().put("type", "ERROR").put("message", "Room is full (4/4)."))
                    socket.close()
                    return@launch
                }

                val peerName = sanitizePlayerName(joinJson.optString("name", "Detective"), fallback = "Detective")
                val peerId = "peer-${UUID.randomUUID().toString().take(6)}"
                val seat = nextAvailableSeat()
                val newPlayer = LobbyPlayer(peerId, peerName, seat)

                synchronized(lobbyPlayers) {
                    lobbyPlayers.add(newPlayer)
                    lobbyPlayers.sortBy { it.seatIndex }
                }
                val conn = PeerConnection(peerId, socket, writer)
                peerClients.add(conn)

                sendLine(
                    writer,
                    JSONObject()
                        .put("type", "WELCOME")
                        .put("playerId", peerId)
                        .put("seatIndex", seat)
                )
                broadcastLobby()

                while (!socket.isClosed) {
                    val line = readBoundedLine(reader) ?: break
                    val obj = try {
                        JSONObject(line)
                    } catch (_: Exception) {
                        continue
                    }
                    when (obj.optString("type")) {
                        "ACTION" -> {
                            val actionType = GameStateCodec.safeEnum<ActionType>(obj.optString("actionType"))
                                ?: continue
                            val target = if (obj.has("targetValue") && !obj.isNull("targetValue")) {
                                obj.optString("targetValue").take(64)
                            } else null
                            onEvent(
                                LanEvent.ActionReceived(
                                    PlayerAction(
                                        actionType = actionType,
                                        targetValue = target,
                                        senderId = peerId,
                                    )
                                )
                            )
                        }
                        "RENAME" -> {
                            val renamed = sanitizePlayerName(obj.optString("name"), fallback = "Detective")
                            synchronized(lobbyPlayers) {
                                val idx = lobbyPlayers.indexOfFirst { it.id == peerId }
                                if (idx >= 0) {
                                    lobbyPlayers[idx] = lobbyPlayers[idx].copy(displayName = renamed)
                                }
                            }
                            broadcastLobby()
                        }
                    }
                }
                removePeer(conn)
            } catch (_: Exception) {
                try { socket.close() } catch (_: Exception) {}
            }
        }
    }

    private fun removePeer(conn: PeerConnection) {
        peerClients.remove(conn)
        try { conn.socket.close() } catch (_: Exception) {}
        synchronized(lobbyPlayers) {
            lobbyPlayers.removeAll { it.id == conn.playerId }
        }
        broadcastLobby()
    }

    private fun nextAvailableSeat(): Int {
        val taken = synchronized(lobbyPlayers) { lobbyPlayers.map { it.seatIndex }.toSet() }
        return (0 until MAX_PLAYERS).firstOrNull { it !in taken } ?: 0
    }

    fun updateDifficulty(difficulty: Difficulty) {
        if (!isHost) return
        currentDifficulty = difficulty
        broadcastLobby()
    }

    fun updateMyName(rawName: String) {
        val safeName = sanitizePlayerName(rawName, fallback = if (isHost) "Host" else "Detective")
        if (isHost) {
            synchronized(lobbyPlayers) {
                val idx = lobbyPlayers.indexOfFirst { it.id == myPlayerId }
                if (idx >= 0) {
                    lobbyPlayers[idx] = lobbyPlayers[idx].copy(displayName = safeName)
                }
            }
            broadcastLobby()
        } else {
            val writer = clientWriter ?: return
            scope.launch(Dispatchers.IO) {
                val payload = JSONObject()
                    .put("type", "RENAME")
                    .put("name", safeName)
                if (!sendLine(writer, payload)) {
                    onEvent(LanEvent.Disconnected)
                }
            }
        }
    }

    fun broadcastLobby() {
        if (!isHost) return
        val snapshot = synchronized(lobbyPlayers) { lobbyPlayers.toList() }
        val payload = JSONObject()
            .put("type", "LOBBY")
            .put("difficulty", currentDifficulty.name)
            .put("players", encodePlayers(snapshot))
        val addr = "${getLocalIpAddress()}:$hostPort"
        onEvent(LanEvent.LobbyUpdated(snapshot, currentDifficulty, 0, addr))
        broadcastJson(payload)
    }

    fun broadcastGameState(state: GameState) {
        if (!isHost) return
        val snapshot = synchronized(lobbyPlayers) { lobbyPlayers.toList() }
        val payload = JSONObject()
            .put("type", "STATE")
            .put("players", encodePlayers(snapshot))
            .put("state", GameStateCodec.toJson(state))
        broadcastJson(payload)
    }

    private fun broadcastJson(obj: JSONObject) {
        scope.launch(Dispatchers.IO) {
            peerClients.forEach { conn ->
                val ok = sendLine(conn.writer, obj)
                if (!ok) removePeer(conn)
            }
        }
    }

    fun startDiscovery() {
        stopDiscovery()
        val nsd = nsdManager ?: return
        _discoveredRooms.value = emptyList()
        acquireMulticastLock()

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                Log.d(TAG, "NSD discovery started")
            }

            override fun onServiceFound(service: NsdServiceInfo) {
                if (service.serviceType.contains(SERVICE_BASE)) {
                    if (isHost && service.serviceName == registeredServiceName) return
                    resolveService(service)
                }
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                _discoveredRooms.value = _discoveredRooms.value.filterNot {
                    it.serviceName == service.serviceName
                }
            }

            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.w(TAG, "Discovery start failed: $errorCode")
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }
        discoveryListener = listener
        try {
            nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: Exception) {
            Log.w(TAG, "NSD discover error", e)
        }
    }

    private fun resolveService(service: NsdServiceInfo) {
        val nsd = nsdManager ?: return
        try {
            @Suppress("DEPRECATION")
            nsd.resolveService(
                service,
                object : NsdManager.ResolveListener {
                    override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}

                    @Suppress("DEPRECATION")
                    override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                        val host = serviceInfo.host?.hostAddress ?: return
                        val port = serviceInfo.port
                        if (port <= 0) return
                        val found = DiscoveredLanRoom(
                            serviceName = serviceInfo.serviceName,
                            hostAddress = host,
                            port = port,
                        )
                        val existing = _discoveredRooms.value
                        if (existing.none { it.hostAddress == host && it.port == port }) {
                            _discoveredRooms.value = existing + found
                        }
                    }
                }
            )
        } catch (e: Exception) {
            Log.w(TAG, "NSD resolve failed", e)
        }
    }

    fun joinRoom(host: String, port: Int, playerName: String) {
        stopAll()
        isHost = false
        val safeHost = host.trim()
        if (safeHost.isBlank() || port !in 1..65535) {
            onEvent(LanEvent.Error("Enter a valid Wi-Fi IP address and port."))
            return
        }
        val safeName = sanitizePlayerName(playerName, fallback = "Detective")

        scope.launch(Dispatchers.IO) {
            try {
                val socket = Socket(safeHost, port)
                clientSocket = socket
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream()))
                clientWriter = writer

                sendLine(writer, JSONObject().put("type", "JOIN").put("name", safeName))

                var mySeat = 1
                clientReadJob = scope.launch(Dispatchers.IO) {
                    while (!socket.isClosed) {
                        val line = readBoundedLine(reader) ?: break
                        val obj = try {
                            JSONObject(line)
                        } catch (_: Exception) {
                            continue
                        }
                        when (obj.optString("type")) {
                            "WELCOME" -> {
                                myPlayerId = obj.optString("playerId", myPlayerId)
                                mySeat = obj.optInt("seatIndex", 1)
                            }
                            "LOBBY" -> {
                                val diff = GameStateCodec.safeEnum<Difficulty>(obj.optString("difficulty"))
                                    ?: Difficulty.STANDARD
                                val players = decodePlayers(obj.optJSONArray("players"))
                                mySeat = players.firstOrNull { it.id == myPlayerId }?.seatIndex ?: mySeat
                                onEvent(LanEvent.LobbyUpdated(players, diff, mySeat, "$safeHost:$port"))
                            }
                            "STATE" -> {
                                val players = decodePlayers(obj.optJSONArray("players"))
                                val stateObj = obj.optJSONObject("state") ?: continue
                                val gameState = GameStateCodec.fromJson(stateObj) ?: continue
                                onEvent(LanEvent.StateReceived(gameState, players))
                            }
                            "ERROR" -> {
                                onEvent(LanEvent.Error(obj.optString("message", "Unable to join room.")))
                            }
                        }
                    }
                    onEvent(LanEvent.Disconnected)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to join LAN room", e)
                onEvent(LanEvent.Error("Could not connect to $safeHost:$port on Wi-Fi."))
            }
        }
    }

    fun sendActionToHost(action: PlayerAction) {
        val writer = clientWriter ?: return
        scope.launch(Dispatchers.IO) {
            val payload = JSONObject()
                .put("type", "ACTION")
                .put("actionType", action.actionType.name)
                .apply {
                    if (action.targetValue != null) put("targetValue", action.targetValue.take(64))
                }
            if (!sendLine(writer, payload)) {
                onEvent(LanEvent.Disconnected)
            }
        }
    }

    private fun registerNsdService(name: String, port: Int) {
        val nsd = nsdManager ?: return
        val info = NsdServiceInfo().apply {
            serviceName = name
            serviceType = SERVICE_TYPE
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
                registeredServiceName = serviceInfo.serviceName
                Log.d(TAG, "Registered NSD service: $registeredServiceName")
            }
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.w(TAG, "NSD registration failed: $errorCode")
            }
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {}
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
        }
        registrationListener = listener
        try {
            nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: Exception) {
            Log.w(TAG, "NSD register failed", e)
        }
    }

    private fun unregisterNsd() {
        val listener = registrationListener ?: return
        registrationListener = null
        try { nsdManager?.unregisterService(listener) } catch (_: Exception) {}
    }

    fun stopDiscovery() {
        val listener = discoveryListener ?: return
        discoveryListener = null
        try { nsdManager?.stopServiceDiscovery(listener) } catch (_: Exception) {}
        releaseMulticastLock()
    }

    fun stopAll() {
        stopDiscovery()
        unregisterNsd()
        hostAcceptJob?.cancel()
        hostAcceptJob = null
        clientReadJob?.cancel()
        clientReadJob = null
        peerClients.forEach {
            try { it.socket.close() } catch (_: Exception) {}
        }
        peerClients.clear()
        try { clientSocket?.close() } catch (_: Exception) {}
        clientSocket = null
        clientWriter = null
        try { serverSocket?.close() } catch (_: Exception) {}
        serverSocket = null
        lobbyPlayers.clear()
        isHost = false
    }

    private fun acquireMulticastLock() {
        try {
            if (multicastLock == null) {
                multicastLock = wifiManager?.createMulticastLock("outfoxed_lan_lock")?.apply {
                    setReferenceCounted(false)
                }
            }
            multicastLock?.acquire()
        } catch (_: Exception) {}
    }

    private fun releaseMulticastLock() {
        try {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        } catch (_: Exception) {}
    }

    private fun sendLine(writer: BufferedWriter, obj: JSONObject): Boolean {
        return try {
            synchronized(writer) {
                writer.write(obj.toString())
                writer.newLine()
                writer.flush()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun readBoundedLine(reader: BufferedReader): String? {
        val sb = StringBuilder()
        while (true) {
            val ch = reader.read()
            if (ch == -1) return if (sb.isEmpty()) null else sb.toString()
            if (ch == '\n'.code) return sb.toString()
            if (ch != '\r'.code) {
                sb.append(ch.toChar())
                if (sb.length > MAX_LINE_CHARS) {
                    throw IllegalStateException("LAN message exceeded max length")
                }
            }
        }
    }

    private fun encodePlayers(players: List<LobbyPlayer>): JSONArray {
        val arr = JSONArray()
        players.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("name", p.displayName)
                    .put("seat", p.seatIndex)
            )
        }
        return arr
    }

    private fun decodePlayers(arr: JSONArray?): List<LobbyPlayer> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    LobbyPlayer(
                        id = obj.optString("id"),
                        displayName = obj.optString("name", "Detective"),
                        seatIndex = obj.optInt("seat", i),
                    )
                )
            }
        }.sortedBy { it.seatIndex }
    }

    companion object {
        private const val TAG = "WifiLanManager"
        private const val SERVICE_BASE = "_outfoxed._tcp"
        private const val SERVICE_TYPE = "_outfoxed._tcp."
        private const val MAX_PLAYERS = 4
        private const val MAX_LINE_CHARS = 65536
    }
}
