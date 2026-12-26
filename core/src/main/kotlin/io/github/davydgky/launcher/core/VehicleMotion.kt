package io.github.davydgky.launcher.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * How the vehicle speeds up, brakes and turns, from a phone held in the hand of a passenger who looks
 * ahead. Gravity says where up is; the rest of the way the phone is held follows from the screen: what
 * is up on the screen (or behind it, when it is held upright) is ahead. Only the level part of the
 * acceleration counts, so bumps in the road stay out, and a low-pass keeps the hand's trembling out.
 */
class VehicleMotion {

    /** Acceleration to the vehicle's right in m/s² (a right turn), smoothed. */
    var right = 0f
        private set

    /** Acceleration ahead in m/s² (speeding up; negative while braking), smoothed. */
    var forward = 0f
        private set

    private var right1 = 0f
    private var forward1 = 0f

    // Ahead and right in the screen's axes; kept while the phone is held so that ahead cannot be told.
    private var fx = 0f
    private var fy = 1f
    private var fz = 0f
    private var rx = 1f
    private var ry = 0f
    private var rz = 0f

    fun reset() {
        right = 0f
        forward = 0f
        right1 = 0f
        forward1 = 0f
    }

    /**
     * [gravity] and [acceleration] (without gravity) as Android's sensors report them, in the device's
     * axes; [quarterTurns] is the display's rotation (0..3, as Surface.ROTATION_*).
     */
    fun update(gravity: FloatArray, acceleration: FloatArray, quarterTurns: Int, seconds: Float) {
        val norm = sqrt(gravity[0] * gravity[0] + gravity[1] * gravity[1] + gravity[2] * gravity[2])
        if (norm < 1f || seconds <= 0f) return
        val ux = screenX(gravity, quarterTurns) / norm
        val uy = screenY(gravity, quarterTurns) / norm
        val uz = gravity[2] / norm
        // Up on the screen and into the screen, together, made level: ahead, from lying flat to upright.
        val along = uy - uz
        val x = -along * ux
        val y = 1f - along * uy
        val z = -1f - along * uz
        val length = sqrt(x * x + y * y + z * z)
        if (length > MIN_LEVEL) {
            fx = x / length
            fy = y / length
            fz = z / length
            // Right is ahead × up.
            rx = fy * uz - fz * uy
            ry = fz * ux - fx * uz
            rz = fx * uy - fy * ux
        }
        val ax = screenX(acceleration, quarterTurns)
        val ay = screenY(acceleration, quarterTurns)
        val az = acceleration[2]
        // A knock or a drop is no driving: limited before it reaches the filter.
        val toRight = (ax * rx + ay * ry + az * rz).coerceIn(-LIMIT, LIMIT)
        val ahead = (ax * fx + ay * fy + az * fz).coerceIn(-LIMIT, LIMIT)
        val k = 1f - exp(-2f * PI.toFloat() * CUTOFF_HZ * seconds.coerceAtMost(0.1f))
        right1 += (toRight - right1) * k
        right += (right1 - right) * k
        forward1 += (ahead - forward1) * k
        forward += (forward1 - forward) * k
    }

    private fun screenX(v: FloatArray, quarterTurns: Int) = when (quarterTurns) {
        1 -> -v[1]
        2 -> -v[0]
        3 -> v[1]
        else -> v[0]
    }

    private fun screenY(v: FloatArray, quarterTurns: Int) = when (quarterTurns) {
        1 -> v[0]
        2 -> -v[1]
        3 -> -v[0]
        else -> v[1]
    }

    private companion object {
        /** Driving is slower than this, a trembling hand faster (4 to 10 Hz). Lower would lag behind the car. */
        const val CUTOFF_HZ = 1.5f

        /** Harder than an emergency stop. */
        const val LIMIT = 12f

        /** Below this, "ahead" is nearly straight up or down: the phone is held over the head. */
        const val MIN_LEVEL = 0.35f
    }
}

/**
 * The dots drift as if they stood still outside while the vehicle moves on: a right turn carries them to
 * the left, speeding up carries them down, braking up. All lengths in dp, y down as on the screen.
 */
class CueDrift(
    /** The pattern repeats after this much, so the offsets stay small on a long drive. */
    private val periodX: Float,
    private val periodY: Float,
) {
    var x = 0f
        private set
    var y = 0f
        private set

    /** Speed in dp per second. */
    var speedX = 0f
        private set
    var speedY = 0f
        private set

    val speed: Float get() = hypot(speedX, speedY)

    /** Moves on by one frame; false once everything stands still and there is nothing new to draw. */
    fun step(right: Float, forward: Float, gain: Float, seconds: Float): Boolean {
        val dt = seconds.coerceIn(0f, 0.05f)
        var targetX = -right
        var targetY = forward
        // Below a gentle start nothing moves; above, it grows from zero instead of jumping.
        val strength = hypot(targetX, targetY)
        val scale = if (strength <= THRESHOLD) 0f else minOf((strength - THRESHOLD) * gain, MAX_SPEED) / strength
        targetX *= scale
        targetY *= scale
        val k = 1f - exp(-dt / SETTLE_SECONDS)
        speedX += (targetX - speedX) * k
        speedY += (targetY - speedY) * k
        if (scale == 0f && speed < 1f) {
            speedX = 0f
            speedY = 0f
            return false
        }
        x = wrap(x + speedX * dt, periodX)
        y = wrap(y + speedY * dt, periodY)
        return true
    }

    private fun wrap(value: Float, period: Float): Float = ((value % period) + period) % period

    companion object {
        /** What a resting hand and the sensor's noise come to, in m/s². */
        const val THRESHOLD = 0.18f

        /** Fastest drift in dp per second: still dots, not a blur. */
        const val MAX_SPEED = 240f

        private const val SETTLE_SECONDS = 0.06f

        /** True if this acceleration sets resting dots in motion. */
        fun moves(right: Float, forward: Float) = abs(right) > THRESHOLD || abs(forward) > THRESHOLD || hypot(right, forward) > THRESHOLD
    }
}
