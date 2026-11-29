package io.github.davydgky.launcher

import android.content.Intent
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.davydgky.launcher.island.IslandSearchActivity
import io.github.davydgky.launcher.island.QuickNoteActivity
import io.github.davydgky.launcher.settings.SettingsActivity
import io.github.davydgky.launcher.ui.SearchActivity
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper

/** Every screen the island app opens starts, draws and closes without crashing. */
@RunWith(RobolectricTestRunner::class)
class ScreensTest {

    private val context get() = ApplicationProvider.getApplicationContext<LauncherApplication>()

    private fun <T : android.app.Activity> runScreen(intent: Intent) {
        ActivityScenario.launch<T>(intent).use { scenario ->
            ShadowLooper.idleMainLooper()
            scenario.onActivity { }
        }
    }

    /**
     * A screen out of the island starts and closes without crashing. The mascot on it never stops moving, so
     * waiting until the screen is idle would never end: it is drawn in the island's own tests instead.
     */
    private fun <T : android.app.Activity> startScreen(type: Class<T>, intent: Intent) {
        org.robolectric.Robolectric.buildActivity(type, intent).create().start().postCreate(null).stop().destroy()
    }

    @Test
    fun search() = startScreen(IslandSearchActivity::class.java, Intent(context, IslandSearchActivity::class.java))

    @Test
    fun searchWithWords() = startScreen(IslandSearchActivity::class.java, Intent(context, IslandSearchActivity::class.java).putExtra(IslandSearchActivity.EXTRA_QUERY, "wetter"))

    /** A web search from another app (or the assistant, the tile, the widget) opens the island's search. */
    @Test
    fun searchFromElsewhereOpensTheIslandsSearch() {
        ActivityScenario.launch<SearchActivity>(Intent(Intent.ACTION_WEB_SEARCH).setClass(context, SearchActivity::class.java).putExtra("query", "wetter")).close()
        val started = org.robolectric.Shadows.shadowOf(context).nextStartedActivity
        org.junit.Assert.assertEquals(IslandSearchActivity::class.java.name, started.component?.className)
        org.junit.Assert.assertEquals("wetter", started.getStringExtra(IslandSearchActivity.EXTRA_QUERY))
    }

    @Test
    fun settings() = runScreen<SettingsActivity>(Intent(context, SettingsActivity::class.java))

    @Test
    fun settingsFromTheUpdateNotification() =
        runScreen<SettingsActivity>(Intent(context, SettingsActivity::class.java).putExtra(SettingsActivity.EXTRA_INSTALL_UPDATE, true))

    @Test
    fun reminders() = runScreen<io.github.davydgky.launcher.organizer.OrganizerActivity>(Intent(context, io.github.davydgky.launcher.organizer.OrganizerActivity::class.java))

    @Test
    fun quickNote() = startScreen(QuickNoteActivity::class.java, Intent(context, QuickNoteActivity::class.java))
}
