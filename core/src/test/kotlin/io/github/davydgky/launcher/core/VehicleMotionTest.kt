package io.github.davydgky.launcher.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Drives simulated from the vehicle's side, seen through a phone held in every usual way. */
class VehicleMotionTest {

    /** The phone's axes in the vehicle's (right, ahead, up): tilted back by [tilt] degrees from flat (0) to upright (90). */
    private class Hold(val tilt: Double, val turns: Int = 0, val roll: Double = 0.0) {
        fun toDevice(right: Double, ahead: Double, up: Double): FloatArray {
            val t = tilt * PI / 180
            // Screen axes: x right, y up on the screen, z out of the screen.
            val sx = right
            val sy = ahead * cos(t) + up * sin(t)
            val sz = -ahead * sin(t) + up * cos(t)
            val r = roll * PI / 180
            val x = sx * cos(r) + sy * sin(r)
            val y = -sx * sin(r) + sy * cos(r)
            // Back from the screen's axes to the device's, for a rotated display.
            return when (turns) {
                1 -> floatArrayOf(y.toFloat(), (-x).toFloat(), sz.toFloat())
                2 -> floatArrayOf((-x).toFloat(), (-y).toFloat(), sz.toFloat())
                3 -> floatArrayOf((-y).toFloat(), x.toFloat(), sz.toFloat())
                else -> floatArrayOf(x.toFloat(), y.toFloat(), sz.toFloat())
            }
        }
    }

    private fun drive(hold: Hold, seconds: Double, motion: VehicleMotion = VehicleMotion(), acceleration: (Double) -> Triple<Double, Double, Double>): VehicleMotion {
        val dt = 0.02
        var t = 0.0
        while (t < seconds) {
            val (right, ahead, up) = acceleration(t)
            motion.update(hold.toDevice(0.0, 0.0, 9.81), hold.toDevice(right, ahead, up), hold.turns, dt.toFloat())
            t += dt
        }
        return motion
    }

    private val holds = listOf(0.0, 20.0, 45.0, 70.0, 90.0).flatMap { tilt -> (0..3).map { Hold(tilt, it) } } +
        listOf(Hold(45.0, roll = 15.0), Hold(60.0, roll = -20.0))

    @Test
    fun turnsAndSpeedAreTheSameHoweverThePhoneIsHeld() {
        for (hold in holds) {
            val turn = drive(hold, 3.0) { Triple(2.0, 0.0, 0.0) }
            assertEquals("right, tilt ${hold.tilt} turns ${hold.turns} roll ${hold.roll}", 2f, turn.right, 0.25f)
            // A phone held askew takes a little of a turn for speeding up; never more than a quarter of it.
            assertEquals("ahead, tilt ${hold.tilt} turns ${hold.turns} roll ${hold.roll}", 0f, turn.forward, 0.7f)
            val brake = drive(hold, 3.0) { Triple(0.0, -3.0, 0.0) }
            assertEquals("braking, tilt ${hold.tilt} turns ${hold.turns}", -3f, brake.forward, 0.3f)
        }
    }

    @Test
    fun bumpsAndTremblingHandsMoveNothing() {
        for (hold in holds) {
            val bumps = drive(hold, 5.0) { t -> Triple(0.0, 0.0, 4 * sin(2 * PI * 2 * t)) }
            assertFalse("bumps, tilt ${hold.tilt}", CueDrift.moves(bumps.right, bumps.forward))
        }
        // A strong tremble of 1 m/s² at 6 Hz.
        val motion = VehicleMotion()
        var most = 0f
        drive(Hold(45.0), 5.0, motion) { t ->
            most = maxOf(most, abs(motion.right), abs(motion.forward))
            Triple(sin(2 * PI * 6 * t), cos(2 * PI * 6 * t), 0.0)
        }
        assertTrue("tremble gets through as $most", most < CueDrift.THRESHOLD)
    }

    @Test
    fun followsWithinAThirdOfASecond() {
        val motion = drive(Hold(45.0), 0.33) { Triple(0.0, 2.0, 0.0) }
        assertTrue("after 0.33 s: ${motion.forward}", motion.forward > 1.5f)
    }

    private fun drift(right: Float, forward: Float): CueDrift = CueDrift(1_000f, 1_000f).apply { repeat(60) { step(right, forward, 55f, 1 / 60f) } }

    @Test
    fun theDotsStayBehind() {
        assertTrue("right turn: to the left", drift(2f, 0f).speedX < -50f)
        assertTrue("left turn: to the right", drift(-2f, 0f).speedX > 50f)
        assertTrue("speeding up: down", drift(0f, 2f).speedY > 50f)
        assertTrue("braking: up", drift(0f, -2f).speedY < -50f)
    }

    @Test
    fun theDotsRestOnAnEvenRoadAndNeverRace() {
        val drift = drift(2f, 1f)
        var frames = 0
        while (drift.step(0.05f, 0.05f, 55f, 1 / 60f)) frames++
        assertTrue("came to rest after $frames frames", frames < 60)
        val x = drift.x
        assertFalse(drift.step(0.05f, 0f, 55f, 1 / 60f))
        assertEquals(x, drift.x, 0f)
        assertTrue(drift(12f, 12f).speed <= CueDrift.MAX_SPEED + 0.1f)
    }

    @Test
    fun thePatternRepeats() {
        val drift = CueDrift(52f, 60f)
        repeat(6_000) {
            drift.step(3f, -3f, 55f, 1 / 60f)
            assertTrue(drift.x in 0f..52f && drift.y in 0f..60f)
        }
    }
}
