package com.example.game.multiplayer

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.util.Log
import com.example.R
import com.google.android.gms.games.PlayGames
import com.google.android.gms.games.PlayGamesSdk
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

const val MAX_PLAYER_NAME_LENGTH = 20

val DEFAULT_LOCAL_DETECTIVE_NAMES = listOf("Owl", "Scarlet", "Marigold", "Velvet")

fun sanitizePlayerName(
    raw: String,
    maxLength: Int = MAX_PLAYER_NAME_LENGTH,
    fallback: String = "",
): String {
    val cleaned = raw
        .replace(Regex("[\\r\\n\\t]+"), " ")
        .replace(Regex("\\s{2,}"), " ")
        .trim()
        .take(maxLength)
    return cleaned.ifBlank { fallback }
}

class PlayerNameStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadLocalNames(): List<String> = List(4) { index ->
        val defaultName = DEFAULT_LOCAL_DETECTIVE_NAMES.getOrElse(index) { "Detective ${index + 1}" }
        val saved = prefs.getString("${KEY_LOCAL_PREFIX}$index", null)
        if (saved.isNullOrBlank()) defaultName else sanitizePlayerName(saved, fallback = defaultName)
    }

    fun saveLocalName(seatIndex: Int, rawName: String): List<String> {
        if (seatIndex in 0 until 4) {
            val cleaned = rawName.replace(Regex("[\\r\\n\\t]+"), " ").take(MAX_PLAYER_NAME_LENGTH)
            prefs.edit().putString("${KEY_LOCAL_PREFIX}$seatIndex", cleaned).apply()
        }
        return loadLocalNames()
    }

    fun loadWifiName(): String =
        prefs.getString(KEY_WIFI_NAME, "").orEmpty().take(MAX_PLAYER_NAME_LENGTH)

    fun saveWifiName(rawName: String) {
        val cleaned = rawName.replace(Regex("[\\r\\n\\t]+"), " ").take(MAX_PLAYER_NAME_LENGTH)
        prefs.edit().putString(KEY_WIFI_NAME, cleaned).apply()
    }

    companion object {
        private const val PREFS_NAME = "outfoxed_player_names_prefs"
        private const val KEY_LOCAL_PREFIX = "local_name_"
        private const val KEY_WIFI_NAME = "wifi_name"
    }
}

enum class OnlineNameSource(val badgeLabel: String) {
    PLAY_GAMES("Google Play Games"),
    GOOGLE_ACCOUNT("Google Account"),
    DEFAULT("Default"),
}

data class OnlineProfileIdentity(
    val displayName: String,
    val source: OnlineNameSource,
    val isPlayGamesConfigured: Boolean,
)

private tailrec fun Context?.findActivityOrNull(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityOrNull()
    else -> null
}

/**
 * Resolves the player's online display name from Google Play Games Services v2 when
 * @string/game_services_project_id is configured with a real Play Console project ID,
 * and falls back cleanly to the signed-in Google account display name.
 */
object PlayGamesNameProvider {
    private const val TAG = "PlayGamesNameProvider"
    private val PROJECT_ID_REGEX = Regex("^\\d{10,}$")

    @Volatile
    private var sdkInitialized = false

    fun isConfigured(context: Context): Boolean {
        val rawId = try {
            context.getString(R.string.game_services_project_id).trim()
        } catch (_: Exception) {
            ""
        }
        return PROJECT_ID_REGEX.matches(rawId)
    }

    fun fallbackFromGoogleUser(context: Context, user: FirebaseUser?): OnlineProfileIdentity {
        val configured = isConfigured(context)
        val googleName = user?.displayName?.let { sanitizePlayerName(it) }.orEmpty()
        if (googleName.isNotBlank()) {
            return OnlineProfileIdentity(
                displayName = googleName,
                source = OnlineNameSource.GOOGLE_ACCOUNT,
                isPlayGamesConfigured = configured,
            )
        }
        val emailPrefix = user?.email?.substringBefore("@")?.let { sanitizePlayerName(it) }.orEmpty()
        if (emailPrefix.isNotBlank()) {
            return OnlineProfileIdentity(
                displayName = emailPrefix,
                source = OnlineNameSource.GOOGLE_ACCOUNT,
                isPlayGamesConfigured = configured,
            )
        }
        return OnlineProfileIdentity(
            displayName = "Detective",
            source = OnlineNameSource.DEFAULT,
            isPlayGamesConfigured = configured,
        )
    }

    fun initializeIfConfigured(context: Context) {
        if (sdkInitialized || !isConfigured(context)) return
        try {
            PlayGamesSdk.initialize(context.applicationContext)
            sdkInitialized = true
        } catch (e: Exception) {
            Log.w(TAG, "Play Games SDK initialization skipped: ${e.message}")
        }
    }

    suspend fun resolveOnlineName(
        context: Context,
        firebaseUser: FirebaseUser?,
        promptSignInIfNeeded: Boolean = false,
    ): OnlineProfileIdentity {
        val fallback = fallbackFromGoogleUser(context, firebaseUser)
        if (!isConfigured(context)) {
            return fallback
        }
        val activity = context.findActivityOrNull() ?: return fallback
        initializeIfConfigured(context)
        if (!sdkInitialized) return fallback

        return try {
            val signInClient = PlayGames.getGamesSignInClient(activity)
            val authResult = signInClient.isAuthenticated.await()
            val isAuthenticated = authResult.isAuthenticated || if (promptSignInIfNeeded) {
                signInClient.signIn().await().isAuthenticated
            } else {
                false
            }
            if (!isAuthenticated) {
                return fallback
            }
            val player = PlayGames.getPlayersClient(activity).currentPlayer.await()
            val gamerTag = sanitizePlayerName(player.displayName)
            if (gamerTag.isNotBlank()) {
                OnlineProfileIdentity(
                    displayName = gamerTag,
                    source = OnlineNameSource.PLAY_GAMES,
                    isPlayGamesConfigured = true,
                )
            } else {
                fallback
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read Play Games gamer tag; using Google account fallback", e)
            fallback
        }
    }
}
