package io.github.davydgky.launcher.ui

import android.app.ActivityOptions
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import io.github.davydgky.launcher.BuildConfig
import io.github.davydgky.launcher.island.IslandSearchActivity
import io.github.davydgky.launcher.launcherApp

/**
 * The way in for the search over whatever app is open: the assistant gesture, the Quick Settings tile,
 * the search widget, the home screen's search bar and "search for …" from other apps. It opens the search
 * out of the island, a conversation with the mascot, with the words it was given, and is gone.
 */
class SearchActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!BuildConfig.IS_LAUNCHER) launcherApp.updater.onAppStarted()
        startActivity(
            Intent(this, IslandSearchActivity::class.java)
                .putExtra(IslandSearchActivity.EXTRA_QUERY, queryOf(intent))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle(),
        )
        finish()
        overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
    }

    /** A web search from elsewhere ("search for …") brings its words; the app's own entries may bring some too. */
    private fun queryOf(intent: Intent): String =
        (intent.getStringExtra(EXTRA_QUERY) ?: intent.getStringExtra(SearchManager.QUERY)).orEmpty().trim()

    companion object {
        const val EXTRA_FROM_ISLAND = "from_island"
        const val EXTRA_QUERY = "query"

        fun intent(context: Context, query: String = ""): Intent =
            Intent(context, SearchActivity::class.java).putExtra(EXTRA_QUERY, query).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
