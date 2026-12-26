package io.github.davydgky.launcher.motion

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.Choreographer
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import io.github.davydgky.launcher.core.CueDrift
import io.github.davydgky.launcher.core.VehicleMotion
import kotlin.math.floor
import kotlin.math.hypot

/**
 * The motion dots: a narrow window at the left and one at the right edge of the screen, over every app
 * and never in the way of a touch. The sensors only run while the dots show and the screen is on, and
 * nothing is drawn anew while the vehicle goes straight at an even speed.
 */
class MotionOverlay(private val service: AccessibilityService) {

    private val windowManager = service.getSystemService(WindowManager::class.java)
    private val displays = service.getSystemService(DisplayManager::class.java)
    private val sensors = service.getSystemService(SensorManager::class.java)
    private val main = Handler(Looper.getMainLooper())

    private val motion = VehicleMotion()
    internal val drift = CueDrift(CuesView.PERIOD_X, CuesView.PERIOD_Y)
    internal var views = emptyList<CuesView>()
        private set
    private var turns = 0
    private var hidden = false

    /** How far the dots move for the same acceleration, in dp/s per m/s². */
    var gain = GAIN_NORMAL

    fun show() {
        if (views.isNotEmpty()) return
        val added = listOf(Gravity.LEFT, Gravity.RIGHT).map { side ->
            CuesView(service, drift, rightEdge = side == Gravity.RIGHT) to params(side)
        }
        views = added.mapNotNull { (view, params) -> view.takeIf { runCatching { windowManager.addView(view, params) }.isSuccess } }
        if (views.isEmpty()) return
        views.forEach {
            it.visibility = if (hidden) View.INVISIBLE else View.VISIBLE
            it.alpha = 0f
            it.animate().alpha(1f).setDuration(FADE_MS)
        }
        readRotation()
        displays.registerDisplayListener(displayListener, main)
        service.registerReceiver(
            screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
            },
            Context.RECEIVER_NOT_EXPORTED,
        )
        if (service.getSystemService(PowerManager::class.java).isInteractive) listen()
    }

    fun hide(fade: Boolean = true) {
        if (views.isEmpty()) return
        stopListening()
        displays.unregisterDisplayListener(displayListener)
        runCatching { service.unregisterReceiver(screenReceiver) }
        views.forEach { view ->
            val remove = Runnable { runCatching { windowManager.removeViewImmediate(view) } }
            // The accessibility service may be going: then there is no time left to fade.
            if (fade) view.animate().alpha(0f).setDuration(FADE_MS).withEndAction(remove) else remove.run()
        }
        views = emptyList()
    }

    /** Not in a screenshot of what lies below. */
    fun hideForScreenshot(hidden: Boolean) {
        this.hidden = hidden
        views.forEach { it.visibility = if (hidden) View.INVISIBLE else View.VISIBLE }
    }

    @SuppressLint("RtlHardcoded")
    private fun params(side: Int) = WindowManager.LayoutParams(
        (CuesView.BAND * service.resources.displayMetrics.density).toInt(),
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or side
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        fitInsetsTypes = 0
        windowAnimations = 0
        title = "WEWEWE Motion"
    }

    // region Sensors

    private val gravity = FloatArray(3)
    private var hasGravity = false
    private var lastSample = 0L

    internal val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            when (event.sensor.type) {
                Sensor.TYPE_GRAVITY -> {
                    event.values.copyInto(gravity, endIndex = 3)
                    hasGravity = true
                }
                Sensor.TYPE_LINEAR_ACCELERATION -> {
                    val seconds = if (lastSample == 0L) 0f else (event.timestamp - lastSample) / 1e9f
                    lastSample = event.timestamp
                    if (!hasGravity) return
                    motion.update(gravity, event.values, turns, seconds)
                    if (CueDrift.moves(motion.right, motion.forward)) startDrawing()
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private fun listen() {
        hasGravity = false
        lastSample = 0L
        motion.reset()
        for (type in intArrayOf(Sensor.TYPE_GRAVITY, Sensor.TYPE_LINEAR_ACCELERATION)) {
            sensors.getDefaultSensor(type)?.let { sensors.registerListener(sensorListener, it, SensorManager.SENSOR_DELAY_GAME, main) }
        }
    }

    private fun stopListening() {
        sensors.unregisterListener(sensorListener)
        motion.reset()
        drawing = false
        Choreographer.getInstance().removeFrameCallback(frame)
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            stopListening()
            if (intent.action == Intent.ACTION_SCREEN_ON) listen()
        }
    }

    // Turning the phone from one landscape to the other changes no configuration, only the display.
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayChanged(displayId: Int) = readRotation()
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
    }

    private fun readRotation() {
        turns = displays.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: 0
    }

    // endregion

    // region Frames

    private var drawing = false
    private var lastFrame = 0L

    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(now: Long) {
            if (!drawing) return
            val seconds = if (lastFrame == 0L) 1 / 60f else (now - lastFrame) / 1e9f
            lastFrame = now
            drawing = drift.step(motion.right, motion.forward, gain, seconds)
            views.forEach { it.invalidate() }
            if (drawing) Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private fun startDrawing() {
        if (drawing || views.isEmpty()) return
        drawing = true
        lastFrame = 0L
        Choreographer.getInstance().postFrameCallback(frame)
    }

    // endregion

    companion object {
        const val GAIN_GENTLE = 35f
        const val GAIN_NORMAL = 60f
        const val GAIN_STRONG = 100f
        private const val FADE_MS = 350L
    }
}

/**
 * One edge's dots. They are part of one pattern over the whole screen that [drift] moves; this view is
 * the strip of it at the edge, fading out towards the middle and before the system's bars.
 */
@SuppressLint("ViewConstructor")
class CuesView(context: Context, private val drift: CueDrift, private val rightEdge: Boolean) : View(context) {

    private val density = resources.displayMetrics.density
    private var barTop = 0f
    private var barBottom = 0f

    // Dark with a light rim: to be seen on any app, bright or dark, without knowing what lies below.
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); strokeCap = Paint.Cap.ROUND }
    private val core = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1B1B1F.toInt(); strokeCap = Paint.Cap.ROUND }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        // Smooth, but nothing that needs the display at its fastest.
        if (Build.VERSION.SDK_INT >= 35) requestedFrameRate = REQUESTED_FRAME_RATE_CATEGORY_NORMAL
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        val bars = insets.getInsets(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
        setBars(bars.top / density, bars.bottom / density)
        return insets
    }

    /** The status bar's and the navigation bar's height in dp: the dots stay out of both. */
    fun setBars(top: Float, bottom: Float) {
        barTop = top
        barBottom = bottom
        invalidate()
    }

    override fun hasOverlappingRendering() = false

    override fun onDraw(canvas: Canvas) {
        val width = width / density
        val height = height / density
        if (width <= 0f || height <= 0f) return
        canvas.save()
        canvas.scale(density, density)
        // Moving, a dot becomes an oval along its way, the faster the longer.
        val speed = drift.speed
        val stretch = (speed * STRETCH_SECONDS).coerceAtMost(DOT * 1.1f)
        val dx = if (speed > 0f) drift.speedX / speed * stretch / 2 else 0f
        val dy = if (speed > 0f) drift.speedY / speed * stretch / 2 else 0f
        // Both edges start with a column as far from the edge, whatever the screen's width.
        val originX = (if (rightEdge) width - FIRST else FIRST) + drift.x
        val fromColumn = floor((-MARGIN - originX) / STEP_X).toInt()
        val toColumn = floor((width + MARGIN - originX) / STEP_X).toInt() + 1
        for (column in fromColumn..toColumn) {
            val x = originX + column * STEP_X
            val inside = if (rightEdge) width - x else x
            val across = fade(BAND - DOT / 2 - inside, FADE_ACROSS)
            if (across <= 0f || inside < -MARGIN) continue
            // Every other column sits half a step lower.
            val shift = if (column and 1 == 0) 0f else STEP_Y / 2
            var y = drift.y + shift - STEP_Y * 2
            while (y < height + STEP_Y) {
                val alpha = across * fade(y - barTop - DOT, FADE_ALONG) * fade(height - barBottom - DOT - y, FADE_ALONG)
                if (alpha > 0f) dot(canvas, x, y, dx, dy, alpha)
                y += STEP_Y
            }
        }
        canvas.restore()
    }

    private fun dot(canvas: Canvas, x: Float, y: Float, dx: Float, dy: Float, alpha: Float) {
        rim.alpha = (alpha * RIM_ALPHA * 255).toInt()
        core.alpha = (alpha * CORE_ALPHA * 255).toInt()
        // Smaller where it fades, so it seems to come from the edge instead of blinking in.
        val size = DOT * (0.6f + 0.4f * alpha)
        rim.strokeWidth = size + RIM * 2
        core.strokeWidth = size
        if (hypot(dx, dy) < 0.05f) {
            canvas.drawPoint(x, y, rim)
            canvas.drawPoint(x, y, core)
        } else {
            canvas.drawLine(x - dx, y - dy, x + dx, y + dy, rim)
            canvas.drawLine(x - dx, y - dy, x + dx, y + dy, core)
        }
    }

    private fun fade(distance: Float, over: Float): Float {
        val t = (distance / over).coerceIn(0f, 1f)
        return t * t * (3 - 2 * t)
    }

    companion object {
        /** Width of the strip at each edge in dp. */
        const val BAND = 46f
        private const val DOT = 11f
        private const val RIM = 1.5f
        private const val FIRST = 13f
        private const val STEP_X = 28f
        private const val STEP_Y = 74f

        /** Two columns, because every other one is shifted. */
        const val PERIOD_X = STEP_X * 2
        const val PERIOD_Y = STEP_Y

        private const val FADE_ACROSS = 20f
        private const val FADE_ALONG = 24f
        private const val MARGIN = 14f
        private const val STRETCH_SECONDS = 0.09f
        private const val RIM_ALPHA = 0.7f
        private const val CORE_ALPHA = 0.62f
    }
}
