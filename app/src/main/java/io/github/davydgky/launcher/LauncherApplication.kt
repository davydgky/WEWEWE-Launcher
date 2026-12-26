package io.github.davydgky.launcher

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import io.github.davydgky.launcher.ai.AppKnowledge
import io.github.davydgky.launcher.ai.NanoAnswers
import io.github.davydgky.launcher.apps.AppsRepository
import io.github.davydgky.launcher.crash.CrashGuard
import io.github.davydgky.launcher.data.LaunchLog
import io.github.davydgky.launcher.data.LauncherSettings
import io.github.davydgky.launcher.home.WorkspaceRepository
import io.github.davydgky.launcher.organizer.OrganizerRepository
import io.github.davydgky.launcher.organizer.TodoSuggester
import io.github.davydgky.launcher.index.IndexStore
import io.github.davydgky.launcher.island.IslandHub
import io.github.davydgky.launcher.messages.Messages
import io.github.davydgky.launcher.motion.MotionCues
import io.github.davydgky.launcher.notifications.Notifications
import io.github.davydgky.launcher.perf.PerfStats
import io.github.davydgky.launcher.search.IconCache
import io.github.davydgky.launcher.search.SearchRepository
import io.github.davydgky.launcher.search.Suggestions
import io.github.davydgky.launcher.search.Torch
import io.github.davydgky.launcher.store.PlayStore
import io.github.davydgky.launcher.update.AppUpdater
import io.github.davydgky.launcher.usage.UsageHistory
import io.github.davydgky.launcher.widgets.WidgetHost
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val Context.launcherDataStore by preferencesDataStore(name = "launcher")

/** Holds the app-wide singletons (manual dependency injection, as in Velo). */
class LauncherApplication : Application() {

    /** Lives as long as the process. The home screen process is kept alive by the system. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val settings: LauncherSettings by lazy { LauncherSettings(launcherDataStore) }
    val launchLog: LaunchLog by lazy { LaunchLog(File(filesDir, "launches.tsv"), appScope) }
    val apps: AppsRepository by lazy { AppsRepository(this, settings, appScope) }
    val usage: UsageHistory by lazy { UsageHistory(this, apps, launchLog, appScope) }
    val indexStore: IndexStore by lazy { IndexStore(this) }
    val icons: IconCache by lazy { IconCache(this) }
    val search: SearchRepository by lazy { SearchRepository(this, appScope) }
    val suggestions: Suggestions by lazy { Suggestions(apps, usage, launchLog, appScope) }
    val widgets: WidgetHost by lazy { WidgetHost(this) }
    val workspace: WorkspaceRepository by lazy { WorkspaceRepository(this, apps, settings, usage, widgets, appScope) }
    val organizer: OrganizerRepository by lazy { OrganizerRepository(this, appScope) }
    val updater: AppUpdater by lazy { AppUpdater(this, settings, appScope) }
    val torch: Torch by lazy { Torch(this) }
    val notifications: Notifications by lazy { Notifications(this) }
    val island: IslandHub by lazy { IslandHub(this, appScope) }
    val motion: MotionCues by lazy { MotionCues(this, settings, appScope) }
    val nano: NanoAnswers by lazy { NanoAnswers(appScope) }
    val appKnowledge: AppKnowledge by lazy { AppKnowledge(this, nano, apps, appScope) }
    val playStore: PlayStore by lazy { PlayStore(this, nano) }
    val messages: Messages by lazy { Messages(this, settings, appScope) }
    val todoSuggester: TodoSuggester by lazy { TodoSuggester(nano, messages, organizer, appScope) }
    val perf = PerfStats()
    val crashGuard: CrashGuard by lazy { CrashGuard(filesDir) }

    override fun onCreate() {
        super.onCreate()
        crashGuard.install()
        // A crash last time: the report, one tap away to share.
        io.github.davydgky.launcher.crash.CrashNotifier.showIfNew(this, crashGuard)
        // An updated app may come with a new icon.
        appScope.launch { apps.refreshedPackages.collect(icons::evictPackage) }
        appScope.launch { settings.prefs.collect { icons.setThemed(it.themedIcons) } }
        // Start indexing right away, before the first frame needs it.
        appKnowledge.start()
        // Updates are looked for every few hours, also when no screen of the app is opened.
        io.github.davydgky.launcher.update.UpdateJob.schedule(this)
        search.start()
        // The island app has no home screen to arrange; the reminders it has as well.
        if (BuildConfig.IS_LAUNCHER) workspace.start()
        organizer.start()
        // Reminders with a time remind at that time, with a notification and in the island.
        io.github.davydgky.launcher.organizer.ReminderAlarms.watch(this)
    }
}

val Context.launcherApp: LauncherApplication get() = applicationContext as LauncherApplication
