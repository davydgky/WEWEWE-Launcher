package io.github.davydgky.launcher.island

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * The mascot as the one you talk to, in a screen that opened out of the island: it leaves its place beside
 * the camera, comes down to the start of the conversation and grows; [bounce] makes it glad.
 */
@Stable
internal class MascotChat {
    /** 0 at its place by the camera, 1 at the conversation. */
    val travel = Animatable(0f)

    var gladness by mutableIntStateOf(0)
        private set

    fun bounce() {
        gladness++
    }
}

@Composable
internal fun rememberMascotChat(): MascotChat {
    val chat = remember { MascotChat() }
    LaunchedEffect(Unit) {
        // Once the panel has grown: then it hops down to talk.
        delay(160)
        chat.travel.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 170f))
    }
    return chat
}

/** How large the mascot is in a conversation. */
internal val ChatMascotSize = 76.dp

/**
 * A conversation with the mascot: the row around the camera, the mascot with what it says ([line]) in a
 * bubble beside it, and below that [content] (the answer field, what was found).
 */
@Composable
internal fun ChatLayout(
    sheet: IslandSheetScope,
    chat: MascotChat,
    line: String,
    mood: MascotMood,
    content: @Composable ColumnScope.() -> Unit,
) {
    val header = sheet.pillHeight + 10.dp
    val small = sheet.pillHeight + 6.dp
    Box {
        Column {
            SheetTopRow(sheet)
            Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 18.dp, top = 2.dp, bottom = 12.dp)) {
                // Where the mascot lands.
                Spacer(Modifier.size(ChatMascotSize))
                Spacer(Modifier.width(10.dp))
                SpeechBubble(line, Modifier.weight(1f).padding(top = 12.dp).graphicsLayer { alpha = chat.travel.value.coerceIn(0f, 1f) })
            }
            content()
        }
        val t = chat.travel.value
        Mascot(
            mood,
            Modifier
                .offset(x = lerp(20.dp, 14.dp, t), y = lerp((header - small) / 2, header + 2.dp, t))
                .size(lerp(small, ChatMascotSize, t.coerceIn(0f, 1.2f))),
            bounce = chat.gladness.takeIf { it > 0 },
            box = MascotArt.IslandBox,
        )
    }
}

/** What the mascot says, in a bubble that points at it; a new line fades in. */
@Composable
internal fun SpeechBubble(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 22.dp))
            .background(SheetCardHigh)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        AnimatedContent(
            targetState = text,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
            contentAlignment = Alignment.TopStart,
            label = "speech",
        ) { said ->
            Text(said, color = Color.White, style = TextStyle(fontSize = 16.sp, lineHeight = 21.sp), modifier = Modifier.fillMaxWidth())
        }
    }
}
