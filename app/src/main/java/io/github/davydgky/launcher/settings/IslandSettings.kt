package io.github.davydgky.launcher.settings

import android.Manifest
import android.app.Activity
import android.app.StatusBarManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.davydgky.launcher.BuildConfig
import io.github.davydgky.launcher.R
import io.github.davydgky.launcher.data.LauncherPrefs
import io.github.davydgky.launcher.gestures.LockService
import io.github.davydgky.launcher.island.SearchTileService
import io.github.davydgky.launcher.island.SearchWidgetProvider
import io.github.davydgky.launcher.launcherApp
import io.github.davydgky.launcher.motion.MotionCues
import io.github.davydgky.launcher.motion.MotionTileService
import io.github.davydgky.launcher.permissions.Permission
import io.github.davydgky.launcher.permissions.SystemPages
import kotlinx.coroutines.launch

/** The Dynamic Island's page: on or off, what it shows, and the ways into the search without WEWEWE as home screen. */
internal fun LazyListScope.islandSettings(prefs: LauncherPrefs, notificationAccess: Boolean, resumeCount: Int, openPermissions: () -> Unit) {
    item {
        // All that is still missing, in one place, each with the way to where it is granted.
        val missing = missingPermissions(resumeCount)
        if (missing > 0) PermissionsSummaryCard(missing, openPermissions)
    }
    item {
        val context = LocalContext.current
        val app = context.launcherApp
        val scope = rememberCoroutineScope()
        // Read again on every return to the settings: the service is switched on in the system's pages.
        val serviceOn = remember(resumeCount) { LockService.isEnabled(context) }
        val islandApp = remember(resumeCount) {
            BuildConfig.IS_LAUNCHER && runCatching { context.packageManager.getPackageInfo(BuildConfig.ISLAND_PACKAGE, 0) }.isSuccess
        }
        if (islandApp) {
            Card {
                Text(
                    stringResource(R.string.island_in_other_app),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp),
                )
            }
            Spacer(Modifier.size(20.dp))
        }
        Group(stringResource(R.string.settings_group_island)) {
            SwitchRow(R.string.setting_island, R.string.setting_island_description, prefs.islandEnabled) { enabled ->
                scope.launch { app.settings.setIsland(enabled = enabled) }
                if (enabled && !serviceOn) SystemPages.open(context, Permission.Accessibility)
            }
            if (prefs.islandEnabled && !serviceOn) {
                ActionRow(
                    title = stringResource(R.string.island_service_needed),
                    description = stringResource(R.string.island_service_restricted),
                    action = stringResource(R.string.island_service_action),
                ) { SystemPages.open(context, Permission.Accessibility) }
            }
            HorizontalDivider()
            ActionRow(
                title = stringResource(R.string.island_notification_access),
                description = stringResource(R.string.island_notification_access_description),
                action = stringResource(if (notificationAccess) R.string.notification_dots_on else R.string.notification_dots_allow),
                tonal = !notificationAccess,
            ) { SystemPages.open(context, Permission.NotificationAccess) }
            HorizontalDivider()
            SwitchRow(R.string.setting_island_quiet, R.string.setting_island_quiet_description, prefs.islandQuiet, enabled = prefs.islandEnabled) {
                scope.launch { app.settings.setIsland(quiet = it) }
            }
            // What shows beside the camera only matters while it may.
            if (!prefs.islandQuiet) {
                HorizontalDivider()
                SwitchRow(R.string.setting_island_notifications, R.string.setting_island_notifications_description, prefs.islandNotifications, enabled = prefs.islandEnabled) {
                    scope.launch { app.settings.setIsland(notifications = it) }
                }
                HorizontalDivider()
                SwitchRow(R.string.setting_island_system, R.string.setting_island_system_description, prefs.islandSystemEvents, enabled = prefs.islandEnabled) {
                    scope.launch { app.settings.setIsland(systemEvents = it) }
                }
                HorizontalDivider()
                IslandWidthRow(prefs.islandWidth, enabled = prefs.islandEnabled) { scope.launch { app.settings.setIsland(width = it) } }
            }
            HorizontalDivider()
            PillTuningRows(prefs, enabled = prefs.islandEnabled) { height, offset -> scope.launch { app.settings.setIsland(pillHeight = height, offset = offset) } }
            HorizontalDivider()
            SwitchRow(R.string.setting_island_mascot, R.string.setting_island_mascot_description, prefs.islandMascot, enabled = prefs.islandEnabled) {
                scope.launch { app.settings.setIsland(mascot = it) }
            }
            HorizontalDivider()
            SwitchRow(R.string.setting_island_idle, R.string.setting_island_idle_description, prefs.islandIdleVisible, enabled = prefs.islandEnabled) {
                scope.launch { app.settings.setIsland(idleVisible = it) }
            }
        }
    }
    item { MotionGroup(prefs, resumeCount) }
    item {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val chosen = io.github.davydgky.launcher.island.QuickToggle.fromIds(prefs.islandToggles ?: io.github.davydgky.launcher.island.QuickToggle.DEFAULT.map { it.id })
        Group(stringResource(R.string.setting_island_toggles)) {
            TogglePicker(chosen) { list -> scope.launch { context.launcherApp.settings.setIsland(toggles = list.map { it.id }) } }
        }
    }
    item { ReminderBackupsGroup(resumeCount) }
    item {
        Group(stringResource(R.string.settings_group_island_how)) {
            Text(
                stringResource(R.string.island_how),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
    item {
        val context = LocalContext.current
        val assistantHeld = remember(resumeCount) {
            context.getSystemService(RoleManager::class.java).let { it.isRoleAvailable(RoleManager.ROLE_ASSISTANT) && it.isRoleHeld(RoleManager.ROLE_ASSISTANT) }
        }
        Group(stringResource(R.string.settings_group_without_launcher)) {
            Text(
                stringResource(R.string.without_launcher_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
            )
            ActionRow(
                title = stringResource(R.string.assistant_title),
                description = stringResource(R.string.assistant_description),
                action = stringResource(if (assistantHeld) R.string.assistant_set else R.string.assistant_action),
                tonal = !assistantHeld,
            ) { SystemPages.open(context, Permission.Assistant) }
            HorizontalDivider()
            ActionRow(
                title = stringResource(R.string.tile_title),
                description = stringResource(R.string.tile_description),
                action = stringResource(R.string.tile_action),
            ) { addTile(context, SearchTileService::class.java, R.string.tile_search_label, R.drawable.ic_search) }
            HorizontalDivider()
            ActionRow(
                title = stringResource(R.string.widget_title),
                description = stringResource(R.string.widget_description),
                action = stringResource(R.string.widget_action),
            ) {
                if (!SearchWidgetProvider.requestPin(context)) Toast.makeText(context, R.string.widget_not_supported, Toast.LENGTH_LONG).show()
            }
        }
    }
}

private fun addTile(context: Context, service: Class<*>, label: Int, icon: Int) {
    val manager = context.getSystemService(StatusBarManager::class.java)
    manager.requestAddTileService(ComponentName(context, service), context.getString(label), Icon.createWithResource(context, icon), context.mainExecutor) { }
}

/**
 * Height and position of the pill, for phones whose camera is reported a little off. The island follows
 * every change at once, so it can be lined up with the camera while looking at it.
 */
@Composable
private fun PillTuningRows(prefs: LauncherPrefs, enabled: Boolean, onChange: (height: Float, offset: Float) -> Unit) {
    var height by remember(prefs.islandPillHeight) { mutableFloatStateOf(prefs.islandPillHeight) }
    var offset by remember(prefs.islandOffset) { mutableFloatStateOf(prefs.islandOffset) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.setting_island_pill_height), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.setting_island_pill_height_description), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            androidx.compose.material3.FilterChip(
                selected = height == 0f,
                onClick = {
                    height = if (height == 0f) 28f else 0f
                    onChange(height, offset)
                },
                enabled = enabled,
                label = { Text(stringResource(R.string.island_automatic)) },
            )
        }
        if (height > 0f) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Slider(
                    value = height,
                    onValueChange = { height = Math.round(it).toFloat() },
                    onValueChangeFinished = { onChange(height, offset) },
                    valueRange = 18f..44f,
                    steps = 25,
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                )
                Text("${height.toInt()} dp", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(52.dp).padding(start = 8.dp))
            }
        }
        Spacer(Modifier.size(12.dp))
        Text(stringResource(R.string.setting_island_offset), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.setting_island_offset_description), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Slider(
                value = offset,
                onValueChange = { offset = Math.round(it * 2) / 2f },
                onValueChangeFinished = { onChange(height, offset) },
                valueRange = -12f..12f,
                steps = 47,
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
            Text(
                (if (offset > 0) "+" else "") + (if (offset % 1f == 0f) offset.toInt().toString() else offset.toString()) + " dp",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.width(64.dp).padding(start = 8.dp),
            )
        }
        if (offset != 0f || height != 0f) {
            androidx.compose.material3.TextButton(onClick = {
                height = 0f
                offset = 0f
                onChange(0f, 0f)
            }) { Text(stringResource(R.string.island_reset)) }
        }
    }
}

/** The opened island's shortcuts: the chosen ones in order (up, down, off), the others to switch on. */
@Composable
private fun TogglePicker(chosen: List<io.github.davydgky.launcher.island.QuickToggle>, onChange: (List<io.github.davydgky.launcher.island.QuickToggle>) -> Unit) {
    val all = io.github.davydgky.launcher.island.QuickToggle.entries
    Text(
        stringResource(R.string.setting_island_toggles_description),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
    )
    (chosen + all.filter { it !in chosen }).forEach { toggle ->
        val index = chosen.indexOf(toggle)
        val on = index >= 0
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Checkbox(
                checked = on,
                enabled = on || chosen.size < io.github.davydgky.launcher.island.QuickToggle.MAX,
                onCheckedChange = { checked -> onChange(if (checked) chosen + toggle else chosen - toggle) },
            )
            androidx.compose.material3.Icon(painterResource(toggle.icon), null, Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(stringResource(toggle.label), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (on) {
                androidx.compose.material3.IconButton(enabled = index > 0, onClick = {
                    onChange(chosen.toMutableList().apply { add(index - 1, removeAt(index)) })
                }) { androidx.compose.material3.Icon(painterResource(R.drawable.ic_arrow_up), null) }
                androidx.compose.material3.IconButton(enabled = index < chosen.size - 1, onClick = {
                    onChange(chosen.toMutableList().apply { add(index + 1, removeAt(index)) })
                }) { androidx.compose.material3.Icon(painterResource(R.drawable.ic_arrow_down), null) }
            }
        }
    }
}

/**
 * The reminders' copies on this device (daily, before a merge with the other app, an unreadable file),
 * each with how many reminders it holds, to bring back what went missing.
 */
@Composable
private fun ReminderBackupsGroup(resumeCount: Int) {
    val context = LocalContext.current
    val repository = context.launcherApp.organizer
    var refresh by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val entries = remember(resumeCount, refresh) { repository.backups.list() }
    val state by repository.organizer.collectAsStateWithLifecycle()
    var open by remember { androidx.compose.runtime.mutableStateOf(false) }
    val format = remember { java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT) }
    Group(stringResource(R.string.reminders_label)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            val todos = state?.todos.orEmpty()
            Text(
                stringResource(R.string.reminders_now, todos.count { !it.done }, todos.size),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.size(8.dp))
            OutlinedButton(onClick = { open = !open }, enabled = entries.isNotEmpty()) {
                Text(stringResource(if (entries.isEmpty()) R.string.reminders_no_backups else R.string.reminders_restore))
            }
        }
        if (open) {
            entries.forEach { entry ->
                HorizontalDivider()
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(format.format(java.util.Date(entry.time)), style = MaterialTheme.typography.titleSmall)
                        val kind = when (entry.kind) {
                            io.github.davydgky.launcher.organizer.OrganizerBackups.Kind.Daily -> R.string.backup_daily
                            io.github.davydgky.launcher.organizer.OrganizerBackups.Kind.BeforeSync -> R.string.backup_before_sync
                            io.github.davydgky.launcher.organizer.OrganizerBackups.Kind.Unreadable -> R.string.backup_unreadable
                        }
                        Text(
                            stringResource(kind) + " · " + stringResource(R.string.reminders_now, entry.openReminders, entry.reminders),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalButton(onClick = {
                        val done = repository.restore(entry)
                        Toast.makeText(context, if (done) R.string.reminders_restored else R.string.reminders_restore_failed, Toast.LENGTH_SHORT).show()
                        refresh++
                    }) { Text(stringResource(R.string.reminders_restore_one)) }
                }
            }
        }
    }
}

/** The dots at the screen's edges against motion sickness: now, by themselves in a vehicle, and how far they move. */
@Composable
private fun MotionGroup(prefs: LauncherPrefs, resumeCount: Int) {
    val context = LocalContext.current
    val app = context.launcherApp
    val scope = rememberCoroutineScope()
    val serviceOn = remember(resumeCount) { LockService.isEnabled(context) }
    val showing by app.motion.showing.collectAsStateWithLifecycle()
    var allowed by remember(resumeCount) { androidx.compose.runtime.mutableStateOf(MotionCues.canDetectTrips(context)) }
    fun automatic() {
        scope.launch { app.settings.setMotion(automatic = true) }
        // The setting may be on already, from before the permission was taken back: then nobody else asks.
        app.motion.watchTrips(true)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted
        if (granted) {
            automatic()
        } else if ((context as? Activity)?.shouldShowRequestPermissionRationale(Manifest.permission.ACTIVITY_RECOGNITION) == false) {
            // Android no longer asks: the app info is where it is granted.
            SystemPages.openAppInfo(context)
        }
    }
    Group(stringResource(R.string.settings_group_motion)) {
        SwitchRow(R.string.motion_cues, R.string.motion_cues_description, showing) { on ->
            app.motion.set(on)
            if (on && !serviceOn) SystemPages.open(context, Permission.Accessibility)
        }
        HorizontalDivider()
        SwitchRow(R.string.motion_automatic, R.string.motion_automatic_description, prefs.motionAutomatic && allowed) { on ->
            when {
                !on -> scope.launch { app.settings.setMotion(automatic = false) }
                allowed -> automatic()
                else -> permission.launch(Manifest.permission.ACTIVITY_RECOGNITION)
            }
        }
        HorizontalDivider()
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(stringResource(R.string.motion_strength), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.motion_strength_description), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(8.dp))
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                listOf(R.string.motion_strength_gentle, R.string.motion_strength_normal, R.string.motion_strength_strong).forEachIndexed { index, label ->
                    androidx.compose.material3.FilterChip(
                        selected = prefs.motionStrength == index,
                        onClick = { scope.launch { app.settings.setMotion(strength = index) } },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
        }
        HorizontalDivider()
        ActionRow(
            title = stringResource(R.string.motion_tile),
            description = stringResource(R.string.motion_tile_description),
            action = stringResource(R.string.tile_action),
        ) { addTile(context, MotionTileService::class.java, R.string.motion_cues, R.drawable.ic_motion) }
    }
}

/** How far the compact island reaches beside the camera; narrow leaves the status bar's icons free. */
@Composable
private fun IslandWidthRow(selected: Int, enabled: Boolean, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(R.string.setting_island_width), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.setting_island_width_description), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(8.dp))
        Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
            listOf(R.string.island_width_narrow, R.string.island_width_normal, R.string.island_width_wide).forEachIndexed { index, label ->
                androidx.compose.material3.FilterChip(
                    selected = selected == index,
                    onClick = { onSelect(index) },
                    enabled = enabled,
                    label = { Text(stringResource(label)) },
                )
            }
        }
    }
}

@Composable
private fun ActionRow(title: String, description: String, action: String, tonal: Boolean = true, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(2.dp))
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        if (tonal) FilledTonalButton(onClick = onClick) { Text(action) } else OutlinedButton(onClick = onClick) { Text(action) }
    }
}
