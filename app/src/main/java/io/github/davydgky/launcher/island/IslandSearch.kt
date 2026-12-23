package io.github.davydgky.launcher.island

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.davydgky.launcher.R
import io.github.davydgky.launcher.core.SearchItem
import io.github.davydgky.launcher.core.SourceKind
import io.github.davydgky.launcher.launcherApp
import io.github.davydgky.launcher.search.AppTarget
import io.github.davydgky.launcher.search.ResultActions
import io.github.davydgky.launcher.search.SearchViewModel
import io.github.davydgky.launcher.ui.AppIconImage
import io.github.davydgky.launcher.ui.ResultIcon

/**
 * The search out of the island: a conversation with the mascot. It comes down from the camera and asks
 * what you look for; what it finds is shown right in the island, apps as small round icons like the
 * shortcuts, the rest in groups; Gemini Nano's answer it says itself. The same search as everywhere,
 * only in the island's look; it is a screen of its own so the keyboard can come up.
 */
class IslandSearchActivity : ComponentActivity() {

    private val viewModel: SearchViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prepareForIsland()
        val app = launcherApp
        app.search.onResume()
        app.suggestions.refresh(this)
        val actions = ResultActions(this)
        val query = intent.getStringExtra(EXTRA_QUERY).orEmpty()
        setContent {
            IslandSearchScreen(
                viewModel = viewModel,
                geometry = app.island.geometry,
                initialQuery = query,
                open = { item ->
                    actions.open(item, null)
                    finish()
                },
                webSearch = { text ->
                    actions.webSearch(text)
                    finish()
                },
                onClose = { finish() },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        hideStatusBarForIsland()
        launcherApp.island.cover(true)
    }

    override fun onPause() {
        launcherApp.island.cover(false)
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        // An app came to the front: the search does not wait behind it.
        if (!isChangingConfigurations) finish()
    }

    override fun finish() {
        super.finish()
        overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
    }

    companion object {
        const val EXTRA_QUERY = "query"
    }
}

@Composable
internal fun IslandSearchScreen(
    viewModel: SearchViewModel,
    geometry: IslandGeometry?,
    initialQuery: String,
    open: (SearchItem) -> Unit,
    webSearch: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    IslandSheet(geometry, onClose) { sheet ->
        val chat = rememberMascotChat()
        var query by rememberSaveable { mutableStateOf(initialQuery) }
        LaunchedEffect(query) { viewModel.setQuery(query) }
        val results by viewModel.results.collectAsState()
        val ai by viewModel.aiAnswer.collectAsState()
        val suggestions by context.launcherApp.suggestions.current.collectAsState()

        val text = query.trim()
        val current = results.takeIf { it.query.trim() == text }
        val found = current != null && (!current.results.isEmpty || current.answer != null || current.action != null)
        val answer = ai?.takeIf { it.query.trim() == text && it.text.isNotBlank() }
        // It is glad each time it finds something for a new word.
        LaunchedEffect(found) { if (found) chat.bounce() }
        val line = when {
            text.isEmpty() -> stringResource(R.string.chat_search_ask)
            answer != null -> answer.text
            found -> stringResource(R.string.chat_search_found)
            current != null -> stringResource(R.string.chat_search_nothing)
            else -> stringResource(R.string.chat_thinking)
        }
        val mood = when {
            answer != null && !answer.done -> MascotMood.Music
            else -> MascotMood.Idle
        }
        ChatLayout(sheet, chat, line, mood) {
            val top = current?.results?.top
            val groups = current?.results?.groups.orEmpty()
            val apps = buildList {
                top?.takeIf { it.item.payload is AppTarget }?.let { add(it) }
                groups.firstOrNull { it.kind == SourceKind.App }?.items?.let { addAll(it) }
            }.mapNotNull { it.item.payload as? AppTarget }
            LazyColumn(
                Modifier.weight(1f, fill = false),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (text.isEmpty()) {
                    if (suggestions.apps.isNotEmpty()) item("suggested") { AppRow(suggestions.apps.take(MAX_APPS)) { app -> open(appItem(app)) } }
                } else {
                    current?.answer?.let { a ->
                        item("answer") {
                            ResultCard {
                                Text(a.expression, color = SheetMuted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 14.dp))
                                Text(a.result, color = IslandColors.Paper, fontSize = 28.sp, fontFamily = IslandDisplay, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 14.dp))
                            }
                        }
                    }
                    if (apps.isNotEmpty()) {
                        item("apps") { AppRow(apps.take(MAX_APPS)) { app -> open(appItem(app)) } }
                    }
                    // The best result, if it is not an app, first; then the groups.
                    top?.takeIf { it.item.payload !is AppTarget }?.let { best ->
                        item("top") { ResultCard { ResultLine(best.item) { open(best.item) } } }
                    }
                    groups.filter { it.kind != SourceKind.App }.forEach { group ->
                        item(group.kind.name) {
                            ResultCard(stringResource(sectionOf(group.kind))) {
                                group.items.take(MAX_PER_GROUP).forEach { scored -> ResultLine(scored.item) { open(scored.item) } }
                            }
                        }
                    }
                    item("web") {
                        ResultCard {
                            Row(
                                Modifier.fillMaxWidth().clickable { webSearch(text) }.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(painterResource(R.drawable.ic_globe), null, Modifier.size(20.dp), tint = IslandColors.Lilac)
                                Spacer(Modifier.width(12.dp))
                                Text(stringResource(R.string.chat_search_web, text), color = Color.White, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            AnswerField(query, onChange = { query = it }) {
                // Enter opens the best result, or searches the web when there is none.
                val best = current?.results?.top ?: groups.firstOrNull()?.items?.firstOrNull()
                if (best != null) open(best.item) else if (text.isNotEmpty()) webSearch(text)
            }
        }
    }
}

private const val MAX_APPS = 10
private const val MAX_PER_GROUP = 4

/** An app as a result, to open it the same way. */
private fun appItem(app: AppTarget) = SearchItem(app.key, SourceKind.App, app.label, payload = app)

/** Apps as the island's shortcuts are: a round icon, its name below, five to a row. */
@Composable
private fun AppRow(apps: List<AppTarget>, onOpen: (AppTarget) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
        apps.chunked(APPS_PER_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { app ->
                    Column(
                        Modifier.width(60.dp).clip(RoundedCornerShape(14.dp)).clickable { onOpen(app) }.padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AppIconImage(app, 44.dp)
                        Spacer(Modifier.height(4.dp))
                        Text(app.label, color = SheetMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                }
                repeat(APPS_PER_ROW - row.size) { Spacer(Modifier.width(60.dp)) }
            }
        }
    }
}

private const val APPS_PER_ROW = 5

@Composable
private fun ResultCard(title: String? = null, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(SheetCard).padding(vertical = 8.dp)) {
        if (title != null) {
            Text(title, color = SheetMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 14.dp, bottom = 2.dp))
        }
        content()
    }
}

@Composable
private fun ResultLine(item: SearchItem, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) { ResultIcon(item, 32.dp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, color = Color.White, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (item.subtitle.isNotBlank()) Text(item.subtitle, color = SheetMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Where you answer the mascot: a round field at the bottom, the search button beside it. */
@Composable
private fun AnswerField(query: String, onChange: (String) -> Unit, onSubmit: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Row(
        Modifier.padding(start = 12.dp, end = 12.dp, bottom = 14.dp, top = 4.dp).fillMaxWidth().height(52.dp)
            .clip(RoundedCornerShape(26.dp)).background(SheetCardHigh).padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = query,
            onValueChange = onChange,
            modifier = Modifier.weight(1f).focusRequester(focus),
            textStyle = TextStyle(fontFamily = IslandBody, color = IslandColors.Paper, fontSize = 17.sp),
            cursorBrush = SolidColor(IslandColors.Lilac),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text(stringResource(R.string.chat_search_hint), color = SheetMuted, fontSize = 17.sp, maxLines = 1)
                    field()
                }
            },
        )
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(if (query.isBlank()) SheetCard else IslandColors.Lilac).clickable(onClick = onSubmit),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_search), null, Modifier.size(18.dp), tint = if (query.isBlank()) SheetMuted else SheetOnAccent)
        }
    }
}

private fun sectionOf(kind: SourceKind): Int = when (kind) {
    SourceKind.App -> R.string.section_apps
    SourceKind.Setting -> R.string.section_settings
    SourceKind.Shortcut -> R.string.section_shortcuts
    SourceKind.Contact -> R.string.section_contacts
    SourceKind.Message -> R.string.section_messages
    SourceKind.Event -> R.string.section_events
    SourceKind.VeloBookmark -> R.string.section_bookmarks
    SourceKind.VeloHistory -> R.string.section_history
    SourceKind.Note -> R.string.section_notes
    SourceKind.Document -> R.string.section_documents
    SourceKind.Image -> R.string.section_images
}
