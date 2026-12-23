package io.github.davydgky.launcher.island

import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/**
 * The island's design: its own, drawn from the mascot rather than from a phone's system greys.
 *
 * - The island itself is true black, so it melts into the camera's cutout.
 * - Everything on it sits on violet-tinted dusk, the mascot's charcoal family, not on neutral grey.
 * - Colour is meaning, never decoration, and each meaning has one of the mascot's pastels:
 *   mint is go and done (saving, ticking off, a call), lilac is the assistant and finding things
 *   (search, Gemini, navigation), rosé asks for attention (overdue, deleting, a low battery), butter is
 *   time (timers, alarms, reminders).
 * - Google Sans where the phone has it: the rounded display cut for time, titles and numbers, the text
 *   cut for everything read. Elsewhere the system's own face.
 * - The mascot is the one bold thing. No gradients, no shadows, no decoration around it.
 */
internal object IslandColors {
    /** The island and the screens out of it: true black, one with the camera. */
    val Black = Color(0xFF000000)

    /** Cards and panels on the island. */
    val Dusk = Color(0xFF1A1622)

    /** What is raised on them: buttons, chips, fields. */
    val Plum = Color(0xFF2A2436)

    /** Text that is read. */
    val Paper = Color(0xFFF6F2FC)

    /** Text that only explains: times, sources, hints. */
    val Fog = Color(0xFFA69FB8)

    /** Go and done. */
    val Mint = Color(0xFFC9F7E4)

    /** The assistant, finding, the way. */
    val Lilac = Color(0xFFC5B4F4)

    /** Needs attention. */
    val Rose = Color(0xFFF9A8B4)

    /** Time. */
    val Butter = Color(0xFFFFE08A)

    /** Dark text on a pastel. */
    val OnPastel = Color(0xFF2D2B38)
}

/** Google Sans, the rounded display cut: time, titles, numbers. */
internal val IslandDisplay = FontFamily(
    Font(DeviceFontFamilyName("google-sans"), FontWeight.Light),
    Font(DeviceFontFamilyName("google-sans"), FontWeight.Normal),
    Font(DeviceFontFamilyName("google-sans"), FontWeight.Medium),
    Font(DeviceFontFamilyName("google-sans"), FontWeight.SemiBold),
    Font(DeviceFontFamilyName("google-sans"), FontWeight.Bold),
)

/** Google Sans Text: what is read, down to the smallest labels. */
internal val IslandBody = FontFamily(
    Font(DeviceFontFamilyName("google-sans-text"), FontWeight.Normal),
    Font(DeviceFontFamilyName("google-sans-text"), FontWeight.Medium),
    Font(DeviceFontFamilyName("google-sans-text"), FontWeight.SemiBold),
    Font(DeviceFontFamilyName("google-sans-text"), FontWeight.Bold),
)

/** The island's text unless said otherwise. */
internal val IslandTextStyle = TextStyle(fontFamily = IslandBody, color = IslandColors.Paper)

/** Gives everything inside the island's type. */
@Composable
internal fun IslandTypography(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTextStyle provides IslandTextStyle, content = content)
}
