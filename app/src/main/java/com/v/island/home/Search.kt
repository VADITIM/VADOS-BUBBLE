package com.v.island.home

import android.app.SearchManager
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.MediaStore
import android.view.View
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.v.island.Preferences
import com.v.island.bubble.Appearance
import com.v.island.bubble.TypedRun
import com.v.island.bubble.type
import com.v.island.vas.Faces
import com.v.island.vas.Haptic
import com.v.island.vas.Haptics
import com.v.island.vas.Palette
import com.v.island.vas.SquircleShape
import com.v.island.vas.pressable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val AUTO_ASK = 900L
private const val FILE_WAIT = 220L
private const val FILE_LIMIT = 6
private const val APP_LIMIT = 8
private val FIELD_DROP = 72.dp

class Answer(val query: String) {
    var text by mutableStateOf("")
    var action by mutableStateOf<AssistantAction?>(null)
    var isStreaming by mutableStateOf(true)
    var error by mutableStateOf<String?>(null)

    fun absorb(raw: String) {
        val trimmed = raw.trimStart()
        if (trimmed.startsWith("ACTION", ignoreCase = true)) {
            val end = trimmed.indexOf('\n')
            if (end < 0) return
            action = AssistantAction.parse(trimmed.substring(0, end))
            text = clean(trimmed.substring(end + 1))
        } else {
            text = clean(trimmed)
        }
    }

    private fun clean(text: String) = text.replace("**", "").replace("`", "").trim()
}

class FoundFile(val name: String, val folder: String, val uri: Uri, val mime: String?)

@Composable
fun SearchPanel(state: HomeState, assistant: Assistant) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboardManager.current
    val accent = remember { Appearance.read(Preferences.of(context)).accent }
    var query by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf<Answer?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    val isOpen by remember { derivedStateOf { state.search.value > 0.9f } }

    fun close() {
        keyboard?.hide()
        scope.launch { state.search.animateTo(0f, androidx.compose.animation.core.spring(HomeState.DAMPING, HomeState.STIFFNESS)) }
    }

    fun ask(text: String) {
        if (text.isBlank()) return
        job?.cancel()
        val next = Answer(text.trim())
        answer = next
        if (assistant.status != AssistantStatus.Ready) {
            next.isStreaming = false
            next.error = "Gemini Nano is not ready on this phone yet."
            return
        }
        job = scope.launch {
            var raw = ""
            try {
                assistant.ask(next.query).collect { chunk ->
                    raw += chunk
                    next.absorb(raw)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                next.error = failure.message ?: failure.javaClass.simpleName
            } finally {
                next.isStreaming = false
            }
        }
    }

    LaunchedEffect(isOpen) {
        if (!isOpen) return@LaunchedEffect
        focus.requestFocus()
        keyboard?.show()
        if (assistant.status !is AssistantStatus.Ready && assistant.status !is AssistantStatus.Downloading) assistant.prepare()
    }
    LaunchedEffect(assistant.status) { assistant.warm() }
    DisposableEffect(Unit) {
        onDispose {
            job?.cancel()
            keyboard?.hide()
        }
    }
    LaunchedEffect(query) {
        if (answer?.query != query.trim()) {
            job?.cancel()
            answer = null
        }
        if (Calculator.evaluate(query) == null && looksLikeQuestion(query)) {
            delay(AUTO_ASK)
            ask(query)
        }
    }

    val calculation = remember(query) { Calculator.evaluate(query) }
    val shortcut = remember(query) { quickAction(query) }
    val apps = remember(query, state.catalog.apps) {
        if (query.isBlank()) state.catalog.suggested(APP_LIMIT) else state.catalog.matching(query).take(APP_LIMIT)
    }
    val files by produceState(emptyList<FoundFile>(), query) {
        if (query.trim().length < 2) {
            value = emptyList()
            return@produceState
        }
        delay(FILE_WAIT)
        value = withContext(Dispatchers.IO) { runCatching { findFiles(context, query.trim()) }.getOrDefault(emptyList()) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { close() } }
            .graphicsLayer {
                val progress = state.search.value.coerceIn(0f, 1f)
                alpha = progress
                translationY = (progress - 1f) * FIELD_DROP.toPx()
            }
            .statusBarsPadding()
            .imePadding(),
    ) {
        Spacer(Modifier.height(28.dp))
        Row(
            Modifier
                .padding(horizontal = 18.dp)
                .fillMaxWidth()
                .height(52.dp)
                .glass(SquircleShape(26.dp))
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchGlyph(Palette.textMuted)
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f).padding(start = 12.dp).focusRequester(focus),
                singleLine = true,
                textStyle = type(0.9f, Palette.textBright, Faces.mono),
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { ask(query) }),
                decorationBox = { field ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) BasicText("Search, ask, calculate", style = type(0.9f, Palette.textFaint, Faces.mono))
                        field()
                    }
                },
            )
            if (query.isNotEmpty()) {
                BasicText("×", Modifier.pressable { query = "" }.padding(start = 12.dp), style = type(1.2f, Palette.textMuted, Faces.mono))
            }
        }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            calculation?.let { result ->
                item(key = "calculation") {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .glass(SquircleShape(22.dp))
                            .pressable(pressedScale = 0.98f) { clipboard.setText(AnnotatedString(result)) }
                            .padding(18.dp),
                    ) {
                        BasicText("= $result", style = type(1.9f, Palette.textBright, Faces.turnaround, lineHeight = 1.1f))
                        BasicText("Tap to copy", Modifier.padding(top = 4.dp), style = type(0.62f, Palette.textMuted, Faces.mono))
                    }
                }
            }
            shortcut?.let { action ->
                item(key = "shortcut") { ActionPill(action, accent) { perform(context, state, view, action); close() } }
            }
            if (apps.isNotEmpty()) {
                item(key = "apps") {
                    Column(Modifier.fillMaxWidth().glass(SquircleShape(22.dp)).padding(vertical = 10.dp)) {
                        if (query.isBlank()) SectionLabel("Suggested")
                        apps.chunked(COLUMNS).forEach { row ->
                            Row(Modifier.fillMaxWidth()) {
                                row.forEach { app ->
                                    AppIcon(state, app, Payload.Fresh(app), Modifier.weight(1f).height(92.dp), hasLabel = true, isLiftable = false) {
                                        scope.launch { state.search.snapTo(0f) }
                                    }
                                }
                                repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
            if (query.isNotBlank()) {
                item(key = "answer") { AnswerCard(answer, assistant, accent, onAsk = { ask(query) }, onAction = { perform(context, state, view, it); close() }) }
            }
            if (files.isNotEmpty()) {
                item(key = "files") {
                    Column(Modifier.fillMaxWidth().glass(SquircleShape(22.dp)).padding(vertical = 8.dp)) {
                        SectionLabel("Files")
                        files.forEach { file ->
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .pressable(pressedScale = 0.98f) {
                                        open(context, file)
                                        close()
                                    }
                                    .padding(horizontal = 18.dp, vertical = 8.dp),
                            ) {
                                IconLabel(file.name, Modifier.fillMaxWidth(), leftStyle(0.8f, Palette.textBright), isCentred = false)
                                IconLabel(file.folder, Modifier.fillMaxWidth(), leftStyle(0.62f, Palette.textMuted), isCentred = false)
                            }
                        }
                    }
                }
            }
            if (query.isNotBlank()) {
                item(key = "web") {
                    ActionPill(AssistantAction.Web(query.trim()), Palette.textMuted) { perform(context, state, view, AssistantAction.Web(query.trim())); close() }
                }
            }
        }
    }
}

@Composable
private fun AnswerCard(answer: Answer?, assistant: Assistant, accent: Color, onAsk: () -> Unit, onAction: (AssistantAction) -> Unit) {
    Column(Modifier.fillMaxWidth().glass(SquircleShape(22.dp)).padding(18.dp)) {
        BasicText("VADOS · on device", style = type(0.62f, accent, Faces.mono))
        val status = assistant.status
        when {
            answer != null -> {
                answer.action?.let { action -> ActionPill(action, accent, Modifier.padding(top = 12.dp)) { onAction(action) } }
                if (answer.text.isNotEmpty() || answer.isStreaming) {
                    TypedRun(
                        answer.text,
                        answer.text.length,
                        answer.isStreaming,
                        type(0.85f, Palette.textBody, Faces.mono),
                        Modifier.fillMaxWidth().padding(top = 10.dp),
                    )
                }
                answer.error?.let { BasicText(it, Modifier.padding(top = 10.dp), style = type(0.75f, Palette.danger, Faces.mono)) }
            }
            status is AssistantStatus.Ready -> {
                BasicText("Ask", Modifier.padding(top = 10.dp).pressable(onClick = onAsk), style = type(0.85f, Palette.textBright, Faces.mono))
            }
            status is AssistantStatus.Downloadable -> {
                BasicText("Gemini Nano is not on the phone yet.", Modifier.padding(top = 10.dp), style = type(0.75f, Palette.textMuted, Faces.mono))
                BasicText(
                    "Download",
                    Modifier
                        .padding(top = 10.dp)
                        .glass(SquircleShape(16.dp))
                        .pressable { assistant.download() }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    style = type(0.8f, Palette.textBright, Faces.mono),
                )
            }
            status is AssistantStatus.Downloading -> {
                val megabytes = status.bytes / 1_048_576
                BasicText("Downloading Gemini Nano… $megabytes MB", Modifier.padding(top = 10.dp), style = type(0.75f, Palette.textMuted, Faces.mono))
            }
            status is AssistantStatus.Checking -> {
                BasicText("Waking Gemini Nano…", Modifier.padding(top = 10.dp), style = type(0.75f, Palette.textMuted, Faces.mono))
            }
            status is AssistantStatus.Unavailable -> {
                BasicText("Gemini Nano is not available: AICore has no model for this phone.", Modifier.padding(top = 10.dp), style = type(0.75f, Palette.textMuted, Faces.mono))
            }
            status is AssistantStatus.Failed -> {
                BasicText(status.reason, Modifier.padding(top = 10.dp), style = type(0.75f, Palette.danger, Faces.mono))
            }
        }
    }
}

@Composable
private fun ActionPill(action: AssistantAction, accent: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .glass(SquircleShape(20.dp))
            .pressable(pressedScale = 0.97f, haptic = Haptic.Toggle, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.padding(end = 12.dp).size(8.dp).clip(CircleShape).background(accent))
        IconLabel(action.label, Modifier.weight(1f), leftStyle(0.8f, Palette.textBright), isCentred = false)
    }
}

@Composable
private fun SectionLabel(text: String) {
    BasicText(text, Modifier.padding(start = 18.dp, top = 4.dp, bottom = 6.dp), style = type(0.62f, Palette.textMuted, Faces.mono))
}

@Composable
private fun leftStyle(size: Float, color: Color) = type(size, color, Faces.mono, lineHeight = 1.3f)

private val QUESTION_WORDS = setOf(
    "what", "how", "why", "who", "when", "where", "which", "is", "are", "can", "could", "should", "would", "do", "does",
    "explain", "convert", "translate", "suggest", "recommend", "write", "tell", "give", "define", "set", "remind", "call", "show", "summarise", "summarize",
)

private fun looksLikeQuestion(query: String): Boolean {
    val text = query.trim()
    if (text.endsWith("?")) return true
    val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
    return (words.size >= 3 && words.first().lowercase() in QUESTION_WORDS) || words.size >= 5
}

private val DURATION = Regex("""(\d+)\s*(hours?|hrs?|h|minutes?|mins?|m|seconds?|secs?|s)\b""", RegexOption.IGNORE_CASE)
private val TIME = Regex("""\b(\d{1,2})(?:[:.](\d{2}))?\s*(am|pm)?\b""", RegexOption.IGNORE_CASE)

private fun quickAction(query: String): AssistantAction? {
    val text = query.lowercase()
    if ("timer" in text) {
        val seconds = DURATION.findAll(text).sumOf { match ->
            val amount = match.groupValues[1].toInt()
            when (match.groupValues[2].first()) {
                'h' -> amount * 3600
                'm' -> amount * 60
                else -> amount
            }
        }
        if (seconds > 0) return AssistantAction.Timer(seconds)
    }
    if ("alarm" in text || "wake me" in text) {
        val match = TIME.find(text) ?: return null
        var hour = match.groupValues[1].toInt()
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        when (match.groupValues[3]) {
            "pm" -> if (hour < 12) hour += 12
            "am" -> if (hour == 12) hour = 0
        }
        if (hour in 0..23 && minute in 0..59) return AssistantAction.Alarm(hour, minute)
    }
    return null
}

private fun perform(context: Context, state: HomeState, view: View, action: AssistantAction) {
    Haptics.play(Haptic.Toggle)
    val intent = when (action) {
        is AssistantAction.Timer -> Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, action.seconds)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        is AssistantAction.Alarm -> Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, action.hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, action.minute)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        is AssistantAction.Open -> {
            state.catalog.byLabel(action.app)?.let { app ->
                state.catalog.launch(app, view, android.graphics.Rect(view.width / 2, view.height / 2, view.width / 2 + 1, view.height / 2 + 1))
            }
            return
        }
        is AssistantAction.Call -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:${action.number}"))
        is AssistantAction.Web -> Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, action.terms)
        is AssistantAction.Place -> Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(action.place)}"))
    }
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private fun findFiles(context: Context, query: String): List<FoundFile> {
    val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
    val escaped = query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
    val arguments = Bundle().apply {
        putString(ContentResolver.QUERY_ARG_SQL_SELECTION, "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ? ESCAPE '\\' AND ${MediaStore.Files.FileColumns.MIME_TYPE} IS NOT NULL")
        putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf("%$escaped%"))
        putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(MediaStore.Files.FileColumns.DATE_MODIFIED))
        putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
        putInt(ContentResolver.QUERY_ARG_LIMIT, FILE_LIMIT)
    }
    val projection = arrayOf(
        MediaStore.Files.FileColumns._ID,
        MediaStore.Files.FileColumns.DISPLAY_NAME,
        MediaStore.Files.FileColumns.MIME_TYPE,
        MediaStore.Files.FileColumns.RELATIVE_PATH,
    )
    return context.contentResolver.query(collection, projection, arguments, null)?.use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(FoundFile(cursor.getString(1), cursor.getString(3).orEmpty().trimEnd('/'), ContentUris.withAppendedId(collection, cursor.getLong(0)), cursor.getString(2)))
            }
        }
    }.orEmpty()
}

private fun open(context: Context, file: FoundFile) {
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(file.uri, file.mime)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(Intent.createChooser(intent, file.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
