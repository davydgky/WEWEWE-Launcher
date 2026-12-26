package io.github.davydgky.launcher.motion

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.view.WindowManager
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.davydgky.launcher.LauncherApplication
import io.github.davydgky.launcher.core.CueDrift
import io.github.davydgky.launcher.data.LauncherPrefs
import io.github.davydgky.launcher.gestures.LockService
import io.github.davydgky.launcher.settings.islandSettings
import io.github.davydgky.launcher.ui.LauncherTheme
import java.io.File
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.SensorEventBuilder
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSensor

/** The motion dots over the screen, driven by sensor readings; also saves pictures for a look. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-xhdpi")
class MotionOverlayTest {

    @get:Rule
    val compose = createComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<LauncherApplication>()
    private val out = File("build/motion").apply { mkdirs() }

    private fun event(type: Int, millis: Long, x: Float, y: Float, z: Float): SensorEvent = SensorEventBuilder.newBuilder()
        .setSensor(ShadowSensor.newInstance(type)).setTimestamp(millis * 1_000_000).setValues(floatArrayOf(x, y, z)).build()

    @Test
    fun theDotsFollowTheSensorsAndNeverTakeATouch() {
        // Frames come with the clock, one every 16 ms, not all at once.
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16))
        val service = Robolectric.buildService(LockService::class.java).get()
        val overlay = MotionOverlay(service)
        overlay.show()
        assertEquals(2, overlay.views.size)
        overlay.views.forEach {
            val flags = (it.layoutParams as WindowManager.LayoutParams).flags
            assertTrue(flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0)
            assertTrue(flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE != 0)
        }
        // Lying flat, a right turn of 3 m/s² for a second.
        for (i in 1L..50L) {
            overlay.sensorListener.onSensorChanged(event(Sensor.TYPE_GRAVITY, i * 20, 0f, 0f, 9.81f))
            overlay.sensorListener.onSensorChanged(event(Sensor.TYPE_LINEAR_ACCELERATION, i * 20, 3f, 0f, 0f))
            ShadowLooper.idleMainLooper(20, java.util.concurrent.TimeUnit.MILLISECONDS)
        }
        assertTrue("dots go left: ${overlay.drift.speedX}", overlay.drift.speedX < -50f)
        overlay.hide(fade = false)
        assertTrue(overlay.views.isEmpty())
    }

    @Test
    fun byHandAndByTheTrip() {
        val motion = app.motion
        fun expect(what: String, showing: Boolean) {
            // Settings are read on a background thread: as long as a slow machine takes.
            val deadline = System.currentTimeMillis() + 20_000
            while (motion.showing.value != showing && System.currentTimeMillis() < deadline) {
                ShadowLooper.idleMainLooper()
                Thread.sleep(10)
            }
            assertEquals(what, showing, motion.showing.value)
        }
        motion.toggle()
        expect("on by hand", true)
        motion.toggle()
        expect("off by hand", false)
        app.appScope.launch { app.settings.setMotion(automatic = true) }
        motion.vehicle(entered = true)
        expect("the trip brings them", true)
        motion.toggle()
        expect("off for this trip", false)
        motion.toggle()
        expect("on again", true)
        motion.vehicle(entered = false)
        expect("the end of the trip takes them away", false)
        motion.vehicle(entered = true)
        expect("back with the next trip", true)
        motion.vehicle(entered = false)
        expect("and gone", false)
    }

    @Test
    fun picturesOfTheDots() {
        val states = listOf(0f to 0f, 2.2f to 0f, 0f to -2.5f, 1.5f to 1.5f)
        val w = 824
        val h = 1830
        val sheet = Bitmap.createBitmap(states.size * (w + 40), h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        states.forEachIndexed { index, (right, forward) ->
            val dark = index % 2 == 1
            canvas.save()
            canvas.translate(index * (w + 40f), 0f)
            page(canvas, w, h, dark)
            val drift = CueDrift(CuesView.PERIOD_X, CuesView.PERIOD_Y)
            repeat(47) { drift.step(right, forward, MotionOverlay.GAIN_NORMAL, 1 / 60f) }
            for (edge in listOf(false, true)) {
                val view = CuesView(app, drift, rightEdge = edge)
                view.setBars(32f, 24f)
                val band = (CuesView.BAND * 2).toInt()
                view.layout(0, 0, band, h)
                canvas.save()
                if (edge) canvas.translate((w - band).toFloat(), 0f)
                canvas.clipRect(0, 0, band, h)
                view.draw(canvas)
                canvas.restore()
            }
            canvas.restore()
        }
        File(out, "dots.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        // At rest there are dots at both edges and none in the status bar.
        assertTrue((0 until 92).any { x -> (100 until 400).any { y -> sheet.getPixel(x, y) != Color.WHITE && sheet.getPixel(x, y) != sheet.getPixel(300, 1700) } })
    }

    private fun page(canvas: Canvas, w: Int, h: Int, dark: Boolean) {
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { color = if (dark) 0xFF101114.toInt() else Color.WHITE })
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (dark) 0xFFDDDDDD.toInt() else 0xFF222222.toInt(); textSize = 32f }
        canvas.drawText("14:55", 48f, 44f, text)
        canvas.drawCircle(w / 2f, 34f, 22f, Paint(Paint.ANTI_ALIAS_FLAG))
        for (line in 0..32) canvas.drawText("Ein Text zum Lesen während der Fahrt, Zeile $line", 32f, 130f + line * 50, text)
    }

    @Test
    @Config(qualifiers = "de-w412dp-h2600dp-xhdpi")
    fun pictureOfTheSettings() {
        compose.setContent {
            LauncherTheme {
                Surface(Modifier.width(412.dp).testTag("settings")) {
                    LazyColumn { islandSettings(LauncherPrefs(), notificationAccess = true, resumeCount = 0, openPermissions = {}) }
                }
            }
        }
        compose.waitForIdle()
        val image = compose.onNodeWithTag("settings").captureToImage().asAndroidBitmap()
        File(out, "settings.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
