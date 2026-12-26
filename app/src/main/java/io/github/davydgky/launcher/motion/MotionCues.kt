package io.github.davydgky.launcher.motion

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionRequest
import com.google.android.gms.location.ActivityTransitionResult
import com.google.android.gms.location.DetectedActivity
import io.github.davydgky.launcher.data.LauncherSettings
import io.github.davydgky.launcher.launcherApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Whether the motion dots show: dots at the screen's edges that move with the vehicle, against motion
 * sickness while looking at the phone as a passenger. Switched on by hand (settings, the island's
 * shortcut, the Quick Settings tile), or by themselves while Android's activity recognition says the
 * phone is in a vehicle. [MotionOverlay] draws them.
 */
class MotionCues(private val context: Context, private val settings: LauncherSettings, private val scope: CoroutineScope) {

    private val inVehicle = MutableStateFlow(false)

    /** Switched off by hand during this trip: they stay away until the next one. */
    private val dismissed = MutableStateFlow(false)

    /** The switch as last set by hand; null until then: as stored. A tap counts at once, not once it is saved. */
    private val byHand = MutableStateFlow<Boolean?>(null)

    val showing: StateFlow<Boolean> = combine(settings.prefs, inVehicle, dismissed, byHand) { prefs, vehicle, off, hand ->
        (hand ?: prefs.motionCues) || (prefs.motionAutomatic && vehicle && !off)
    }.stateIn(scope, SharingStarted.Eagerly, false)

    fun toggle() = set(!showing.value)

    fun set(on: Boolean) {
        dismissed.value = !on
        switch(on)
    }

    private fun switch(on: Boolean) {
        byHand.value = on
        scope.launch { settings.setMotion(cues = on) }
    }

    internal fun vehicle(entered: Boolean) {
        inVehicle.value = entered
        dismissed.value = false
        // Switched on by hand and forgotten: the end of the trip switches them off as well.
        if (!entered) switch(false)
    }

    /** Asks Android to report the start and end of a trip, or stops it; asked again after every restart. */
    @SuppressLint("MissingPermission")
    fun watchTrips(on: Boolean) {
        val intent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, TripReceiver::class.java),
            // Play services writes the result into it.
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        runCatching {
            val client = ActivityRecognition.getClient(context)
            if (on && canDetectTrips(context)) {
                val transitions = listOf(ActivityTransition.ACTIVITY_TRANSITION_ENTER, ActivityTransition.ACTIVITY_TRANSITION_EXIT).map {
                    ActivityTransition.Builder().setActivityType(DetectedActivity.IN_VEHICLE).setActivityTransition(it).build()
                }
                client.requestActivityTransitionUpdates(ActivityTransitionRequest(transitions), intent)
                    .addOnFailureListener { Log.w(TAG, "Trips are not reported", it) }
            } else {
                inVehicle.value = false
                client.removeActivityTransitionUpdates(intent)
            }
        }.onFailure { Log.w(TAG, "No activity recognition", it) }
    }

    companion object {
        private const val TAG = "MotionCues"

        fun canDetectTrips(context: Context) =
            context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
    }
}

/** A trip began or ended, reported by Android's activity recognition. */
class TripReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val last = runCatching { ActivityTransitionResult.extractResult(intent) }.getOrNull()
            ?.transitionEvents?.lastOrNull { it.activityType == DetectedActivity.IN_VEHICLE } ?: return
        context.launcherApp.motion.vehicle(entered = last.transitionType == ActivityTransition.ACTIVITY_TRANSITION_ENTER)
    }
}
