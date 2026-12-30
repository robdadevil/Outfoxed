package com.example.game.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.game.model.GameOutcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class FoxAlertState(
    val alertsEnabled: Boolean = true,
    val hasSystemPermission: Boolean = false,
    val hasPromptedOnce: Boolean = false,
) {
    val isActive: Boolean
        get() = alertsEnabled && hasSystemPermission
}

enum class FoxReminderLevel {
    NONE,
    GETTING_CLOSE, // 3 steps left
    ALMOST_GONE, // 2 steps left
    FINAL_STEP, // 1 step left
}

/**
 * Pure threshold logic for deciding when to remind players that the fox is escaping.
 */
object FoxReminderPolicy {
    const val URGENT_THRESHOLD_STEPS = 3
    const val INACTIVITY_REMINDER_DELAY_MS = 12L * 60L * 60L * 1000L

    fun remainingSteps(foxPosition: Int, foxTrackLength: Int): Int {
        return (foxTrackLength - foxPosition).coerceAtLeast(0)
    }

    fun isInactiveForReminder(lastPlayedAtMs: Long, nowMs: Long): Boolean {
        return lastPlayedAtMs > 0L && (nowMs - lastPlayedAtMs) >= INACTIVITY_REMINDER_DELAY_MS
    }

    fun urgentLevel(
        foxPosition: Int,
        foxTrackLength: Int,
        outcome: GameOutcome,
    ): FoxReminderLevel {
        if (outcome != GameOutcome.ONGOING || foxPosition <= 0 || foxTrackLength <= 0) {
            return FoxReminderLevel.NONE
        }
        return when (remainingSteps(foxPosition, foxTrackLength)) {
            1 -> FoxReminderLevel.FINAL_STEP
            2 -> FoxReminderLevel.ALMOST_GONE
            3 -> FoxReminderLevel.GETTING_CLOSE
            else -> FoxReminderLevel.NONE
        }
    }

    fun shouldScheduleBackgroundReminder(
        isStarted: Boolean,
        outcome: GameOutcome,
        foxPosition: Int,
        foxTrackLength: Int,
    ): Boolean {
        return isStarted &&
            outcome == GameOutcome.ONGOING &&
            foxPosition > 0 &&
            remainingSteps(foxPosition, foxTrackLength) > 0
    }

    fun buildUrgentMessage(remainingSteps: Int): String = when (remainingSteps) {
        1 -> "Only 1 step from the foxhole! Make your move before the fox escapes!"
        2 -> "Only 2 steps left — the fox is almost at the foxhole!"
        3 -> "The fox is getting away! Only 3 steps remain on the track."
        else -> "The fox is sneaking closer to the foxhole. Come catch the culprit!"
    }

    fun buildBackgroundMessage(remainingSteps: Int): String = when {
        remainingSteps in 1..URGENT_THRESHOLD_STEPS ->
            "Your match is waiting and the fox is only $remainingSteps ${if (remainingSteps == 1) "step" else "steps"} from escaping!"
        else ->
            "The fox is still on the loose ($remainingSteps steps from the foxhole). Come finish your investigation!"
    }

    fun buildInactivityMessage(): String =
        "It's been 12 hours since your last investigation — the fox is getting away!"
}

/**
 * Manages the Fox Escape Alerts notification channel, runtime permission checks,
 * urgent in-match notifications, and inexact background reminders (no exact-alarm permission needed).
 */
class FoxReminderNotifier(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(readCurrentState())
    val state: StateFlow<FoxAlertState> = _state.asStateFlow()

    private var lastAlertedCulpritId: String = ""
    private var lastAlertedRemaining: Int = Int.MAX_VALUE

    init {
        ensureNotificationChannel(appContext)
    }

    private fun readCurrentState(): FoxAlertState = FoxAlertState(
        alertsEnabled = prefs.getBoolean(KEY_ALERTS_ENABLED, true),
        hasSystemPermission = hasPostNotificationPermission(appContext),
        hasPromptedOnce = prefs.getBoolean(KEY_PROMPTED_ONCE, false),
    )

    fun refreshPermissionState() {
        _state.value = readCurrentState()
    }

    fun markPrompted() {
        prefs.edit().putBoolean(KEY_PROMPTED_ONCE, true).apply()
        _state.value = readCurrentState()
    }

    fun setAlertsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ALERTS_ENABLED, enabled).apply()
        if (!enabled) {
            cancelScheduledBackgroundReminder()
            cancelInactivityReminder()
            dismissFoxNotification(appContext)
        }
        _state.value = readCurrentState()
    }

    fun recordActivity(nowMs: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_LAST_PLAYED_AT_MS, nowMs).apply()
        cancelInactivityReminder()
        NotificationManagerCompat.from(appContext).cancel(NOTIFICATION_ID_INACTIVITY)
    }

    fun resetTrackingForNewMatch(culpritId: String) {
        lastAlertedCulpritId = culpritId
        lastAlertedRemaining = Int.MAX_VALUE
        cancelScheduledBackgroundReminder()
        dismissFoxNotification(appContext)
    }

    /**
     * Posts a deduplicated notification when the fox crosses into 3, 2, or 1 steps remaining.
     */
    @SuppressLint("MissingPermission")
    fun maybeNotifyFoxGettingClose(
        culpritId: String,
        foxPosition: Int,
        foxTrackLength: Int,
        outcome: GameOutcome,
    ) {
        val currentState = readCurrentState()
        _state.value = currentState
        if (!currentState.isActive) return

        val level = FoxReminderPolicy.urgentLevel(foxPosition, foxTrackLength, outcome)
        if (level == FoxReminderLevel.NONE) return

        val remaining = FoxReminderPolicy.remainingSteps(foxPosition, foxTrackLength)
        if (culpritId.isNotBlank() && culpritId != lastAlertedCulpritId) {
            lastAlertedCulpritId = culpritId
            lastAlertedRemaining = Int.MAX_VALUE
        }
        if (remaining >= lastAlertedRemaining) return
        lastAlertedRemaining = remaining

        postFoxNotification(
            context = appContext,
            title = appContext.getString(R.string.fox_alert_title_urgent),
            message = FoxReminderPolicy.buildUrgentMessage(remaining),
            notificationId = NOTIFICATION_ID_URGENT,
        )
    }

    /**
     * Schedules a single battery-friendly inexact background reminder if the player leaves mid-match.
     */
    fun scheduleBackgroundReminderIfNeeded(
        isStarted: Boolean,
        outcome: GameOutcome,
        foxPosition: Int,
        foxTrackLength: Int,
    ) {
        val currentState = readCurrentState()
        _state.value = currentState
        if (!currentState.isActive) return
        if (!FoxReminderPolicy.shouldScheduleBackgroundReminder(isStarted, outcome, foxPosition, foxTrackLength)) {
            cancelScheduledBackgroundReminder()
            return
        }

        val remaining = FoxReminderPolicy.remainingSteps(foxPosition, foxTrackLength)
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(appContext, FoxReminderReceiver::class.java).apply {
            putExtra(EXTRA_REMINDER_KIND, KIND_BACKGROUND)
            putExtra(EXTRA_REMAINING_STEPS, remaining)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_REMINDER,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val delayMs = if (remaining <= FoxReminderPolicy.URGENT_THRESHOLD_STEPS) {
            URGENT_BACKGROUND_DELAY_MS
        } else {
            STANDARD_BACKGROUND_DELAY_MS
        }
        try {
            alarmManager.set(
                AlarmManager.RTC_WAKEUP,
                System.currentTimeMillis() + delayMs,
                pendingIntent,
            )
        } catch (e: Exception) {
            Log.w(TAG, "Unable to schedule fox reminder alarm: ${e.message}")
        }
    }

    /**
     * Schedules a single battery-friendly inexact reminder 12 hours after the player leaves the app.
     */
    fun scheduleInactivityReminder(nowMs: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_LAST_PLAYED_AT_MS, nowMs).apply()
        val currentState = readCurrentState()
        _state.value = currentState
        if (!currentState.isActive) {
            cancelInactivityReminder()
            return
        }

        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(appContext, FoxReminderReceiver::class.java).apply {
            putExtra(EXTRA_REMINDER_KIND, KIND_INACTIVITY)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_INACTIVITY,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            alarmManager.set(
                AlarmManager.RTC_WAKEUP,
                nowMs + FoxReminderPolicy.INACTIVITY_REMINDER_DELAY_MS,
                pendingIntent,
            )
        } catch (e: Exception) {
            Log.w(TAG, "Unable to schedule 12-hour inactivity reminder: ${e.message}")
        }
    }

    fun cancelScheduledBackgroundReminder() {
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(appContext, FoxReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_REMINDER,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun cancelInactivityReminder() {
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(appContext, FoxReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_INACTIVITY,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun dismissActiveAlerts() {
        cancelScheduledBackgroundReminder()
        cancelInactivityReminder()
        dismissFoxNotification(appContext)
    }

    fun openSystemNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.w(TAG, "Could not open notification settings: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "FoxReminderNotifier"
        internal const val PREFS_NAME = "outfoxed_notification_prefs"
        internal const val KEY_ALERTS_ENABLED = "alerts_enabled"
        private const val KEY_PROMPTED_ONCE = "permission_prompt_shown"
        internal const val KEY_LAST_PLAYED_AT_MS = "last_played_at_ms"

        internal const val CHANNEL_ID = "outfoxed_fox_alerts"
        internal const val NOTIFICATION_ID_URGENT = 4001
        internal const val NOTIFICATION_ID_BACKGROUND = 4002
        internal const val NOTIFICATION_ID_INACTIVITY = 4003
        internal const val EXTRA_REMAINING_STEPS = "extra_remaining_steps"
        internal const val EXTRA_REMINDER_KIND = "extra_reminder_kind"
        internal const val KIND_BACKGROUND = "background"
        internal const val KIND_INACTIVITY = "inactivity"

        private const val REQUEST_CODE_REMINDER = 4101
        private const val REQUEST_CODE_OPEN_APP = 4102
        private const val REQUEST_CODE_INACTIVITY = 4103
        private const val URGENT_BACKGROUND_DELAY_MS = 3 * 60 * 1000L // 3 min when fox is close
        private const val STANDARD_BACKGROUND_DELAY_MS = 15 * 60 * 1000L // 15 min gentle nudge

        fun hasPostNotificationPermission(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        }

        internal fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(NotificationManager::class.java) ?: return
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.fox_alert_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = context.getString(R.string.fox_alert_channel_desc)
                }
                manager.createNotificationChannel(channel)
            }
        }

        @SuppressLint("MissingPermission")
        internal fun postFoxNotification(
            context: Context,
            title: String,
            message: String,
            notificationId: Int,
        ) {
            if (!hasPostNotificationPermission(context)) return
            ensureNotificationChannel(context)

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentPendingIntent = PendingIntent.getActivity(
                context,
                REQUEST_CODE_OPEN_APP,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_fox_alert)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setOnlyAlertOnce(false)
                .setContentIntent(contentPendingIntent)
                .build()

            try {
                NotificationManagerCompat.from(context).notify(notificationId, notification)
            } catch (e: SecurityException) {
                Log.w(TAG, "Notification permission revoked before posting: ${e.message}")
            }
        }

        internal fun dismissFoxNotification(context: Context) {
            val manager = NotificationManagerCompat.from(context)
            manager.cancel(NOTIFICATION_ID_URGENT)
            manager.cancel(NOTIFICATION_ID_BACKGROUND)
            manager.cancel(NOTIFICATION_ID_INACTIVITY)
        }
    }
}

/**
 * Non-exported receiver triggered by AlarmManager for mid-match background reminders
 * and 12-hour inactivity nudges.
 */
class FoxReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.applicationContext.getSharedPreferences(
            FoxReminderNotifier.PREFS_NAME,
            Context.MODE_PRIVATE,
        )
        if (!prefs.getBoolean(FoxReminderNotifier.KEY_ALERTS_ENABLED, true)) return
        if (!FoxReminderNotifier.hasPostNotificationPermission(context)) return

        when (intent.getStringExtra(FoxReminderNotifier.EXTRA_REMINDER_KIND)) {
            FoxReminderNotifier.KIND_INACTIVITY -> {
                val lastPlayedAt = prefs.getLong(FoxReminderNotifier.KEY_LAST_PLAYED_AT_MS, 0L)
                if (!FoxReminderPolicy.isInactiveForReminder(lastPlayedAt, System.currentTimeMillis())) return
                FoxReminderNotifier.postFoxNotification(
                    context = context,
                    title = context.getString(R.string.fox_alert_title_inactivity),
                    message = FoxReminderPolicy.buildInactivityMessage(),
                    notificationId = FoxReminderNotifier.NOTIFICATION_ID_INACTIVITY,
                )
            }
            else -> {
                val remaining = intent.getIntExtra(FoxReminderNotifier.EXTRA_REMAINING_STEPS, 4)
                FoxReminderNotifier.postFoxNotification(
                    context = context,
                    title = context.getString(R.string.fox_alert_title_background),
                    message = FoxReminderPolicy.buildBackgroundMessage(remaining),
                    notificationId = FoxReminderNotifier.NOTIFICATION_ID_BACKGROUND,
                )
            }
        }
    }
}
