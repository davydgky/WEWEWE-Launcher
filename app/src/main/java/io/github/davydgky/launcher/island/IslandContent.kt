package io.github.davydgky.launcher.island

import android.content.ContentUris
import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import android.provider.CalendarContract
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.layout.heightIn
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.DisposableEffect
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.davydgky.launcher.R
import io.github.davydgky.launcher.core.Durations
import io.github.davydgky.launcher.core.IslandPicker
import io.github.davydgky.launcher.core.LiveCandidate
import io.github.davydgky.launcher.core.LiveKind
import io.github.davydgky.launcher.launcherApp
import io.github.davydgky.launcher.organizer.Todo
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

// The island is black like the camera it surrounds; on it, colours as on the iPhone's island.
// The island's colours, by meaning (see IslandDesign).
private val Surface = IslandColors.Black
private val Tile = IslandColors.Dusk
private val TileHigh = IslandColors.Plum
private val Secondary = IslandColors.Fog
private val Orange = IslandColors.Butter
private val Green = IslandColors.Mint
private val Blue = IslandColors.Lilac
private val Yellow = IslandColors.Butter
private val Indigo = IslandColors.Lilac
private val Attention = IslandColors.Rose

/** One thing the island can show next to the camera. */
private sealed interface Shown {
    val key: String

    data class Live(val item: LiveItem) : Shown {
        override val key get() = "live:" + item.key
    }

    data class Media(val info: MediaInfo) : Shown {
        override val key get() = "media:" + info.packageName
    }

    data class Event(val event: SoonEvent) : Shown {
        override val key get() = "event"
    }

    data object Torch : Shown {
        override val key get() = "torch"
    }

    data object Awake : Shown {
        override val key get() = "awake"
    }

    /** A reminder with a time that is due soon or just was. */
    data class Reminder(val todo: Todo) : Shown {
        override val key get() = "reminder:" + todo.id
    }
}

/** Sizes of the island's shapes in dp, from where the camera is. */
private class IslandSizes(g: IslandGeometry, sideWidth: Dp, mascot: Boolean) {
    val density = g.density
    val pillTop = (g.pillTop / density).dp
    val pillHeight = (g.pillHeight / density).dp
    /** Room left free around the camera, between the left and the right half of the island. */
    val holeGap = ((g.holeWidth / density) + 8f).dp
    /** Room for the mascot beside the camera. */
    val mascotSlot = pillHeight * 1.15f + 6.dp
    /** At rest: the ring around the camera, or the mascot beside it (the pill stays centred on the camera). */
    val idleWidth = if (mascot) holeGap + mascotSlot * 2 else maxOf(pillHeight, holeGap)
    /**
     * At rest with the mascot the pill only reaches out on the mascot's side: on the other it ends round
     * around the camera, nothing empty beside it. [idleShift] moves it so the camera stays in its place.
     */
    val idleMascotWidth = mascotSlot + holeGap / 2 + pillHeight / 2
    val idleShift = (pillHeight / 2 - mascotSlot - holeGap / 2) / 2
    /** Width on each side of the camera; narrow enough by default to leave the status bar's icons free. */
    val side = sideWidth
    val compactWidth = holeGap + side * 2
    val bubble = pillHeight
    val bubbleGap = 6.dp
    /** Widest the window can be while staying centred on the camera. */
    val maxWidth = (2 * min(g.centerX, g.screenWidth - g.centerX) / density).dp
    val peekWidth = minOf(maxWidth - 16.dp, 420.dp)
    val systemPeekWidth = minOf(maxWidth - 20.dp, holeGap + 240.dp)
    val expandedWidth = minOf(maxWidth - 16.dp, 440.dp)
    /** Tallest the opened island's pages get; each is only as tall as what it shows. */
    val paneHeight = (g.screenHeight / density * 0.55f).dp.coerceIn(340.dp, 520.dp)
    val corner = 40.dp
}

private enum class PeekStyle { Notification, System }

private fun Peek.style() = if (kind == PeekKind.Notification || kind == PeekKind.Reminder) PeekStyle.Notification else PeekStyle.System

@Composable
fun IslandContent(controller: IslandController) = IslandTypography { IslandContentTyped(controller) }

@Composable
private fun IslandContentTyped(controller: IslandController) {
    val geometry = controller.geometry ?: return
    val hub = controller.hub
    val context = LocalContext.current
    val live by hub.liveItems.collectAsState()
    val media by hub.media.current.collectAsState()
    val peek by hub.peek.collectAsState()
    val event by hub.nextEvent.collectAsState()
    val keepAwake by hub.keepAwake.collectAsState()
    val torch by context.launcherApp.torch.isOn.collectAsState()
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(15_000)
            value = System.currentTimeMillis()
        }
    }

    val organizer by context.launcherApp.organizer.organizer.collectAsState()
    val todos = organizer?.todos.orEmpty()
    val all = remember(live, media, event, torch, keepAwake, todos, now) { shownActivities(live, media, event, torch, keepAwake, todos, now) }
    // While Android shows chips of its own beside the camera (a call, a timer as a Live Update), the island
    // makes room for them: only the ring around the camera, everything else when it is opened. Beside the
    // chips it would show the same thing a second time and lie over them. Quiet, it never shows anything there.
    val systemChips = live.any { it.systemChip }
    val shown = if (systemChips || controller.quiet) emptyList() else all
    val primary = shown.firstOrNull()
    val secondary = shown.getOrNull(1)
    val mascotAtRest = controller.mascot && !systemChips
    // The mascot shows the phone's state in its colours: charging, a low battery, do not disturb.
    val battery by hub.battery.collectAsState()
    val quiet by hub.doNotDisturb.collectAsState()
    val restMood = restMoodOf(battery, quiet)
    val restLevel = battery.level.takeIf { it >= 0 }?.div(100f)

    // Text on the right (a running call, a timer, "in 5 Min.") widens the island just enough to fit.
    val german = LocalConfiguration.current.locales[0].language == "de"
    val sample = trailingSample(primary, now, german, context)
    val measurer = rememberTextMeasurer()
    val localDensity = LocalDensity.current
    val textWidth = remember(sample, localDensity) {
        sample?.let { with(localDensity) { measurer.measure(it, TrailingStyle).size.width.toDp() } }
    }
    val side = textWidth?.let { (it + TrailingPadding + 6.dp).coerceIn(controller.sideWidth.dp, MaxTextSide) } ?: controller.sideWidth.dp
    val sizes = remember(geometry, side, mascotAtRest) { IslandSizes(geometry, side, mascotAtRest) }
    val currentPeek = peek
    val mode = when {
        controller.hidden -> IslandMode.Hidden
        controller.expanded -> IslandMode.Expanded
        currentPeek != null -> IslandMode.Peek
        primary != null -> IslandMode.Compact
        else -> IslandMode.Idle
    }

    // The window follows the island: small around the pill, large while open or dragged.
    val large = mode == IslandMode.Expanded || controller.dragging
    val peekStyle = currentPeek?.style()
    val request = remember(mode, large, secondary != null, peekStyle, sizes, geometry) {
        windowRequestFor(mode, large, secondary != null, peekStyle, sizes, geometry)
    }
    LaunchedEffect(request) { controller.windowRequest = request }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // A larger window arrives a frame or two after it was asked for. Until then the island keeps the
        // shape it had: drawn into the old, smaller window it would be cut off and jump.
        val fits = request.width <= constraints.maxWidth + 2 && request.height <= constraints.maxHeight + 2
        val last = remember { ShownMode() }
        val display = if (fits || mode == IslandMode.Hidden) mode else last.mode
        SideEffect { last.mode = display }
        // Battery: at rest and beside the camera the island asks for a low frame rate, so its small motions
        // do not keep the display at its highest; opened, dragged or with a message it moves at full rate.
        val view = LocalView.current
        val busy = display == IslandMode.Expanded || display == IslandMode.Peek || controller.dragging
        SideEffect {
            if (android.os.Build.VERSION.SDK_INT >= 35) {
                view.requestedFrameRate = if (busy) android.view.View.REQUESTED_FRAME_RATE_CATEGORY_DEFAULT else android.view.View.REQUESTED_FRAME_RATE_CATEGORY_LOW
            }
        }

        if (display == IslandMode.Expanded) {
            // A tap beside the opened island closes it.
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { controller.collapse() } })
        }
        if (display != IslandMode.Hidden) {
            val bubble = display == IslandMode.Compact && secondary != null
            // With a second activity, the box is as wide as both on each side, so the pill stays on the camera
            // and the bubble beside it is inside the box (touches outside a layout's bounds do not reach it).
            val width = if (bubble) Modifier.width(sizes.compactWidth + (sizes.bubbleGap + sizes.bubble) * 2) else Modifier
            Box(Modifier.align(Alignment.TopCenter).padding(top = sizes.pillTop).then(width)) {
                // At rest with the mascot the pill sits to the camera's left (see IslandSizes.idleShift).
                val shift by animateDpAsState(
                    if (display == IslandMode.Idle && mascotAtRest) sizes.idleShift else 0.dp,
                    spring(dampingRatio = 0.8f, stiffness = 420f),
                    label = "islandShift",
                )
                IslandSurface(controller, sizes, display, primary, currentPeek, shown, mascotAtRest, Modifier.align(Alignment.TopCenter).offset(x = shift))
                androidx.compose.animation.AnimatedVisibility(
                    display == IslandMode.Idle && mascotAtRest && !controller.dragging,
                    Modifier.align(Alignment.TopCenter).offset(x = shift),
                    enter = fadeIn(tween(220, delayMillis = 120)),
                    exit = fadeOut(tween(80)),
                ) {
                    RestingMascot(sizes, restMood, restLevel, background = controller.idleVisible)
                }
                if (bubble && secondary != null) {
                    Bubble(secondary, sizes, Modifier.align(Alignment.TopEnd), onTap = controller::expand)
                }
            }
        }
    }
}

/** The shape the island showed last; not state, it only bridges the frames until the window has grown. */
private class ShownMode(var mode: IslandMode = IslandMode.Idle)

/** The window for [mode], in pixels, centred on the island and never wider than the screen allows. */
private fun windowRequestFor(
    mode: IslandMode,
    large: Boolean,
    bubble: Boolean,
    peekStyle: PeekStyle?,
    sizes: IslandSizes,
    geometry: IslandGeometry,
): WindowRequest {
    val d = sizes.density
    fun px(dp: Dp) = (dp.value * d).roundToInt()
    val maxWidth = px(sizes.maxWidth)
    // Generous margins: a finger needs more room than the pill itself, especially around a small camera.
    val margin = 12.dp
    val bottom = sizes.pillTop + margin
    fun request(width: Dp, height: Dp) = WindowRequest(px(width).coerceAtMost(maxWidth), px(height), large = false)
    return when {
        mode == IslandMode.Hidden -> WindowRequest(1, 1, large = false, touchable = false)
        large -> WindowRequest(maxWidth, (geometry.screenHeight * 0.85f).roundToInt(), large = true)
        mode == IslandMode.Peek -> {
            val width = if (peekStyle == PeekStyle.Notification) sizes.peekWidth else sizes.systemPeekWidth
            val height = sizes.pillHeight + if (peekStyle == PeekStyle.Notification) 96.dp else 0.dp
            request(width + margin * 2, bottom + height + margin)
        }
        mode == IslandMode.Compact -> {
            val extra = if (bubble) (sizes.bubbleGap + sizes.bubble) * 2 else 0.dp
            request(sizes.compactWidth + extra + margin * 2, bottom + sizes.pillHeight + margin)
        }
        else -> request(maxOf(sizes.idleWidth + margin * 2, MinTouchWidth), bottom + sizes.pillHeight + margin)
    }
}

/** The idle island is small; its window is at least this wide, so it is easy to hit. */
private val MinTouchWidth = 72.dp

/** Running before paused, calls before timers before music, as [IslandPicker] decides. */
private fun shownActivities(
    live: List<LiveItem>,
    media: MediaInfo?,
    event: SoonEvent?,
    torch: Boolean,
    keepAwake: Boolean,
    todos: List<Todo>,
    now: Long,
): List<Shown> {
    val all = buildList<Pair<Shown, LiveCandidate>> {
        live.forEach { add(Shown.Live(it) to LiveCandidate(it.key, it.kind, it.updatedAt, it.running)) }
        // Paused music stays next to the camera for two minutes, then only in the opened island.
        if (media != null && (media.playing || now - media.changedAt < PAUSED_MEDIA_MS)) {
            add(Shown.Media(media) to LiveCandidate("media", LiveKind.Media, media.changedAt, media.playing))
        }
        if (event != null && event.begin - now <= SOON_EVENT_MS) add(Shown.Event(event) to LiveCandidate("event", LiveKind.Event, event.begin))
        // A reminder sits next to the camera from 15 minutes before its time until 10 minutes after.
        todos.filter { !it.done && it.hasTime && (it.dueAtMillis ?: 0L) - now in -REMINDER_AFTER_MS..SOON_EVENT_MS }
            .minByOrNull { it.dueAtMillis!! }
            ?.let { add(Shown.Reminder(it) to LiveCandidate("reminder:" + it.id, LiveKind.Event, it.dueAtMillis!!)) }
        if (torch) add(Shown.Torch to LiveCandidate("torch", LiveKind.Other, 0))
        if (keepAwake) add(Shown.Awake to LiveCandidate("awake", LiveKind.Other, 0))
    }
    val byKey = all.associate { (shown, candidate) -> candidate.key to shown }
    return IslandPicker.order(all.map { it.second }).mapNotNull { byKey[it.key] }
}

private const val PAUSED_MEDIA_MS = 120_000L
private const val SOON_EVENT_MS = 15 * 60_000L
private const val REMINDER_AFTER_MS = 10 * 60_000L

@Composable
private fun IslandSurface(
    controller: IslandController,
    sizes: IslandSizes,
    mode: IslandMode,
    primary: Shown?,
    peek: Peek?,
    shown: List<Shown>,
    mascotAtRest: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(sizes.corner)
    val idleInvisible = mode == IslandMode.Idle && !controller.idleVisible
    val color by animateColorAsState(if (idleInvisible) Color.Transparent else Surface, label = "islandColor")
    val key = when (mode) {
        IslandMode.Compact -> "compact:" + primary?.key
        IslandMode.Peek -> "peek:" + peek?.id
        else -> mode.name
    }
    val density = sizes.density
    // The gesture outlives a change of shape (pulling the island down opens it under the finger), so it
    // reads what is shown now instead of being restarted with it.
    val currentMode by rememberUpdatedState(mode)
    val currentPeek by rememberUpdatedState(peek)
    val currentPrimary by rememberUpdatedState(primary)
    // The black surface takes its size from what it shows and springs between sizes on its own; the
    // content inside only fades. One layout animation instead of two keeps the frames even.
    Box(
        modifier
            .graphicsLayer {
                // Pulled like rubber: it stretches a little, ever less the further it goes.
                val travel = controller.drag.value
                val max = 220f * density
                val pull = if (travel >= 0f) max * (travel / max) / (1f + travel / max) else -max * (-travel / max) / (1f + -travel / max)
                val height = size.height.coerceAtLeast(1f)
                val ratio = (pull / height).coerceIn(-0.15f, 0.35f)
                scaleY = 1f + ratio * 0.4f
                scaleX = 1f + ratio * 0.06f
                transformOrigin = TransformOrigin(0.5f, 0f)
            }
            .clip(shape)
            .background(color)
            .islandGestures(controller, currentMode = { currentMode }, onTap = { started ->
                when (started) {
                    IslandMode.Peek -> currentPeek?.let { openPeek(controller, it) }
                    IslandMode.Expanded, IslandMode.Hidden -> Unit
                    else -> controller.expand()
                }
            }, onLongPress = { started ->
                when (started) {
                    IslandMode.Idle -> controller.openSearch()
                    IslandMode.Compact -> currentPrimary?.let { openShown(controller, it) }
                    IslandMode.Peek -> controller.expand()
                    else -> Unit
                }
            })
            .animateContentSize(spring(dampingRatio = 0.8f, stiffness = 420f, visibilityThreshold = IntSize.VisibilityThreshold)),
    ) {
    AnimatedContent(
        targetState = key,
        transitionSpec = { fadeIn(tween(180, delayMillis = 70)) togetherWith fadeOut(tween(80)) using null },
        contentAlignment = Alignment.TopCenter,
        label = "island",
    ) { target ->
        when {
            // The mascot itself is drawn over the pill (RestingMascot), so it can push out of it.
            target == IslandMode.Idle.name && mascotAtRest -> Box(Modifier.size(sizes.idleMascotWidth, sizes.pillHeight))
            target == IslandMode.Idle.name || target == IslandMode.Hidden.name -> Box(Modifier.size(sizes.idleWidth, sizes.pillHeight))
            target == IslandMode.Expanded.name -> ExpandedIsland(controller, sizes)
            target.startsWith("compact:") -> {
                val item = shown.firstOrNull { "compact:" + it.key == target }
                if (item != null) CompactIsland(item, sizes, controller.mascot) else Box(Modifier.size(sizes.compactWidth, sizes.pillHeight))
            }
            target.startsWith("peek:") -> {
                val current = peek?.takeIf { "peek:" + it.id == target }
                if (current != null) PeekIsland(current, sizes, controller.mascot) else Box(Modifier.size(sizes.idleWidth, sizes.pillHeight))
            }
        }
    }
    }
}

/**
 * Tap, long press and vertical drags on the island. Taps on buttons inside it stay theirs; a drag works
 * anywhere, also over buttons, and a sideways swipe is left to the tray.
 */
private fun Modifier.islandGestures(
    controller: IslandController,
    currentMode: () -> IslandMode,
    onTap: (IslandMode) -> Unit,
    onLongPress: (IslandMode) -> Unit,
): Modifier = pointerInput(Unit) {
    val slop = viewConfiguration.touchSlop
    val longPress = viewConfiguration.longPressTimeoutMillis
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        // What the island showed when the finger came down decides what the gesture means.
        val mode = currentMode()
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        if (mode == IslandMode.Peek) controller.hub.holdPeek()
        var dragging = false
        var ignored = false
        var longPressed = false
        var total = Offset.Zero
        var last = down.uptimeMillis
        var ended = false
        // However the gesture ends (the finger lifted, the pointer gone, the island changed under it), a
        // drag that began also ends: one left open would keep the window large and swallow every touch.
        try {
        while (true) {
            val waiting = !dragging && !longPressed && !ignored
            val event = if (waiting) {
                withTimeoutOrNull((longPress - (last - down.uptimeMillis)).coerceAtLeast(1L)) { awaitPointerEvent(PointerEventPass.Main) }
            } else {
                awaitPointerEvent(PointerEventPass.Main)
            }
            if (event == null) {
                longPressed = true
                if (mode != IslandMode.Expanded) onLongPress(mode)
                continue
            }
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            last = change.uptimeMillis
            if (!change.pressed) {
                when {
                    dragging -> {
                        ended = true
                        controller.endDrag(tracker.calculateVelocity().y, mode)
                    }
                    !longPressed && !ignored && !change.isConsumed -> onTap(mode)
                    mode == IslandMode.Peek -> controller.hub.releasePeek()
                }
                break
            }
            tracker.addPosition(change.uptimeMillis, change.position)
            val delta = change.position - change.previousPosition
            total += delta
            if (!dragging && !ignored && !longPressed) {
                // A list inside the opened island scrolls with it: that drag is the list's, not the island's.
                if (change.isConsumed) {
                    ignored = true
                } else if (abs(total.x) > slop && abs(total.x) > abs(total.y)) {
                    ignored = true
                } else if (abs(total.y) > slop) {
                    dragging = true
                    controller.beginDrag(downwards = total.y > 0, mode = mode)
                }
            }
            if (dragging) {
                controller.dragBy(delta.y)
                change.consume()
            }
        }
        } finally {
            if (dragging && !ended) controller.endDrag(0f, mode)
        }
    }
}

private fun openPeek(controller: IslandController, peek: Peek) {
    if (peek.kind == PeekKind.Reminder) {
        controller.hub.dismissPeek()
        controller.actions.openReminders()
    } else if (peek.kind == PeekKind.Notification) {
        controller.actions.send(peek.contentIntent)
        if (peek.autoCancel) peek.notificationKey?.let(controller.hub::cancelNotification)
        controller.hub.dismissPeek()
    } else {
        controller.expand()
    }
}

private fun openShown(controller: IslandController, shown: Shown) {
    when (shown) {
        is Shown.Live -> controller.actions.send(shown.item.contentIntent, shown.item.packageName)
        is Shown.Media -> controller.actions.send(shown.info.sessionActivity, shown.info.packageName)
        is Shown.Event -> controller.actions.startIntent(calendarIntent(shown.event.begin))
        Shown.Torch -> controller.actions.toggleTorch()
        Shown.Awake -> controller.hub.keepAwake.value = false
        is Shown.Reminder -> controller.actions.openReminders()
    }
}

private fun calendarIntent(time: Long): Intent = Intent(Intent.ACTION_VIEW)
    .setData(ContentUris.withAppendedId(CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build(), time))

// region Compact

@Composable
private fun CompactIsland(shown: Shown, sizes: IslandSizes, mascot: Boolean) {
    // With music the mascot bobs beside the camera and pastel waves run on the other side.
    val music = mascot && shown is Shown.Media
    SplitRow(sizes, Modifier.width(sizes.compactWidth).height(sizes.pillHeight), startPadding = 6.dp, endPadding = TrailingPadding, left = {
        if (mascot && shown is Shown.Reminder) {
            // A reminder that is due: the mascot turns yellow and waves.
            MascotInPill(sizes.pillHeight, MascotMood.Alert)
        } else if (music) {
            MascotInPill(sizes.pillHeight, if ((shown as Shown.Media).info.playing) MascotMood.Music else MascotMood.Idle)
        } else {
            Leading(shown, size = (sizes.pillHeight - 8.dp).coerceAtMost(22.dp))
        }
    }, right = {
        if (music && (shown as Shown.Media).info.playing) Equalizer(MascotWaveColors) else Trailing(shown)
    })
}

/**
 * The mascot in the pill, in its tight crop and a little larger than the pill, flush with its lower edge:
 * the pill cuts the feet, the dome and the upper W arches show.
 */
@Composable
internal fun MascotInPill(
    height: Dp,
    mood: MascotMood,
    bounce: Any? = null,
    level: Float? = null,
    reach: Float = 0f,
    lean: Float = 0f,
) {
    Box(Modifier.size(width = height * 1.15f, height = height), contentAlignment = Alignment.TopCenter) {
        Mascot(
            mood,
            Modifier.requiredSize(width = height * 1.15f, height = height * 1.2f).offset(y = height * 0.12f),
            bounce = bounce,
            level = level,
            reach = reach,
            lean = lean,
        )
    }
}

/** Left and right of the camera, with the camera itself left free. */
@Composable
private fun SplitRow(
    sizes: IslandSizes,
    modifier: Modifier,
    startPadding: Dp = 8.dp,
    endPadding: Dp = 11.dp,
    left: @Composable () -> Unit,
    right: @Composable () -> Unit,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).fillMaxHeight().padding(start = startPadding), contentAlignment = Alignment.CenterStart) { left() }
        Spacer(Modifier.width(sizes.holeGap))
        Box(Modifier.weight(1f).fillMaxHeight().padding(end = endPadding), contentAlignment = Alignment.CenterEnd) { right() }
    }
}

@Composable
private fun Leading(shown: Shown, size: Dp) {
    when (shown) {
        is Shown.Media -> Artwork(shown.info.art, shown.info.packageName, size, corner = 6.dp)
        is Shown.Live -> GlyphOf(shown.item, size)
        is Shown.Event -> Glyph(R.drawable.ic_event, Color(shown.event.color).takeIf { shown.event.color != 0 } ?: Orange, size)
        Shown.Torch -> Glyph(R.drawable.ic_flashlight_filled, Yellow, size)
        Shown.Awake -> Glyph(R.drawable.ic_coffee, Orange, size)
        is Shown.Reminder -> Glyph(R.drawable.ic_bell, Yellow, size)
    }
}

@Composable
private fun Trailing(shown: Shown) {
    when (shown) {
        is Shown.Media -> if (shown.info.playing) {
            Equalizer(accentOf(shown.info))
        } else {
            Glyph(R.drawable.ic_pause, Secondary, 16.dp)
        }
        is Shown.Live -> LiveTrailing(shown.item)
        is Shown.Event -> IslandText(shortUntil(shown.event.begin), colorOf(shown.event), 12.sp, weight = FontWeight.SemiBold)
        Shown.Torch -> IslandText(stringResource(R.string.island_on), Yellow, 12.sp, weight = FontWeight.SemiBold)
        Shown.Awake -> IslandText(stringResource(R.string.island_awake_short), Orange, 12.sp, weight = FontWeight.SemiBold)
        is Shown.Reminder -> IslandText(shortUntil(shown.todo.dueAtMillis ?: 0L), Yellow, 12.sp, weight = FontWeight.SemiBold)
    }
}

@Composable
private fun LiveTrailing(item: LiveItem) {
    val accent = accentOf(item)
    when {
        item.chronometer != null && item.running -> IslandText(chronometerText(item), accent, 12.sp, weight = FontWeight.SemiBold, tabular = true)
        item.progress != null -> ProgressRing(item.progress, accent, 18.dp)
        item.indeterminate -> ProgressRing(null, accent, 18.dp)
        else -> IslandText(item.shortText ?: item.text.ifBlank { item.title }, accent, 12.sp, weight = FontWeight.SemiBold)
    }
}

/** Room right of the text on the compact island, to its round end. */
private val TrailingPadding = 8.dp

/** Widest the compact island gets on each side for its text; beyond that the status bar's icons are covered. */
private val MaxTextSide = 76.dp

private val TrailingStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")

/**
 * The longest text the compact island shows right of the camera for [shown], to make it wide enough;
 * null where it shows a glyph or bars. A running clock reserves room for its next digit: this is measured
 * every 15 seconds, the clock ticks every second.
 */
private fun trailingSample(shown: Shown?, now: Long, german: Boolean, context: android.content.Context): String? = when (shown) {
    is Shown.Live -> {
        val item = shown.item
        val base = item.chronometer
        when {
            base != null && item.running -> if ((if (item.countDown) base - now else now - base) >= 50 * 60_000L) "0:00:00" else "00:00"
            item.progress != null || item.indeterminate -> null
            else -> item.shortText ?: item.text.ifBlank { item.title }
        }
    }
    is Shown.Event -> Durations.until(shown.event.begin - now, german = german)
    is Shown.Reminder -> Durations.until((shown.todo.dueAtMillis ?: 0L) - now, german = german)
    Shown.Torch -> context.getString(R.string.island_on)
    Shown.Awake -> context.getString(R.string.island_awake_short)
    is Shown.Media, null -> null
}

@Composable
private fun chronometerText(item: LiveItem): String {
    val base = item.chronometer ?: return ""
    val now by produceState(System.currentTimeMillis(), base) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1_000 - value % 1_000)
        }
    }
    return Durations.clock(if (item.countDown) base - now else now - base)
}

@Composable
private fun shortUntil(begin: Long): String {
    val german = LocalConfiguration.current.locales[0].language == "de"
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(15_000)
            value = System.currentTimeMillis()
        }
    }
    return Durations.until(begin - now, german = german)
}

@Composable
private fun Bubble(shown: Shown, sizes: IslandSizes, modifier: Modifier, onTap: () -> Unit) {
    Box(
        modifier
            .size(sizes.bubble)
            .clip(CircleShape)
            .background(Surface)
            .pointerInput(Unit) { detectTapGestures { onTap() } },
        contentAlignment = Alignment.Center,
    ) {
        Leading(shown, (sizes.bubble - 10.dp).coerceAtMost(18.dp))
    }
}

/** Four bars that move to the music, in the colour of the artwork. */
@Composable
private fun Equalizer(color: Color) = Equalizer(List(4) { color })

/** Four bars that move to the music, each in its own colour. */
@Composable
private fun Equalizer(colors: List<Color>) {
    val transition = rememberInfiniteTransition(label = "equalizer")
    val bars = listOf(420, 300, 520, 360).map { duration ->
        transition.animateFloat(0.25f, 1f, infiniteRepeatable(tween(duration), RepeatMode.Reverse), label = "bar")
    }
    Canvas(Modifier.size(width = 18.dp, height = 14.dp)) {
        val width = size.width / 7f
        bars.forEachIndexed { index, bar ->
            val h = size.height * bar.value
            drawLine(
                color = colors[index % colors.size],
                start = Offset(width * (index * 2 + 0.5f), size.height / 2 + h / 2),
                end = Offset(width * (index * 2 + 0.5f), size.height / 2 - h / 2),
                strokeWidth = width,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun ProgressRing(progress: Float?, color: Color, size: Dp) {
    val spin = if (progress == null) {
        val transition = rememberInfiniteTransition(label = "spin")
        transition.animateFloat(0f, 360f, infiniteRepeatable(tween(1_000)), label = "spinAngle").value
    } else {
        0f
    }
    Canvas(Modifier.size(size)) {
        val stroke = 2.6.dp.toPx()
        val inset = stroke / 2
        val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
        drawArc(color.copy(alpha = 0.25f), 0f, 360f, false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke))
        val sweep = if (progress == null) 90f else 360f * progress
        drawArc(color, -90f + spin, sweep, false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
    }
}

// endregion

// region Peek

@Composable
private fun PeekIsland(peek: Peek, sizes: IslandSizes, mascot: Boolean) {
    if (peek.style() == PeekStyle.Notification) {
        // The mascot throws the notification in: it braces itself beside the camera, and a moment later the
        // card flies from its side down into place, turning straight as it lands.
        val thrown = remember(peek.id) { Animatable(if (mascot) 0f else 1f) }
        LaunchedEffect(peek.id) {
            if (mascot) {
                delay(THROW_DELAY_MS)
                thrown.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 190f))
            }
        }
        Column(Modifier.width(sizes.peekWidth).padding(bottom = 16.dp)) {
            // The row around the camera: the mascot on the left (where it sits at rest), the app on the right.
            // The row's ends lie in the island's round corners: they keep well clear of the curve.
            SplitRow(sizes, Modifier.fillMaxWidth().height(sizes.pillHeight + 4.dp).padding(top = 4.dp), startPadding = 26.dp, endPadding = 34.dp, left = {
                if (mascot) {
                    // It throws a message in; a reminder it announces, yellow and waving.
                    MascotInPill(sizes.pillHeight + 4.dp, if (peek.kind == PeekKind.Reminder) MascotMood.Alert else MascotMood.Throw, bounce = peek.id)
                } else {
                    PeekSource(peek)
                }
            }, right = {
                if (mascot && peek.source.isNotBlank()) {
                    PeekSource(peek, alignEnd = true)
                } else {
                    IslandText(stringResource(R.string.island_now), Secondary, 12.sp)
                }
            })
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 22.dp, top = 6.dp)
                    .graphicsLayer {
                        val t = thrown.value
                        val left = 1f - t
                        // From the mascot's corner, small and tilted, to its place.
                        translationX = -left * 72.dp.toPx()
                        translationY = -left * 38.dp.toPx()
                        rotationZ = -left * 12f
                        scaleX = 0.72f + 0.28f * t
                        scaleY = 0.72f + 0.28f * t
                        alpha = (t * 1.6f).coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(0f, 0f)
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PeekAvatar(peek, 42.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    IslandText(peek.title, Color.White, 15.sp, weight = FontWeight.SemiBold)
                    if (peek.text.isNotBlank()) {
                        Text(
                            peek.text,
                            color = Color.White.copy(alpha = 0.82f),
                            style = TextStyle(fontSize = 14.sp, lineHeight = 18.sp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    } else {
        val tint = Color(peek.tint)
        val mood = if (mascot) systemMoodOf(peek.kind) else null
        SplitRow(sizes, Modifier.width(sizes.systemPeekWidth).height(sizes.pillHeight), startPadding = if (mood != null) 10.dp else 14.dp, endPadding = 16.dp, left = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (mood != null) {
                    MascotInPill(sizes.pillHeight, mood, bounce = peek.id, level = peek.level?.takeIf { it >= 0 }?.div(100f))
                } else {
                    Glyph(peek.iconRes, tint, 18.dp)
                }
                Spacer(Modifier.width(6.dp))
                IslandText(peek.title, Color.White, 13.sp, weight = FontWeight.SemiBold)
            }
        }, right = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (peek.text.isNotBlank()) IslandText(peek.text, tint, 13.sp, weight = FontWeight.SemiBold)
                if (peek.level != null && peek.level >= 0) {
                    Spacer(Modifier.width(6.dp))
                    ProgressRing(peek.level / 100f, tint, 16.dp)
                }
            }
        })
    }
}

/** The mascot for a short message of the phone itself; null where the message's own icon says more. */
private fun systemMoodOf(kind: PeekKind): MascotMood? = when (kind) {
    PeekKind.Charging -> MascotMood.Charging
    PeekKind.BatteryLow -> MascotMood.Low
    PeekKind.Device -> MascotMood.Music
    PeekKind.Done -> MascotMood.Happy
    else -> null
}

/** What the mascot shows at rest: charging, a low battery, do not disturb, or nothing in particular. */
private fun restMoodOf(battery: BatteryInfo, quiet: Boolean): MascotMood = when {
    battery.charging -> MascotMood.Charging
    battery.level in 0..LOW_BATTERY -> MascotMood.Low
    quiet -> MascotMood.Sleepy
    else -> MascotMood.Idle
}

private const val LOW_BATTERY = 15

/** Which way the mascot tries to get out of the island. */
internal enum class Breakout { Down, Side }

/**
 * The mascot in the island at rest, drawn over the pill so it can push out of it: now and then it
 * presses down through the island's floor, which bulges like rubber under it, or climbs out of its round
 * end, stretching it, and snaps back. It only ever shows inside the black, the island's or the bulge's.
 */
@Composable
private fun RestingMascot(sizes: IslandSizes, mood: MascotMood, level: Float?, background: Boolean) {
    val escape = remember { Animatable(0f) }
    var way by remember { mutableStateOf(Breakout.Down) }
    BreakoutPreview.current?.let { (previewWay, previewT) ->
        LaunchedEffect(previewWay, previewT) {
            way = previewWay
            escape.snapTo(previewT)
        }
    }
    val breakoutPreview = BreakoutPreview.current
    LaunchedEffect(mood) {
        if (breakoutPreview != null) return@LaunchedEffect
        escape.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 300f))
        // Only when nothing in particular goes on: tired, charging or asleep it stays put.
        if (mood != MascotMood.Idle || breakoutPreview != null) return@LaunchedEffect
        delay(kotlin.random.Random.nextLong(6_000, 14_000))
        while (true) {
            way = if (kotlin.random.Random.nextBoolean()) Breakout.Down else Breakout.Side
            escape.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 110f))
            delay(kotlin.random.Random.nextLong(900, 1_700))
            escape.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = 240f))
            delay(kotlin.random.Random.nextLong(45_000, 90_000))
        }
    }
    val height = sizes.pillHeight
    val mascotWidth = height * 1.15f
    val inset = 4.dp
    val t = escape.value.coerceIn(0f, 1.3f)
    Box(
        Modifier
            .size(sizes.idleMascotWidth, height)
            .drawWithContent {
                val shape = breakoutShape(
                    size,
                    escape.value.coerceIn(0f, 1.3f),
                    way,
                    centre = (inset + mascotWidth / 2).toPx(),
                    width = mascotWidth.toPx(),
                    down = (height * 0.55f).toPx(),
                    side = BreakoutSide.toPx(),
                )
                if (background) drawPath(shape, Surface)
                clipPath(shape) { this@drawWithContent.drawContent() }
            },
    ) {
        Box(
            Modifier
                .width(sizes.mascotSlot)
                .fillMaxHeight()
                .padding(start = inset)
                .graphicsLayer {
                    val e = escape.value
                    translationY = if (way == Breakout.Down) e * (height * 0.45f).toPx() else 0f
                    translationX = if (way == Breakout.Side) -e * 10.dp.toPx() else 0f
                    rotationZ = if (way == Breakout.Side) -e * 8f else 0f
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            MascotInPill(
                height,
                mood,
                level = level,
                reach = if (way == Breakout.Down) t.coerceAtMost(1f) else 0f,
                lean = if (way == Breakout.Side) t.coerceAtMost(1f) else 0f,
            )
        }
    }
}

/** How far the mascot climbs out of the island's round end: inside the window's margin. */
private val BreakoutSide = 11.dp

/** Holds the breakout at a given way and progress, for pictures of it in tests. */
internal val BreakoutPreview = androidx.compose.runtime.staticCompositionLocalOf<Pair<Breakout, Float>?> { null }

/** The pill, and the bulge the mascot pushes out of it ([t] from 0, at rest, to 1, out). */
internal fun breakoutShape(size: Size, t: Float, way: Breakout, centre: Float, width: Float, down: Float, side: Float): Path {
    val w = size.width
    val h = size.height
    if (t <= 0.001f) return Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius(h / 2))) }
    return when (way) {
        Breakout.Down -> {
            val d = down * t
            val from = (centre - width * 0.78f).coerceAtLeast(h * 0.35f)
            val to = centre + width * 0.78f
            val drip = Path().apply {
                moveTo(from, h * 0.5f)
                cubicTo(centre - width * 0.6f, h * 0.98f, centre - width * 0.62f, h + d, centre, h + d)
                cubicTo(centre + width * 0.62f, h + d, centre + width * 0.6f, h * 0.98f, to, h * 0.5f)
                close()
            }
            val pill = Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius(h / 2))) }
            Path.combine(PathOperation.Union, pill, drip)
        }
        Breakout.Side -> {
            // The round end stretches out after it and swells a little, like rubber.
            val l = side * t
            val swell = h * 0.06f * t
            Path().apply { addRoundRect(RoundRect(-l, -swell, w, h + swell, CornerRadius(h / 2 + swell))) }
        }
    }
}

/** Delay between the mascot's jump and the card leaving its hands. */
private const val THROW_DELAY_MS = 140L

/** The sender's picture, or the app's icon, or a bell for a reminder, round. */
@Composable
private fun PeekAvatar(peek: Peek, size: Dp) {
    val image = rememberImage(peek.image)
    if (image != null) {
        Image(image, null, Modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
    } else {
        val tint = if (peek.tint != 0) Color(peek.tint) else Color.White
        Box(Modifier.size(size).clip(CircleShape).background(tint.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Glyph(if (peek.iconRes != 0) peek.iconRes else R.drawable.ic_bell, tint, size * 0.5f)
        }
    }
}

/** The app it comes from: its icon and name, small, with "now". */
@Composable
private fun PeekSource(peek: Peek, alignEnd: Boolean = false) {
    val icon = rememberImage(peek.sourceIcon)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start) {
        if (icon != null) {
            Image(icon, null, Modifier.size(16.dp).clip(CircleShape))
            Spacer(Modifier.width(6.dp))
        }
        IslandText(
            listOf(peek.source, stringResource(R.string.island_now)).filter { it.isNotBlank() }.joinToString(", "),
            Secondary, 12.sp,
        )
    }
}

// endregion

// region Expanded

@Composable
private fun ExpandedIsland(controller: IslandController, sizes: IslandSizes) {
    val hub = controller.hub
    val media by hub.media.current.collectAsState()
    val live by hub.liveItems.collectAsState()
    val event by hub.nextEvent.collectAsState()
    val shelf by hub.shelf.collectAsState()
    val locked by hub.locked.collectAsState()
    // While open it asks again now and then: unlocked with the island open, it shows everything at once.
    LaunchedEffect(Unit) {
        while (true) {
            hub.refreshLocked()
            delay(1_000)
        }
    }
    // Gemini Nano looks through new messages for reminders while the island is open. Android may only let it
    // run for an app in front; when it does not, it tries again with the reminders screen.
    val app = LocalContext.current.launcherApp
    DisposableEffect(Unit) {
        val job = app.appScope.launch {
            val prefs = app.settings.prefs.first()
            if (prefs.aiAnswers && prefs.todoSuggestions && !app.crashGuard.safeMode) app.todoSuggester.resume(startDelayMs = 600)
        }
        onDispose {
            job.cancel()
            app.todoSuggester.pause()
        }
    }
    // Black of its own as well: whatever the surface around it does, the opened island is never see-through.
    Column(Modifier.width(sizes.expandedWidth).background(Surface).padding(bottom = 14.dp)) {
        // The row around the camera: the mascot, glad the island was opened; else empty.
        if (controller.mascot) {
            // Twice the size it has at rest: the opened island is its stage.
            SplitRow(sizes, Modifier.fillMaxWidth().height(sizes.pillHeight * 2 + 4.dp), startPadding = 14.dp, left = {
                val battery by hub.battery.collectAsState()
                val quiet by hub.doNotDisturb.collectAsState()
                // Glad the island was opened, in the colours of what is going on.
                val mood = when {
                    live.any { it.kind == LiveKind.Call } -> MascotMood.Calling
                    else -> restMoodOf(battery, quiet).takeIf { it != MascotMood.Idle } ?: MascotMood.Happy
                }
                MascotInPill(sizes.pillHeight * 2, mood, bounce = Unit, level = battery.level.takeIf { it >= 0 }?.div(100f))
            }, right = {})
        } else {
            Spacer(Modifier.height(sizes.pillHeight * 2 + 4.dp))
        }
        // Three pages side by side, a swipe between them: the reminders on the left, what goes on now and
        // the search in the middle (where it opens), the shortcuts on the right.
        val panes = rememberPagerState(initialPage = IslandPane.Now.ordinal) { IslandPane.entries.size }
        val scope = rememberCoroutineScope()
        // As tall as the page in the middle shows, and in between two while swiping: no black space below.
        val heights = remember { mutableStateMapOf<Int, Int>() }
        val height = run {
            val page = panes.currentPage
            val from = heights[page] ?: return@run null
            val offset = panes.currentPageOffsetFraction
            val to = heights[if (offset >= 0f) page + 1 else page - 1] ?: from
            from + (to - from) * abs(offset)
        }
        val density = LocalDensity.current
        HorizontalPager(
            state = panes,
            modifier = Modifier.fillMaxWidth().then(
                if (height != null) Modifier.height(with(density) { height.toDp() }) else Modifier.heightIn(max = sizes.paneHeight),
            ),
            beyondViewportPageCount = 1,
            pageSpacing = 12.dp,
            contentPadding = PaddingValues(horizontal = 12.dp),
            verticalAlignment = Alignment.Top,
        ) { page ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(Alignment.Top, unbounded = true)
                    .onSizeChanged { heights[page] = it.height }
                    .graphicsLayer {
                    val away = abs((panes.currentPage - page) + panes.currentPageOffsetFraction).coerceIn(0f, 1f)
                    alpha = 1f - 0.5f * away
                    val scale = 1f - 0.04f * away
                    scaleX = scale
                    scaleY = scale
                },
            ) {
                val pane = Modifier.fillMaxWidth().heightIn(max = sizes.paneHeight)
                when (IslandPane.entries[page]) {
                    IslandPane.Reminders -> RemindersPane(controller, locked, pane)
                    IslandPane.Now -> NowPane(controller, locked, live, event, media, shelf, pane)
                    IslandPane.Shortcuts -> ShortcutsPane(controller, locked, pane)
                }
            }
        }
        // The pages' names below, the current one lit; a tap goes there.
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.Center) {
            IslandPane.entries.forEach { pane ->
                val active = panes.currentPage == pane.ordinal
                val background by animateColorAsState(if (active) TileHigh else Color.Transparent, label = "tab")
                Text(
                    stringResource(pane.label),
                    color = if (active) Color.White else Secondary,
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .clip(CircleShape)
                        .background(background)
                        .combinedClickable(onClick = { scope.launch { panes.animateScrollToPage(pane.ordinal) } })
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** The opened island's pages, from left to right. */
private enum class IslandPane(val label: Int) {
    Reminders(R.string.island_pane_reminders),
    Now(R.string.island_pane_now),
    Shortcuts(R.string.island_pane_shortcuts),
}

/**
 * What goes on now, one below the other: running activities, the next event, the music, the tray; when
 * nothing goes on, the time and the date. The search at the bottom.
 */
@Composable
private fun NowPane(
    controller: IslandController,
    locked: Boolean,
    live: List<LiveItem>,
    event: SoonEvent?,
    media: MediaInfo?,
    shelf: List<ShelfItem>,
    modifier: Modifier,
) {
    Column(modifier) {
        Column(
            Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            live.take(MAX_LIVE_ROWS).forEach { LiveRow(controller, it) }
            event?.let { e -> EventRow(e) { controller.collapse(); controller.actions.startIntent(calendarIntent(e.begin)) } }
            media?.let { MediaCard(controller, it) }
            if (!locked && shelf.isNotEmpty()) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Tile).padding(12.dp)) { ShelfRow(controller, shelf) }
            }
            // Without music there is room left: the time and the day below what runs, or alone.
            if (media == null) Glance(compact = live.isNotEmpty() || event != null || (!locked && shelf.isNotEmpty()))
        }
        if (!locked) {
            Spacer(Modifier.height(10.dp))
            SearchBar(controller)
        }
    }
}

/** Nothing goes on: the time and the day, large and calm, and where to find the rest. */
@Composable
private fun Glance(compact: Boolean) {
    val context = LocalContext.current
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(1_000 - System.currentTimeMillis() % 1_000)
            value = System.currentTimeMillis()
        }
    }
    val time = remember(now / 60_000) { android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(now)) }
    val day = remember(now / 3_600_000) {
        android.text.format.DateUtils.formatDateTime(
            context, now,
            android.text.format.DateUtils.FORMAT_SHOW_WEEKDAY or android.text.format.DateUtils.FORMAT_SHOW_DATE or android.text.format.DateUtils.FORMAT_NO_YEAR,
        )
    }
    Column(Modifier.fillMaxWidth().padding(top = if (compact) 18.dp else 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(time, color = IslandColors.Paper, fontSize = if (compact) 40.sp else 56.sp, fontWeight = FontWeight.Light, style = TextStyle(fontFamily = IslandDisplay, fontFeatureSettings = "tnum"))
        Text(day, color = Secondary, fontSize = 16.sp)
        if (!compact) {
            Spacer(Modifier.height(18.dp))
            IslandText(stringResource(R.string.island_nothing_now), Secondary.copy(alpha = 0.8f), 13.sp)
        }
    }
}

/** The camera in its modes, then the island's shortcuts, larger than in a row. */
@Composable
private fun ShortcutsPane(controller: IslandController, locked: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    // A little room on top: the large mascot above reaches down onto the page.
    Column(modifier.verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        IslandText(stringResource(R.string.island_section_camera), Secondary, 13.sp, weight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CameraMode.entries.filter { !locked || it.onLockScreen }.forEach { mode ->
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Tile)
                        .combinedClickable(onClick = {
                            controller.collapse()
                            if (mode == CameraMode.Text) controller.actions.readScreen() else controller.actions.startIntent(mode.intent(context, locked))
                        })
                        .padding(vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Glyph(mode.icon, Color.White, 24.dp)
                    Spacer(Modifier.height(6.dp))
                    IslandText(stringResource(mode.label), Color.White, 12.sp)
                }
            }
        }
        IslandText(stringResource(R.string.island_section_toggles), Secondary, 13.sp, weight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp, top = 4.dp))
        // The camera and the screen's text are in the row above already.
        Toggles(controller, locked, perRow = 4, leaveOut = setOf(QuickToggle.Camera, QuickToggle.ScreenText))
    }
}

/** The camera, straight in a mode. */
private enum class CameraMode(val icon: Int, val label: Int, val onLockScreen: Boolean) {
    Photo(R.drawable.ic_camera, R.string.camera_photo, true),
    Video(R.drawable.ic_videocam, R.string.camera_video, false),
    Selfie(R.drawable.ic_selfie, R.string.camera_selfie, true),
    Text(R.drawable.ic_text_scan, R.string.camera_text, false);

    fun intent(context: android.content.Context, locked: Boolean): Intent = when (this) {
        Video -> Intent(android.provider.MediaStore.INTENT_ACTION_VIDEO_CAMERA)
        else -> Intent(
            if (locked) android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE else android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA,
        ).apply {
            if (this@CameraMode == Selfie) {
                // Understood by Google's camera and most others: start with the front camera.
                putExtra("android.intent.extras.CAMERA_FACING", 1)
                putExtra("android.intent.extras.LENS_FACING_FRONT", 1)
                putExtra("android.intent.extra.USE_FRONT_CAMERA", true)
            }
        }
    }
}

private const val MAX_LIVE_ROWS = 4


/**
 * The reminders, filling the opened island's left page: overdue and today's first, then the next ones,
 * all of them to scroll through; a tap on the circle ticks one off, "+" adds one, "All" opens them out
 * of the island. Above them what Gemini Nano drafted from messages, to take or to dismiss right here.
 */
@Composable
private fun RemindersPane(controller: IslandController, locked: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val app = context.launcherApp
    val repository = app.organizer
    // Opened: the latest reminders, also those changed in the other app.
    LaunchedEffect(Unit) { repository.syncWithPeer() }
    val state by repository.organizer.collectAsState()
    val scanning by app.todoSuggester.working.collectAsState()
    val nano by app.nano.availability.collectAsState()
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30_000)
            value = System.currentTimeMillis()
        }
    }
    val todos = state?.todos.orEmpty()
    val endOfToday = remember(now) { java.time.LocalDate.now().plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val open = remember(todos) {
        todos.filter { !it.done }.sortedWith(compareBy<Todo>({ it.dueAtMillis == null }, { it.dueAtMillis ?: Long.MAX_VALUE }, { it.order }))
    }
    val dueCount = open.count { (it.dueAtMillis ?: Long.MAX_VALUE) < endOfToday }
    Column(modifier.clip(RoundedCornerShape(24.dp)).background(Tile).padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Glyph(R.drawable.ic_bell, Yellow, 18.dp)
            Spacer(Modifier.width(8.dp))
            IslandText(stringResource(R.string.reminders_label), Color.White, 17.sp, weight = FontWeight.SemiBold)
            if (dueCount > 0) {
                Spacer(Modifier.width(8.dp))
                IslandText(dueCount.toString(), Yellow, 14.sp, weight = FontWeight.SemiBold)
            }
            Spacer(Modifier.weight(1f))
            if (!locked) {
                RoundButton(R.drawable.ic_add, stringResource(R.string.reminder_add), 38.dp, Color.Transparent, Yellow) {
                    controller.collapse()
                    controller.actions.quickNote()
                }
                Text(
                    stringResource(R.string.reminders_all),
                    color = Yellow,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .combinedClickable(onClick = {
                            controller.collapse()
                            controller.actions.openReminders()
                        })
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }
        // Locked: how many, but neither what they say nor a way to change them.
        if (locked) {
            Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                IslandText(stringResource(R.string.reminders_locked, open.size), Secondary, 14.sp)
            }
            return@Column
        }
        Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()).padding(end = 6.dp)) {
            // What Gemini Nano drafted from messages: taken into the first list with "+", or dismissed.
            val suggestions = state?.suggestions.orEmpty()
            if (suggestions.isNotEmpty() || scanning) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp).clip(RoundedCornerShape(16.dp))
                        .background(MascotArt.LeftArm.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Glyph(R.drawable.ic_sparkle, MascotArt.LeftArm, 15.dp)
                        Spacer(Modifier.width(6.dp))
                        IslandText(
                            if (scanning && suggestions.isEmpty()) stringResource(R.string.isr_scanning) else stringResource(R.string.isr_suggestions),
                            MascotArt.LeftArm, 13.sp, weight = FontWeight.SemiBold,
                        )
                    }
                    suggestions.take(MAX_SUGGESTIONS).forEach { suggestion ->
                        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                IslandText(suggestion.title, Color.White, 14.sp)
                                val source = listOf(suggestion.sender, suggestion.app).filter { it.isNotBlank() }.joinToString(", ")
                                val due = suggestion.dueAtMillis?.let { dueLabel(context, it, suggestion.hasTime) }
                                val detail = listOfNotNull(due, source.takeIf { it.isNotBlank() }).joinToString(", ")
                                if (detail.isNotBlank()) IslandText(detail, Secondary, 11.sp)
                            }
                            RoundButton(R.drawable.ic_close, stringResource(R.string.isr_delete), 32.dp, Color.Transparent, Secondary) {
                                repository.dismissSuggestion(suggestion.id)
                            }
                            RoundButton(R.drawable.ic_add, stringResource(R.string.reminder_add), 32.dp, MascotArt.LeftArm.copy(alpha = 0.25f), MascotArt.LeftArm) {
                                state?.lists?.minByOrNull { it.order }?.let { repository.acceptSuggestion(suggestion.id, it.id) }
                            }
                        }
                    }
                    if (suggestions.size > MAX_SUGGESTIONS) {
                        IslandText(stringResource(R.string.reminders_more, suggestions.size - MAX_SUGGESTIONS), Secondary, 12.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            } else if (nano == io.github.davydgky.launcher.ai.NanoAnswers.Availability.Unsupported) {
                IslandText(stringResource(R.string.isr_nano_unavailable), Secondary, 11.sp, modifier = Modifier.padding(top = 2.dp, bottom = 4.dp))
            }
            if (open.isEmpty()) {
                IslandText(stringResource(R.string.reminders_none), Secondary, 14.sp, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
            }
            open.forEach { todo ->
                ReminderRow(todo, now, onToggle = { repository.toggleDone(todo.id) }) {
                    controller.collapse()
                    controller.actions.openReminders()
                }
            }
        }
    }
}

private const val MAX_SUGGESTIONS = 3

@Composable
private fun ReminderRow(todo: Todo, now: Long, onToggle: () -> Unit, onOpen: () -> Unit) {
    val context = LocalContext.current
    val due = todo.dueAtMillis
    val overdue = due != null && (if (todo.hasTime) due < now else due < java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())
    val label = remember(due, todo.hasTime) { due?.let { dueLabel(context, it, todo.hasTime) } }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).combinedClickable(onClick = onOpen).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The circle ticks it off, as in Apple Reminders and on the organizer page.
        Box(
            Modifier.size(28.dp).clip(CircleShape).combinedClickable(onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(18.dp)) {
                drawCircle(if (overdue) Attention else Secondary, style = Stroke(1.6.dp.toPx()))
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(todo.title, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (label != null) {
            Spacer(Modifier.width(8.dp))
            IslandText(label, if (overdue) Attention else Secondary, 12.sp, modifier = Modifier.padding(end = 8.dp))
        }
    }
}

/** "14:30", "Morgen 9:00", "Fr., 12:00", "28. Nov.": short enough for one line beside the title. */
internal fun dueLabel(context: android.content.Context, due: Long, hasTime: Boolean): String {
    val zone = java.time.ZoneId.systemDefault()
    val date = java.time.Instant.ofEpochMilli(due).atZone(zone).toLocalDate()
    val today = java.time.LocalDate.now(zone)
    val time = if (hasTime) android.text.format.DateFormat.getTimeFormat(context).format(due) else ""
    val day = when (date) {
        today -> if (hasTime) "" else context.getString(R.string.reminder_today)
        today.plusDays(1) -> context.getString(R.string.reminder_tomorrow)
        else -> android.text.format.DateUtils.formatDateTime(
            context, due,
            if (date.isBefore(today.plusDays(7)) && date.isAfter(today)) android.text.format.DateUtils.FORMAT_SHOW_WEEKDAY or android.text.format.DateUtils.FORMAT_ABBREV_WEEKDAY
            else android.text.format.DateUtils.FORMAT_SHOW_DATE or android.text.format.DateUtils.FORMAT_ABBREV_MONTH or android.text.format.DateUtils.FORMAT_NO_YEAR,
        )
    }
    return listOf(day, time).filter { it.isNotBlank() }.joinToString(" ")
}


@Composable
private fun MediaCard(controller: IslandController, info: MediaInfo) {
    val accent = accentOf(info)
    val controls = info.controller.transportControls
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Tile).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(RoundedCornerShape(12.dp)).combinedClickable(onClick = {
                controller.collapse()
                controller.actions.send(info.sessionActivity, info.packageName)
            })) {
                Artwork(info.art, info.packageName, 52.dp, corner = 12.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                IslandText(info.title, Color.White, 15.sp, weight = FontWeight.SemiBold)
                if (info.artist.isNotBlank()) IslandText(info.artist, Secondary, 13.sp)
            }
            if (info.playing) Equalizer(accent)
        }
        if (info.duration > 0) {
            val position by produceState(info.positionNow(SystemClock.elapsedRealtime()), info) {
                while (true) {
                    value = info.positionNow(SystemClock.elapsedRealtime())
                    delay(500)
                }
            }
            Spacer(Modifier.height(10.dp))
            Bar(position.toFloat() / info.duration, accent)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                IslandText(Durations.clock(position), Secondary, 11.sp, tabular = true)
                Spacer(Modifier.weight(1f))
                IslandText("-" + Durations.clock(info.duration - position), Secondary, 11.sp, tabular = true)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            RoundButton(R.drawable.ic_skip_previous, stringResource(R.string.island_previous), 40.dp, Color.Transparent, Color.White) { controls.skipToPrevious() }
            Spacer(Modifier.width(18.dp))
            RoundButton(
                if (info.playing) R.drawable.ic_pause else R.drawable.ic_play,
                stringResource(if (info.playing) R.string.island_pause else R.string.island_play),
                48.dp, Color.White, Color.Black,
            ) { if (info.playing) controls.pause() else controls.play() }
            Spacer(Modifier.width(18.dp))
            RoundButton(R.drawable.ic_skip_next, stringResource(R.string.island_next), 40.dp, Color.Transparent, Color.White) { controls.skipToNext() }
        }
    }
}

@Composable
private fun LiveRow(controller: IslandController, item: LiveItem) {
    val accent = accentOf(item)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Tile)
            .combinedClickable(onClick = {
                controller.collapse()
                controller.actions.send(item.contentIntent, item.packageName)
            })
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                GlyphOf(item, 18.dp)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                IslandText(item.title, Color.White, 14.sp, weight = FontWeight.SemiBold)
                // Not the same word twice ("Uhr", "Uhr") when the app gives neither title nor text.
                val detail = item.text.ifBlank { controller.hub.appLabel(item.packageName) }
                if (detail != item.title) IslandText(detail, Secondary, 12.sp)
            }
            Spacer(Modifier.width(8.dp))
            when {
                item.chronometer != null && item.running -> IslandText(chronometerText(item), accent, 20.sp, weight = FontWeight.SemiBold, tabular = true)
                item.progress != null -> IslandText("${(item.progress * 100).roundToInt()} %", accent, 15.sp, weight = FontWeight.SemiBold, tabular = true)
                item.shortText != null -> IslandText(item.shortText, accent, 15.sp, weight = FontWeight.SemiBold)
            }
        }
        if (item.progress != null) {
            Spacer(Modifier.height(8.dp))
            Bar(item.progress, accent)
        }
    }
}

@Composable
private fun EventRow(event: SoonEvent, onClick: () -> Unit) {
    val color = colorOf(event)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Tile)
            .combinedClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Glyph(R.drawable.ic_event, color, 18.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            IslandText(event.title.ifBlank { stringResource(R.string.island_event) }, Color.White, 14.sp, weight = FontWeight.SemiBold)
            IslandText(stringResource(R.string.island_next_event), Secondary, 12.sp)
        }
        IslandText(shortUntil(event.begin), color, 14.sp, weight = FontWeight.SemiBold)
    }
}

@Composable
private fun ShelfRow(controller: IslandController, shelf: List<ShelfItem>) {
    val hub = controller.hub
    val copied = stringResource(R.string.island_copied)
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)) {
            IslandText(stringResource(R.string.island_shelf), Secondary, 12.sp, weight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text(
                stringResource(R.string.island_shelf_clear),
                color = Secondary,
                fontSize = 12.sp,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).combinedClickable(onClick = hub::clearShelf).padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            shelf.forEach { item ->
                Row(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Tile)
                        .combinedClickable(
                            onClick = {
                                if (item.isLink) {
                                    controller.collapse()
                                    controller.actions.openUrl(item.text)
                                } else {
                                    hub.copy(item.text)
                                    hub.confirm(copied, R.drawable.ic_copy)
                                    controller.collapse()
                                }
                            },
                            onLongClick = {
                                hub.copy(item.text)
                                hub.confirm(copied, R.drawable.ic_copy)
                                controller.collapse()
                            },
                        )
                        .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Glyph(if (item.isLink) R.drawable.ic_link else R.drawable.ic_note, Secondary, 16.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        shelfLabel(item),
                        color = Color.White,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 170.dp),
                    )
                    Box(
                        Modifier.size(28.dp).clip(CircleShape).combinedClickable(onClick = { hub.removeFromShelf(item.id) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Glyph(R.drawable.ic_close, Secondary, 14.dp)
                    }
                }
            }
        }
    }
}

private fun shelfLabel(item: ShelfItem): String =
    if (item.isLink) item.text.substringAfter("://").removePrefix("www.").trimEnd('/') else item.text.replace('\n', ' ')

@Composable
private fun Toggles(controller: IslandController, locked: Boolean, perRow: Int = TOGGLES_PER_ROW, leaveOut: Set<QuickToggle> = emptySet()) {
    val hub = controller.hub
    val context = LocalContext.current
    val torch by context.launcherApp.torch.isOn.collectAsState()
    val awake by hub.keepAwake.collectAsState()
    val dnd by hub.doNotDisturb.collectAsState()
    val motion = context.launcherApp.motion
    val motionDots by motion.showing.collectAsState()
    // On the lock screen only what works without unlocking.
    val shown = controller.toggles.filter { (!locked || it in LockScreenToggles) && it !in leaveOut }
    shown.chunked(perRow).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            row.forEach { toggle ->
                val active = when (toggle) {
                    QuickToggle.Torch -> torch
                    QuickToggle.Awake -> awake
                    QuickToggle.DoNotDisturb -> dnd
                    QuickToggle.Motion -> motionDots
                    else -> false
                }
                Toggle(toggle.icon, stringResource(toggle.label), active, Color(toggle.color)) {
                    when (toggle) {
                        QuickToggle.Torch -> controller.actions.toggleTorch()
                        QuickToggle.Awake -> hub.keepAwake.value = !awake
                        QuickToggle.Motion -> motion.toggle()
                        QuickToggle.DoNotDisturb -> if (!hub.toggleDoNotDisturb()) {
                            // Android lets apps switch Do not disturb only with this access.
                            controller.collapse()
                            controller.actions.startIntent(Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                        }
                        else -> {
                            controller.collapse()
                            controller.actions.perform(toggle)
                        }
                    }
                }
            }
            // Short rows keep the same spacing as full ones.
            repeat(perRow - row.size) { Spacer(Modifier.width(56.dp)) }
        }
    }
}

private const val TOGGLES_PER_ROW = 6

private val LockScreenToggles = setOf(QuickToggle.Camera, QuickToggle.Torch, QuickToggle.DoNotDisturb, QuickToggle.Awake, QuickToggle.Volume, QuickToggle.Lock, QuickToggle.Motion)

@Composable
private fun Toggle(icon: Int, label: String, active: Boolean, activeColor: Color, onClick: () -> Unit) {
    val background by animateColorAsState(if (active) activeColor else TileHigh, label = "toggle")
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(56.dp)) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(background)
                .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = ripple(), onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), label, Modifier.size(20.dp), tint = if (active) IslandColors.OnPastel else IslandColors.Paper)
        }
        Spacer(Modifier.height(4.dp))
        Text(label, color = Secondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SearchBar(controller: IslandController) {
    // Pulled far enough, letting go opens the search: the bar says so.
    val armed = controller.searchArmed()
    val background by animateColorAsState(if (armed) Color.White else Tile, label = "searchBar")
    val content = if (armed) Color.Black else Secondary
    Row(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(background)
            .combinedClickable(onClick = controller::openSearch)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Finding is lilac, as the assistant is.
        Icon(painterResource(R.drawable.ic_search), null, Modifier.size(18.dp), tint = if (armed) content else IslandColors.Lilac)
        Spacer(Modifier.width(8.dp))
        Text(
            stringResource(if (armed) R.string.island_release_to_search else R.string.island_search),
            color = content,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RoundButton(icon: Int, label: String, size: Dp, background: Color, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(size).clip(CircleShape).background(background).combinedClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), label, Modifier.size(size * 0.52f), tint = tint)
    }
}

@Composable
private fun Bar(fraction: Float, color: Color) {
    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f))) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(color))
    }
}

// endregion

// region Small pieces

@Composable
private fun IslandText(
    text: String,
    color: Color,
    size: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Normal,
    tabular: Boolean = false,
) {
    Text(
        text,
        color = color,
        style = LocalTextStyle.current.merge(TextStyle(fontSize = size, fontWeight = weight, fontFeatureSettings = if (tabular) "tnum" else null)),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun Glyph(icon: Int, tint: Color, size: Dp) {
    Icon(painterResource(icon), null, Modifier.size(size), tint = tint)
}

/** The live activity's own icon, or one for its kind if the app gave none. */
@Composable
private fun GlyphOf(item: LiveItem, size: Dp) {
    val accent = accentOf(item)
    val image = rememberImage(item.icon)
    val fallback = when (item.kind) {
        LiveKind.Call -> R.drawable.ic_call_filled
        LiveKind.Navigation -> R.drawable.ic_navigation
        LiveKind.Timer, LiveKind.Stopwatch -> R.drawable.ic_timer_filled
        LiveKind.Progress -> R.drawable.ic_download
        else -> R.drawable.ic_bell
    }
    // Calls, timers and navigation look the same in every app, as on the iPhone.
    if (image != null && item.kind !in setOf(LiveKind.Call, LiveKind.Timer, LiveKind.Stopwatch)) {
        Image(image, null, Modifier.size(size), colorFilter = ColorFilter.tint(accent))
    } else {
        Glyph(fallback, accent, size)
    }
}

@Composable
private fun Artwork(art: Bitmap?, packageName: String, size: Dp, corner: Dp) {
    val context = LocalContext.current
    val bitmap = art ?: remember(packageName) { context.launcherApp.island.appIcon(packageName) }
    val image = rememberImage(bitmap)
    if (image != null) {
        Image(image, null, Modifier.size(size).clip(RoundedCornerShape(corner)), contentScale = ContentScale.Crop)
    } else {
        Box(Modifier.size(size).clip(RoundedCornerShape(corner)).background(TileHigh))
    }
}

@Composable
private fun rememberImage(bitmap: Bitmap?): ImageBitmap? = remember(bitmap) { bitmap?.asImageBitmap() }

private fun accentOf(item: LiveItem): Color = when (item.kind) {
    LiveKind.Call -> Green
    LiveKind.Timer, LiveKind.Stopwatch -> Orange
    LiveKind.Navigation -> Blue
    else -> visible(item.color) ?: Color.White
}

private fun accentOf(info: MediaInfo): Color = visible(info.accent) ?: Color.White

private fun colorOf(event: SoonEvent): Color = visible(event.color) ?: Orange

/** [argb] if it shows on black, else null: an app's dark brand colour would vanish on the island. */
private fun visible(argb: Int): Color? {
    if (argb == 0) return null
    val color = Color(argb).copy(alpha = 1f)
    val luminance = 0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue
    return if (luminance < 0.25f) null else color
}

// endregion
