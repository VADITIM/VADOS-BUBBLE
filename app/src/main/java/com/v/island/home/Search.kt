package com.v.island.home

import android.app.Activity
import android.app.SearchManager
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.speech.RecognizerIntent
import android.view.View
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.MutableFloatState
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.State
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlin.math.roundToInt
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import android.os.SystemClock
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.v.island.Preferences
import com.v.island.bubble.Appearance
import com.v.island.bubble.Island
import com.v.island.bubble.ScrambleText
import com.v.island.bubble.scrambleDuration
import com.v.island.bubble.type
import com.v.island.vas.Curves
import com.v.island.vas.Durations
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
import kotlin.random.Random
import kotlinx.coroutines.withContext
import kotlin.math.max

private const val FILE_WAIT = 220L
private const val FILE_LIMIT = 6
private const val APP_LIMIT = 8
private const val FOUND_LIMIT = 5
private const val PLACEHOLDER_TURN = 2_200L
private val HANDLE_HEIGHT = 30.dp
private const val CHROME_FROM = 0.85f
private const val FIELD_FROM = 0.5f
private const val CONTENT_FROM = 0.45f
private const val FIELD_TO = 0.9f
private const val MORE_SHARE = 0.35f
private val DOCK_GAP = HomeState.FIELD_GAP.dp
private val ORB_SIZE = 150.dp
private val ANSWER_HEIGHT = 320.dp
private val CHAT_HEADER = 28.dp
private val ORB_TOP = 16.dp
private const val MESSAGE_SHARE = 0.9f
private val MESSAGE_CORNER = 18.dp
private val MESSAGE_TAIL = 5.dp
private val MESSAGE_GAP = 10.dp
private val MESSAGE_PADDING_X = 14.dp
private val MESSAGE_PADDING_Y = 9.dp
private const val WAVE_FADE = 320L
private const val WAVE_STEP = 10L
private const val WAVE_LAG = 400L
private const val SEND_KICK = 360
private val SEND_KICK_REACH = 5.dp
private const val SEND_FLIGHT_DAMPING = 0.62f
private const val SEND_FLIGHT_STIFFNESS = 260f
private const val QUERY_TINT = 0.14f
private const val NOTE_ALPHA = 0.7f
private val ORB_GAP = 6.dp
private const val NOTE = "AI can make mistakes."
private val CHAT_FADE = 18.dp
private const val ORB_LEAVE = ORB_LEAVE_MILLISECONDS
private const val CHAT_SHARE = 0.35f
private const val CHAT_GONE = 0.3f
private val MORE_TRAVEL = 360.dp
private val PLACEHOLDER_SHIFT = 2.dp
private const val ASK = "Ask"
private val PLACEHOLDERS = listOf("Search", "Launch", "Ask")

class Answer(val query: String) {
    var text by mutableStateOf("")
    var action by mutableStateOf<AssistantAction?>(null)
    var isStreaming by mutableStateOf(true)
    var error by mutableStateOf<String?>(null)
    var checking by mutableStateOf<String?>(null)
    val checks = mutableStateListOf<String>()
    var origin: Offset? = null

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

private sealed interface Found {
    val key: String

    class Shortcut(val action: AssistantAction) : Found {
        override val key get() = "shortcut"
    }

    class Sum(val result: String) : Found {
        override val key get() = "sum"
    }

    class Application(val app: App) : Found {
        override val key get() = app.key
    }

    class Document(val file: FoundFile) : Found {
        override val key get() = file.uri.toString()
    }
}

@Composable
fun SearchPanel(state: HomeState, assistant: Assistant) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val accent = remember { Appearance.read(Preferences.of(context)).accent }
    var query by remember { mutableStateOf("") }
    val fieldOrigin = remember { arrayOf(Offset.Zero) }
    val sendKick = remember { Animatable(0f) }
    var job by remember { mutableStateOf<Job?>(null) }
    val more = remember { Animatable(0f) }
    val expand = remember { Animatable(0f) }
    val chatFade = remember { Animatable(1f) }
    val travel = remember { floatArrayOf(1f) }
    val isOpen by remember { derivedStateOf { state.search.value > 0.9f } }
    val isMoreShown by remember { derivedStateOf { more.value > 0.02f } }
    val listen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { query = it }
    }

    fun close() {
        keyboard?.hide()
        state.closeSearch()
    }

    fun showMore(isShown: Boolean) {
        scope.launch { more.animateTo(if (isShown) 1f else 0f, spring(HomeState.DAMPING, HomeState.STIFFNESS)) }
    }

    /* A new chat or a model switch cleared the lines at once, so the card dropped to its bare height in one frame; the lines fade out first, the card then shrinks on its own spring, and the empty chat fades in. */
    fun startOver(isShrinking: Boolean, change: () -> Unit) {
        job?.cancel()
        scope.launch {
            chatFade.animateTo(0f, tween(Durations.POP_OUT))
            change()
            if (isShrinking) launch { expand.animateTo(0f, spring(HomeState.DAMPING, HomeState.STIFFNESS)) }
            chatFade.animateTo(1f, tween(Durations.CONTENT_DROP))
        }
    }

    fun ask(text: String) {
        if (text.isBlank()) return
        job?.cancel()
        val next = Answer(text.trim())
        next.origin = fieldOrigin[0]
        assistant.startChat(next)
        query = ""
        showMore(false)
        keyboard?.hide()
        focusManager.clearFocus()
        scope.launch {
            sendKick.snapTo(0f)
            sendKick.animateTo(1f, tween(SEND_KICK))
        }
        if (assistant.status !is AssistantStatus.Ready && assistant.status !is AssistantStatus.Asleep && assistant.status !is AssistantStatus.Loading) {
            next.isStreaming = false
            next.error = "${assistant.model.title} is not ready yet."
            return
        }
        job = scope.launch {
            var raw = ""
            try {
                assistant.ask(next.query).collect { step ->
                    when (step) {
                        is AssistantStep.Piece -> {
                            raw += step.text
                            next.absorb(raw)
                        }
                        is AssistantStep.Checking -> next.checking = step.name
                        is AssistantStep.Checked -> {
                            next.checking = null
                            next.checks.add(step.label)
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                next.error = failure.message ?: failure.javaClass.simpleName
            } finally {
                next.checking = null
                next.isStreaming = false
            }
        }
    }

    LaunchedEffect(isOpen) {
        if (!isOpen) return@LaunchedEffect
        focus.requestFocus()
        keyboard?.show()
    }
    DisposableEffect(isOpen) {
        if (isOpen) assistant.open()
        onDispose {
            job?.cancel()
            assistant.close()
            keyboard?.hide()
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
    var filter by remember { mutableStateOf(SearchFilter.All) }
    val found = if (query.isBlank()) emptyList() else buildList {
        if (filter == SearchFilter.All) {
            shortcut?.let { add(Found.Shortcut(it)) }
            calculation?.let { add(Found.Sum(it)) }
        }
        if (filter != SearchFilter.Files) apps.forEach { add(Found.Application(it)) }
        if (filter != SearchFilter.Apps) files.forEach { add(Found.Document(it)) }
    }.take(FOUND_LIMIT)
    /* Clearing the query emptied the found row before its exit ran, so the field dropped to its bare height at once instead of shrinking; the row keeps its last items while it leaves. */
    var leaving by remember { mutableStateOf(emptyList<Found>()) }
    if (found.isNotEmpty()) leaving = found
    val shownFound = found.ifEmpty { leaving }
    val isChatting = assistant.isChatting
    /* The docked chat held the field above the keyboard while search closed, so a pull up shrank it in place instead of carrying it back into the pill; the chat and the dock leave as soon as search starts closing. */
    val isChatShown = isChatting && isOpen
    /* The chat shrank on a spring of its own while the field became the Now pill, so it hung out of the pill and was gone before the pill landed; it collapses with the close itself, and the next pull down opens search rather than the chat. */
    var isChatLeaving by remember { mutableStateOf(false) }
    val isShown by remember { derivedStateOf { state.search.value > 0f } }
    SideEffect { state.isChatOpen = isChatShown || isChatLeaving }
    LaunchedEffect(isOpen, isShown) {
        if (!isOpen && assistant.isChatting) {
            isChatLeaving = true
            assistant.isChatting = false
        }
        if (isOpen || !isShown) {
            isChatLeaving = false
            if (!assistant.isChatting) expand.snapTo(0f)
        }
    }
    val orbState = when {
        assistant.status is AssistantStatus.Loading -> OrbState.Starting
        assistant.chat.lastOrNull()?.checking != null -> OrbState.Checking
        assistant.chat.lastOrNull()?.isStreaming == true -> OrbState.Thinking
        else -> OrbState.Off
    }
    val orbPresence by animateFloatAsState(if (isChatShown) 1f else 0f, tween(ORB_LEAVE), label = "orbPresence")
    val ime = WindowInsets.ime
    val bars = WindowInsets.navigationBars
    val top = WindowInsets.statusBars
    val panelTop = remember { mutableFloatStateOf(0f) }
    val heldOrbTop = remember { floatArrayOf(0f) }

    fun openFound(item: Found, bounds: Rect?) {
        when (item) {
            is Found.Shortcut -> {
                perform(context, state, view, item.action)
                close()
            }
            is Found.Sum -> {
                Haptics.play(Haptic.Toggle)
                clipboard.setText(AnnotatedString(item.result))
            }
            is Found.Application -> {
                val icon = bounds ?: Rect(view.width / 2f, view.height / 2f, view.width / 2f + 1f, view.height / 2f + 1f)
                state.catalog.launch(item.app, view, android.graphics.Rect(icon.left.toInt(), icon.top.toInt(), icon.right.toInt(), icon.bottom.toInt()))
                scope.launch { state.search.snapTo(0f) }
            }
            is Found.Document -> {
                open(context, item.file)
                close()
            }
        }
    }

    fun submit() {
        val first = found.firstOrNull()
        when {
            isChatting -> ask(query)
            query.trimEnd().endsWith("?") && assistant.status != AssistantStatus.Off -> ask(query)
            first != null -> openFound(first, null)
            query.isBlank() -> Unit
            assistant.status != AssistantStatus.Off -> ask(query)
            else -> {
                perform(context, state, view, AssistantAction.Web(query.trim()))
                close()
            }
        }
    }

    fun chrome(): Float = ((state.search.value - CHROME_FROM) / (1f - CHROME_FROM)).coerceIn(0f, 1f)
    fun fieldShown(): Float = ((state.search.value - FIELD_FROM) / (FIELD_TO - FIELD_FROM)).coerceIn(0f, 1f)
    val fill = remember { Appearance.read(Preferences.of(context)).pillFill }
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { close() } },
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val tall = panelTop.floatValue.roundToInt().coerceAtLeast(0)
                    val placeable = measurable.measure(constraints.copy(minHeight = tall, maxHeight = tall))
                    layout(placeable.width, tall) { placeable.place(0, 0) }
                }
                .graphicsLayer { alpha = chrome() }
                .statusBarsPadding(),
        ) {
            if (isMoreShown) {
                LazyColumn(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = more.value.coerceIn(0f, 1f)
                            translationY = (1f - more.value) * 60.dp.toPx()
                        },
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 40.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Bottom),
                ) {
                    if (query.isBlank() && apps.isNotEmpty()) {
                        item(key = "suggested") {
                            Column(Modifier.fillMaxWidth().glass(SquircleShape(22.dp)).padding(vertical = 10.dp)) {
                                SectionLabel("Suggested")
                                apps.chunked(4).forEach { row ->
                                    Row(Modifier.fillMaxWidth()) {
                                        row.forEach { app ->
                                            AppIcon(state, app, Payload.Fresh(app), Modifier.weight(1f).height(92.dp), hasLabel = true, isLiftable = false) {
                                                scope.launch { state.search.snapTo(0f) }
                                            }
                                        }
                                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }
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
                    if (query.isNotBlank() && !isChatting && assistant.status != AssistantStatus.Off) {
                        item(key = "answer") { AnswerCard(assistant, accent, onAsk = { ask(query) }) }
                    }
                }
            }
        }
        Column(Modifier.morphing(state, panelTop)) {
            if (!isChatShown) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(HANDLE_HEIGHT)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onVerticalDrag = { change, amount ->
                                    change.consume()
                                    scope.launch { more.snapTo((more.value - amount / MORE_TRAVEL.toPx()).coerceIn(0f, 1f)) }
                                },
                                onDragEnd = { showMore(more.value > MORE_SHARE) },
                                onDragCancel = { showMore(more.value > MORE_SHARE) },
                            )
                        }
                        .pointerInput(Unit) { detectTapGestures { showMore(more.value < 0.5f) } },
                )
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        shape = RoundedCornerShape(Island.now.homeMorphCorner(state.search.value).dp)
                        clip = true
                    }
                    .drawBehind {
                        val shown = fieldShown()
                        drawRect(fill.copy(alpha = fill.alpha * shown))
                        val corner = Island.now.homeMorphCorner(state.search.value).dp.toPx()
                        val hairline = 1.dp.toPx()
                        drawRoundRect(
                            Palette.border.copy(alpha = Palette.border.alpha * shown),
                            Offset(hairline / 2f, hairline / 2f), androidx.compose.ui.geometry.Size(size.width - hairline, size.height - hairline),
                            androidx.compose.ui.geometry.CornerRadius(corner), style = Stroke(hairline),
                        )
                    }
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                AnimatedVisibility(
                    isChatShown || isChatLeaving,
                    enter = fadeIn(tween(Durations.CONTENT_DROP)) + expandVertically(spring(HomeState.DAMPING, HomeState.STIFFNESS), expandFrom = Alignment.Bottom),
                    exit = fadeOut(tween(Durations.POP_OUT)) + shrinkVertically(spring(HomeState.DAMPING, HomeState.STIFFNESS), shrinkTowards = Alignment.Bottom),
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .layout { measurable, constraints ->
                                val wide = (Island.now.homeMorph(1f).width * density).roundToInt().coerceAtMost(constraints.maxWidth)
                                val placeable = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
                                val tall = (placeable.height * chatLeave(state.search.value)).roundToInt()
                                layout(constraints.maxWidth, tall) { placeable.place((constraints.maxWidth - wide) / 2, tall - placeable.height) }
                            }
                            .graphicsLayer { alpha = chatLeave(state.search.value) },
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(CHAT_HEADER)
                                .pointerInput(Unit) {
                                    var from = 0f
                                    detectVerticalDragGestures(
                                        onDragStart = { from = expand.value },
                                        onVerticalDrag = { change, amount ->
                                            change.consume()
                                            scope.launch { expand.snapTo((expand.value - amount / travel[0]).coerceIn(0f, 1f)) }
                                        },
                                        onDragEnd = {
                                            val isExpanded = if (from < 0.5f) expand.value > CHAT_SHARE else expand.value > 1f - CHAT_SHARE
                                            scope.launch { expand.animateTo(if (isExpanded) 1f else 0f, spring(HomeState.DAMPING, HomeState.STIFFNESS)) }
                                        },
                                    )
                                },
                        ) {
                            Box(Modifier.align(Alignment.TopCenter).size(36.dp, 3.dp).clip(CircleShape).background(Color.White))
                            Row(Modifier.fillMaxSize().padding(start = 18.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) {
                                Row(
                                    Modifier.pressable(pressedScale = 0.9f, haptic = Haptic.Toggle) { startOver(isShrinking = false) { assistant.switchModel() } },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SwitchGlyph(accent, Modifier.padding(end = 6.dp).size(13.dp, 10.dp))
                                    BasicText(assistant.model.title, style = type(0.62f, accent, Faces.mono))
                                }
                            }
                            BasicText(
                                "+",
                                Modifier
                                    .pressable(haptic = Haptic.Toggle) { startOver(isShrinking = true) { assistant.newChat() } }
                                    .padding(horizontal = 12.dp),
                                style = type(1.2f, Palette.textBright, Faces.mono),
                            )
                            }
                        }
                        ChatBody(assistant, accent, expand, chatFade, travel, ime, bars, top, { scope.launch { expand.animateTo(1f, spring(HomeState.DAMPING, HomeState.STIFFNESS)) } }) { perform(context, state, view, it); close() }
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .layout { measurable, constraints ->
                            val tall = (Island.now.homeMorph(state.search.value).height * density).roundToInt().coerceAtLeast(1)
                            val placeable = measurable.measure(constraints.copy(minHeight = tall, maxHeight = tall))
                            layout(placeable.width, tall) { placeable.place(0, 0) }
                        }
                        .graphicsLayer { alpha = ((state.search.value - CONTENT_FROM) / (FIELD_TO - CONTENT_FROM)).coerceIn(0f, 1f) }
                        .padding(start = 12.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .pressable(pressedScale = 0.85f, haptic = Haptic.Toggle) {
                                if (assistant.status != AssistantStatus.Off) assistant.isChatting = !isChatting
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isChatting) AskGlyph(accent) else SearchGlyph(Palette.textMuted)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.weight(1f).padding(start = 12.dp).focusRequester(focus).onGloballyPositioned { fieldOrigin[0] = it.positionInRoot() },
                        singleLine = true,
                        textStyle = type(0.9f, Palette.textBright, Faces.mono),
                        cursorBrush = SolidColor(accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { submit() }),
                        decorationBox = { field ->
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                Placeholder(isChatting, query.isNotEmpty())
                                field()
                            }
                        },
                    )
                    AnimatedVisibility(
                        query.isNotEmpty() && !isChatting,
                        enter = fadeIn(tween(Durations.CONTENT_DROP)) + scaleIn(spring(HomeState.DAMPING, HomeState.STIFFNESS), initialScale = 0.4f) + expandHorizontally(spring(HomeState.DAMPING, HomeState.STIFFNESS)),
                        exit = fadeOut(tween(Durations.POP_OUT)) + scaleOut(spring(HomeState.DAMPING, HomeState.STIFFNESS), targetScale = 0.4f) + shrinkHorizontally(spring(HomeState.DAMPING, HomeState.STIFFNESS)),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilterChip("APPS", filter == SearchFilter.Apps, accent) { filter = if (filter == SearchFilter.Apps) SearchFilter.All else SearchFilter.Apps }
                            FilterChip("FILES", filter == SearchFilter.Files, accent) { filter = if (filter == SearchFilter.Files) SearchFilter.All else SearchFilter.Files }
                        }
                    }
                    if (query.isNotEmpty()) {
                        BasicText("×", Modifier.pressable { query = "" }.padding(horizontal = 10.dp), style = type(1.2f, Palette.textMuted, Faces.mono))
                    }
                    MicGlyph(
                        Palette.textBright,
                        Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .pressable(pressedScale = 0.85f, haptic = Haptic.Expand) {
                                runCatching {
                                    listen.launch(
                                        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM),
                                    )
                                }
                            },
                    )
                    AnimatedVisibility(
                        isChatting && query.isNotBlank(),
                        enter = fadeIn(tween(Durations.CONTENT_DROP)) + scaleIn(spring(HomeState.DAMPING, HomeState.STIFFNESS), initialScale = 0.4f) + expandHorizontally(spring(HomeState.DAMPING, HomeState.STIFFNESS), clip = false),
                        exit = fadeOut(tween(Durations.POP_OUT)) + scaleOut(spring(HomeState.DAMPING, HomeState.STIFFNESS), targetScale = 0.4f) + shrinkHorizontally(spring(HomeState.DAMPING, HomeState.STIFFNESS), clip = false),
                    ) {
                        SendGlyph(
                            accent,
                            Modifier
                                .padding(start = 4.dp)
                                .graphicsLayer {
                                    val kick = kotlin.math.sin(sendKick.value * kotlin.math.PI.toFloat())
                                    translationY = -kick * SEND_KICK_REACH.toPx()
                                    scaleX = 1f + 0.12f * kick
                                    scaleY = 1f + 0.12f * kick
                                }
                                .size(34.dp)
                                .clip(CircleShape)
                                .pressable(pressedScale = 0.85f, haptic = Haptic.Expand) { submit() },
                        )
                    }
                }
                AnimatedVisibility(
                    found.isNotEmpty() && !isChatting,
                    enter = fadeIn(tween(Durations.CONTENT_DROP)) + expandVertically(spring(HomeState.DAMPING, HomeState.STIFFNESS)),
                    exit = fadeOut(tween(Durations.POP_OUT)) + shrinkVertically(spring(HomeState.DAMPING, HomeState.STIFFNESS)),
                ) {
                    /* Closing with apps found kept the row at its full height while the field narrowed into the pill, so the icons crushed into each other and stood out of it; the row keeps the field's open width and folds away with the close, as the chat does. */
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .layout { measurable, constraints ->
                                val wide = (Island.now.homeMorph(1f).width * density).roundToInt().coerceAtMost(constraints.maxWidth)
                                val placeable = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
                                val tall = (placeable.height * chatLeave(state.search.value)).roundToInt()
                                layout(constraints.maxWidth, tall) { placeable.place((constraints.maxWidth - wide) / 2, 0) }
                            }
                            .graphicsLayer { alpha = chatLeave(state.search.value) }
                            .padding(start = 8.dp, end = 8.dp, bottom = 10.dp),
                    ) {
                        shownFound.forEachIndexed { index, item ->
                            key(index) { FoundItem(state, item, accent, index == 0, Modifier.weight(1f)) { bounds -> openFound(item, bounds) } }
                        }
                        repeat(FOUND_LIMIT - shownFound.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            /* The note took a row of its own and pushed the field up; it takes no room and stands in the gap under the field. */
            AnimatedVisibility(isChatShown, enter = fadeIn(tween(Durations.CONTENT_DROP)), exit = fadeOut(tween(Durations.POP_OUT))) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints.copy(minHeight = 0))
                            layout(placeable.width, 0) { placeable.place(0, (DOCK_GAP.roundToPx() - placeable.height) / 2) }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(NOTE, style = type(0.48f, Palette.textMuted.copy(alpha = Palette.textMuted.alpha * NOTE_ALPHA), Faces.mono))
                }
            }
        }
        /* The orb rode inside the chat card and jumped as it grew, and shrank with the keyboard; it keeps one size and stands ORB_GAP above the chat's top edge, which reaches the frame's top only at full height. It followed the collapsing chat down as it left, so it is held where it stood once the chat is closing. */
        if (orbPresence > 0f) {
            Box(
                Modifier.layout { measurable, constraints ->
                    val frame = chatFrame(constraints.maxHeight, ime, bars, top)
                    val side = frame.orbSize.roundToInt()
                    val placeable = measurable.measure(Constraints.fixed(side, side))
                    if (isChatShown) heldOrbTop[0] = maxOf(panelTop.floatValue - ORB_GAP.toPx() - side, frame.orbCentre - side / 2f)
                    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place((constraints.maxWidth - side) / 2, heldOrbTop[0].roundToInt()) }
                },
            ) {
                Orb(accent, orbState, isChatShown, { panelTop.floatValue - heldOrbTop[0] }, Modifier.fillMaxSize())
                OrbLabel(orbState, isChatShown, Modifier.align(Alignment.TopCenter).layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    layout(placeable.width, placeable.height) { placeable.place(0, -placeable.height) }
                })
            }
        }
    }
}

private fun chatLeave(search: Float): Float {
    val share = ((search - CHAT_GONE) / (1f - CHAT_GONE)).coerceIn(0f, 1f)
    return share * share * (3f - 2f * share)
}

/* Dragging measured the chat against a height the keyboard could shrink to a pixel, so the card jumped between rest and full; the card, its drag and the orb are measured from one frame. */
private class ChatFrame(val fullTop: Float, val bottom: Float, val orbCentre: Float, val orbSize: Float)

private fun Density.chatFrame(screen: Int, ime: WindowInsets, bars: WindowInsets, top: WindowInsets): ChatFrame {
    val bottom = screen - maxOf(ime.getBottom(this), bars.getBottom(this)) - DOCK_GAP.toPx() - Island.now.homeMorph(1f).height * density
    val orbSize = ORB_SIZE.toPx()
    val orbTop = top.getTop(this) + ORB_TOP.toPx()
    return ChatFrame(orbTop + orbSize + ORB_GAP.toPx(), bottom, orbTop + orbSize / 2f, orbSize)
}

private class ChatCut(val window: Int, val travel: Float, val reach: Int)

private fun Density.chatCut(frame: ChatFrame, content: Int, expand: Float): ChatCut {
    val full = (frame.bottom - frame.fullTop - CHAT_HEADER.toPx()).coerceAtLeast(1f)
    val rest = minOf(content.toFloat(), ANSWER_HEIGHT.toPx(), full)
    val window = (rest + (full - rest) * expand).roundToInt()
    return ChatCut(window, (full - rest).coerceAtLeast(1f), (content - window).coerceAtLeast(0))
}

/* The field is the Now pill pulled up and widened: it is laid out in the box the pill is drawn in for the same pull, so the two never part. */
private fun Modifier.morphing(state: HomeState, panelTop: MutableFloatState): Modifier = layout { measurable, constraints ->
    val box = Island.now.homeMorph(state.search.value)
    val wide = (box.width * density).roundToInt().coerceAtLeast(1)
    val placeable = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide, minHeight = 0))
    val top = (box.bottom * density).roundToInt() - placeable.height
    layout(constraints.maxWidth, constraints.maxHeight) {
        panelTop.floatValue = top.toFloat()
        placeable.place((box.left * density).roundToInt(), top)
    }
}

/* The placeholder stood at the field's left edge and crossfaded; it is centred on the pill, and each word types itself back out from its end before the next types in. */
@Composable
private fun Placeholder(isAsking: Boolean, isHidden: Boolean) {
    var turn by remember { mutableStateOf(0) }
    LaunchedEffect(isAsking, isHidden) {
        while (!isAsking && !isHidden) {
            delay(PLACEHOLDER_TURN)
            turn = (turn + 1) % PLACEHOLDERS.size
        }
    }
    val target = if (isAsking) ASK else PLACEHOLDERS[turn]
    var shown by remember { mutableStateOf(target) }
    var isAway by remember { mutableStateOf(false) }
    LaunchedEffect(target) {
        if (target == shown) return@LaunchedEffect
        isAway = true
        delay(scrambleDuration(shown.length))
        shown = target
        isAway = false
    }
    ScrambleText(shown, type(0.9f, Palette.textFaint, Faces.mono), 0, Modifier.fillMaxWidth().padding(end = PLACEHOLDER_SHIFT), alignment = Alignment.CenterHorizontally, isAway = isAway || isHidden, isAwayFromEnd = true)
}

@Composable
private fun OrbLabel(orbState: OrbState, isShown: Boolean, modifier: Modifier) {
    var shown by remember { mutableStateOf(orbState.label) }
    var isAway by remember { mutableStateOf(false) }
    LaunchedEffect(orbState) {
        if (orbState.label == shown) return@LaunchedEffect
        isAway = true
        delay(scrambleDuration(shown.length))
        shown = orbState.label
        isAway = false
    }
    ScrambleText(shown, type(0.6f, Palette.textMuted, Faces.clashSemibold), 0, modifier.fillMaxWidth(), alignment = Alignment.CenterHorizontally, isAway = isAway || shown.isEmpty() || !isShown, isAwayFromEnd = true)
}

@Composable
private fun FoundItem(state: HomeState, item: Found, accent: Color, isFirst: Boolean, modifier: Modifier, onOpen: (Rect) -> Unit) {
    val bounds = remember { arrayOf(Rect.Zero) }
    val entrance = remember { Animatable(0f) }
    val turn = remember(item.key) { (if (Random.nextBoolean()) 1f else -1f) * Random.nextDouble(FOUND_TURN_LEAST, FOUND_TURN_MOST).toFloat() }
    LaunchedEffect(item.key) {
        entrance.snapTo(0f)
        entrance.animateTo(1f, spring(FOUND_POP_DAMPING, FOUND_POP_STIFFNESS))
    }
    Column(
        modifier
            .graphicsLayer {
                val share = entrance.value
                scaleX = 0.4f + 0.6f * share
                scaleY = 0.4f + 0.6f * share
                rotationZ = turn * (1f - share)
                alpha = share.coerceIn(0f, 1f)
            }
            .onGloballyPositioned { bounds[0] = it.boundsInRoot() }
            .pressable(pressedScale = 0.9f) { onOpen(bounds[0]) }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val ring = if (isFirst) Modifier.border(1.5.dp, accent.copy(alpha = 0.8f), SquircleShape(15.dp)) else Modifier
        Box(Modifier.size(48.dp).then(ring).padding(3.dp), contentAlignment = Alignment.Center) {
            when (item) {
                is Found.Application -> Image(item.app.icon, null, Modifier.fillMaxSize())
                is Found.Document -> Chip(item.file.name.substringAfterLast('.', "file").take(4).uppercase(), Palette.textMuted)
                is Found.Sum -> Chip("=", Palette.textBright)
                is Found.Shortcut -> Box(Modifier.fillMaxSize().clip(SquircleShape(12.dp)).background(Palette.sunken), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(accent))
                }
            }
        }
        val label = when (item) {
            is Found.Application -> item.app.label
            is Found.Document -> item.file.name
            is Found.Sum -> item.result
            is Found.Shortcut -> item.action.label
        }
        FoundLabel(label, Modifier.fillMaxWidth().padding(top = 4.dp, start = 2.dp, end = 2.dp))
    }
}

@Composable
private fun FoundLabel(label: String, modifier: Modifier) {
    var shown by remember { mutableStateOf(label) }
    var isAway by remember { mutableStateOf(false) }
    LaunchedEffect(label) {
        if (label == shown) return@LaunchedEffect
        isAway = true
        delay(scrambleDuration(shown.length, LABEL_PACE))
        shown = label
        isAway = false
    }
    ScrambleText(shown, labelStyle(size = 0.58f), 0, modifier, alignment = Alignment.CenterHorizontally, isAway = isAway, isAwayFromEnd = true, pace = LABEL_PACE)
}

private enum class SearchFilter { All, Apps, Files }

@Composable
private fun FilterChip(text: String, isOn: Boolean, accent: Color, onTap: () -> Unit) {
    val tint by animateColorAsState(if (isOn) accent.copy(alpha = 0.3f) else Palette.sunken, tween(Durations.CONTENT_DROP), label = "filterTint")
    Box(
        Modifier
            .clip(CircleShape)
            .background(tint)
            .pressable(pressedScale = 0.85f, haptic = Haptic.Toggle, onClick = onTap)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text, style = type(0.55f, if (isOn) Palette.textBright else Palette.textMuted, Faces.mono))
    }
}

@Composable
private fun Chip(text: String, color: Color) {
    Box(Modifier.fillMaxSize().clip(SquircleShape(12.dp)).background(Palette.sunken), contentAlignment = Alignment.Center) {
        BasicText(text, style = type(0.62f, color, Faces.mono))
    }
}

@Composable
private fun AskGlyph(color: Color) {
    Canvas(Modifier.size(18.dp)) {
        val centre = Offset(size.width / 2f, size.height / 2f)
        val ring = size.minDimension * 0.4f
        val dot = 1.4.dp.toPx()
        drawCircle(color, dot * 1.3f, centre)
        repeat(8) { index ->
            val angle = index * PI_QUARTER
            drawCircle(color, dot, Offset(centre.x + kotlin.math.cos(angle) * ring, centre.y + kotlin.math.sin(angle) * ring))
        }
    }
}

private const val PI_QUARTER = (kotlin.math.PI / 4).toFloat()

@Composable
private fun SendGlyph(color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val stroke = 2.dp.toPx()
        val centre = Offset(size.width / 2f, size.height / 2f)
        val reach = 6.dp.toPx()
        drawCircle(color, size.minDimension / 2f, centre)
        drawLine(Color.Black, Offset(centre.x, centre.y + reach), Offset(centre.x, centre.y - reach), stroke, StrokeCap.Round)
        drawLine(Color.Black, Offset(centre.x - reach * 0.75f, centre.y - reach * 0.25f), Offset(centre.x, centre.y - reach), stroke, StrokeCap.Round)
        drawLine(Color.Black, Offset(centre.x + reach * 0.75f, centre.y - reach * 0.25f), Offset(centre.x, centre.y - reach), stroke, StrokeCap.Round)
    }
}

/* The ⇄ character sat on its own line box at a larger size, so centring the boxes left the arrows below the title; it is drawn at the title's height and centres on it. */
@Composable
private fun SwitchGlyph(color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val stroke = 1.4.dp.toPx()
        val head = size.height * 0.3f
        val upper = size.height * 0.25f
        val lower = size.height * 0.75f
        drawLine(color, Offset(0f, upper), Offset(size.width, upper), stroke, StrokeCap.Round)
        drawLine(color, Offset(size.width - head, upper - head), Offset(size.width, upper), stroke, StrokeCap.Round)
        drawLine(color, Offset(0f, lower), Offset(size.width, lower), stroke, StrokeCap.Round)
        drawLine(color, Offset(head, lower + head), Offset(0f, lower), stroke, StrokeCap.Round)
    }
}

@Composable
private fun MicGlyph(color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val stroke = 1.6.dp.toPx()
        val width = 6.dp.toPx()
        val height = 10.dp.toPx()
        val top = size.height / 2f - 8.dp.toPx()
        val centreX = size.width / 2f
        drawRoundRect(color, Offset(centreX - width / 2f, top), androidx.compose.ui.geometry.Size(width, height), androidx.compose.ui.geometry.CornerRadius(width / 2f), style = Stroke(stroke))
        drawArc(color, 0f, 180f, false, Offset(centreX - 6.dp.toPx(), top + 2.dp.toPx()), androidx.compose.ui.geometry.Size(12.dp.toPx(), 12.dp.toPx()), style = Stroke(stroke, cap = StrokeCap.Round))
        drawLine(color, Offset(centreX, top + 14.dp.toPx()), Offset(centreX, top + 17.dp.toPx()), stroke, StrokeCap.Round)
    }
}

@Composable
private fun AnswerCard(assistant: Assistant, accent: Color, onAsk: () -> Unit) {
    Column(Modifier.fillMaxWidth().glass(SquircleShape(22.dp)).padding(18.dp)) {
        BasicText("VADOS · ${assistant.model.title}", style = type(0.62f, accent, Faces.mono))
        val status = assistant.status
        when (status) {
            is AssistantStatus.Ready, is AssistantStatus.Asleep -> {
                BasicText("Ask", Modifier.padding(top = 10.dp).pressable(onClick = onAsk), style = type(0.85f, Palette.textBright, Faces.mono))
            }
            is AssistantStatus.Missing -> {
                BasicText("${assistant.model.title} is not on the phone yet: ${assistant.model.size}, over Wi-Fi.", Modifier.padding(top = 10.dp), style = type(0.75f, Palette.textMuted, Faces.mono))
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
            is AssistantStatus.Downloading -> {
                val share = if (status.total > 0) " · ${status.bytes * 100 / status.total}%" else ""
                BasicText("Downloading ${assistant.model.title}… ${status.bytes / 1_048_576} MB$share", Modifier.padding(top = 10.dp), style = type(0.75f, Palette.textMuted, Faces.mono))
            }
            is AssistantStatus.Loading -> {
                BasicText("Loading ${assistant.model.title}…", Modifier.padding(top = 10.dp), style = type(0.75f, Palette.textMuted, Faces.mono))
            }
            is AssistantStatus.Failed -> {
                BasicText(status.reason, Modifier.padding(top = 10.dp), style = type(0.75f, Palette.danger, Faces.mono))
            }
            is AssistantStatus.Off -> Unit
        }
    }
}

/* The answer opened in the list above the field, so a question asked with Enter landed out of sight under the handle; the field itself grows upwards into the chat and docks above the keyboard, or at the bottom without one. */
@Composable
private fun ChatBody(assistant: Assistant, accent: Color, expand: Animatable<Float, *>, fade: Animatable<Float, *>, travel: FloatArray, ime: WindowInsets, bars: WindowInsets, top: WindowInsets, onEnlarge: () -> Unit, onAction: (AssistantAction) -> Unit) {
    var offset by remember { mutableFloatStateOf(0f) }
    var measured by remember { mutableIntStateOf(-1) }
    val content = remember { Animatable(-1f) }
    LaunchedEffect(measured) {
        if (measured < 0) return@LaunchedEffect
        if (content.value < 0f) content.snapTo(measured.toFloat()) else content.animateTo(measured.toFloat(), spring(HomeState.DAMPING, HomeState.STIFFNESS))
    }
    val reach = remember { intArrayOf(0) }
    val scrolling = rememberScrollableState { delta ->
        val next = (offset + delta).coerceIn(0f, reach[0].toFloat())
        val used = next - offset
        offset = next
        used
    }
    Layout(
        {
            Box(Modifier.graphicsLayer { alpha = fade.value.coerceIn(0f, 1f) }) { ChatLines(assistant, accent, onEnlarge, onAction) }
        },
        Modifier
            .fillMaxWidth()
            .clipToBounds()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val fade = CHAT_FADE.toPx()
                drawRect(Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = 0f, endY = fade), size = Size(size.width, fade), blendMode = BlendMode.DstIn)
                drawRect(Brush.verticalGradient(0f to Color.Black, 1f to Color.Transparent, startY = size.height - fade, endY = size.height), Offset(0f, size.height - fade), Size(size.width, fade), blendMode = BlendMode.DstIn)
            }
            .pointerInput(Unit) { detectTapGestures(onTap = { onEnlarge() }) }
            .scrollable(scrolling, Orientation.Vertical),
    ) { measurables, constraints ->
        val lines = measurables[0].measure(Constraints(minWidth = constraints.maxWidth, maxWidth = constraints.maxWidth))
        if (lines.height != measured) measured = lines.height
        val shown = if (content.value < 0f) lines.height else content.value.roundToInt()
        val cut = chatCut(chatFrame(constraints.maxHeight, ime, bars, top), shown, expand.value)
        travel[0] = cut.travel
        reach[0] = (lines.height - cut.window).coerceAtLeast(0)
        /* The lines stood at the foot of the card, so an expanded or short chat opened on empty space above them; they start at the top, and only a chat taller than the card is held at its newest line. */
        val y = if (lines.height <= cut.window) 0 else cut.window - lines.height + offset.coerceIn(0f, reach[0].toFloat()).roundToInt()
        layout(constraints.maxWidth, cut.window) { lines.place(0, y) }
    }
}

@Composable
private fun ChatLines(assistant: Assistant, accent: Color, onEnlarge: () -> Unit, onAction: (AssistantAction) -> Unit) {
    if (assistant.chat.isEmpty()) return
    val clipboard = LocalClipboardManager.current
    fun copy(text: String) {
        Haptics.play(Haptic.Toggle)
        clipboard.setText(AnnotatedString(text))
    }
    Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = CHAT_FADE - MESSAGE_GAP, bottom = CHAT_FADE)) {
        assistant.chat.forEach { answer ->
            key(answer) {
                Box(Modifier.fillMaxWidth().padding(top = MESSAGE_GAP), contentAlignment = Alignment.CenterEnd) {
                    QueryBubble(answer, accent, Modifier.message(answer, onEnlarge) { copy(answer.query) })
                }
                answer.action?.let { action -> ActionPill(action, accent, Modifier.padding(top = MESSAGE_GAP)) { onAction(action) } }
                if (answer.text.isNotEmpty() || answer.checks.isNotEmpty() || answer.checking != null) {
                    Column(
                        Modifier
                            .padding(top = MESSAGE_GAP)
                            .messageWidth()
                            .clip(SquircleShape(MESSAGE_CORNER, bottomStart = MESSAGE_TAIL))
                            .background(Palette.sunken)
                            .message(answer, onEnlarge) { copy(answer.text) }
                            .padding(horizontal = MESSAGE_PADDING_X, vertical = MESSAGE_PADDING_Y),
                    ) {
                        answer.checks.forEach { BasicText(it, Modifier.padding(bottom = 4.dp), style = type(0.62f, Palette.textMuted, Faces.mono)) }
                        answer.checking?.let { BasicText("Checking $it", Modifier.padding(bottom = 4.dp), style = type(0.62f, Palette.textFaint, Faces.mono)) }
                        if (answer.text.isNotEmpty()) WaveText(answer, type(0.85f, Palette.textBody, Faces.mono))
                    }
                }
                if (assistant.status is AssistantStatus.Loading && answer.text.isEmpty() && answer.error == null) {
                    BasicText("Loading ${assistant.model.title}…", Modifier.padding(top = MESSAGE_GAP), style = type(0.75f, Palette.textMuted, Faces.mono))
                }
                answer.error?.let { BasicText(it, Modifier.padding(top = MESSAGE_GAP), style = type(0.75f, Palette.danger, Faces.mono)) }
            }
        }
    }
}

/* The query appeared in the list in the frame it was sent, unconnected to the field it was typed in; it flies from where the text stood in the field and lands in its place with a spring, its tint filling in as it arrives. */
@Composable
private fun QueryBubble(answer: Answer, accent: Color, modifier: Modifier) {
    val origin = remember(answer) { answer.origin }
    val flight = remember(answer) { Animatable(if (origin == null) 1f else 0f) }
    val place = remember(answer) { arrayOf<Offset?>(null) }
    LaunchedEffect(answer) {
        answer.origin = null
        flight.animateTo(1f, spring(SEND_FLIGHT_DAMPING, SEND_FLIGHT_STIFFNESS))
    }
    val shape = SquircleShape(MESSAGE_CORNER, bottomEnd = MESSAGE_TAIL)
    BasicText(
        answer.query,
        modifier
            .messageWidth()
            .onGloballyPositioned { place[0] = it.positionInRoot() }
            .graphicsLayer {
                val from = origin ?: return@graphicsLayer
                val landed = place[0] ?: return@graphicsLayer
                val left = 1f - flight.value
                translationX = (from.x - MESSAGE_PADDING_X.toPx() - landed.x) * left
                translationY = (from.y - MESSAGE_PADDING_Y.toPx() - landed.y) * left
            }
            .drawBehind {
                val tint = accent.copy(alpha = QUERY_TINT * flight.value.coerceIn(0f, 1f))
                drawOutline(shape.createOutline(size, layoutDirection, this), tint)
            }
            .padding(horizontal = MESSAGE_PADDING_X, vertical = MESSAGE_PADDING_Y),
        style = type(0.85f, accent, Faces.mono),
    )
}

/* Long-pressing a message copied nothing; it copies with a haptic, and a short tap enlarges the chat like the rest of its body. Neither consumes a drag, so the chat still scrolls from a message. */
private fun Modifier.message(answer: Answer, onTap: () -> Unit, onCopy: () -> Unit): Modifier =
    pointerInput(answer) { detectTapGestures(onTap = { onTap() }, onLongPress = { onCopy() }) }

private fun Modifier.messageWidth(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = (constraints.maxWidth * MESSAGE_SHARE).roundToInt()))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/* A streamed piece appeared whole, with a caret behind it; each new character fades in on its own, a little after the one before it, so a reply washes in as a wave and needs no caret. */
@Composable
private fun WaveText(answer: Answer, style: TextStyle) {
    val text = answer.text
    val described = remember(answer) { arrayOf(if (answer.isStreaming) "" else text) }
    val arrivals = remember(answer) { MutableList(described[0].length) { 0L } }
    if (text != described[0]) {
        val kept = text.commonPrefixWith(described[0]).length
        while (arrivals.size > kept) arrivals.removeAt(arrivals.lastIndex)
        val now = SystemClock.uptimeMillis()
        var last = arrivals.lastOrNull() ?: 0L
        repeat(text.length - kept) {
            last = (last + WAVE_STEP).coerceIn(now, now + WAVE_LAG)
            arrivals.add(last)
        }
        described[0] = text
    }
    val finish = (arrivals.lastOrNull() ?: 0L) + WAVE_FADE
    var frame by remember(answer) { mutableLongStateOf(SystemClock.uptimeMillis()) }
    LaunchedEffect(answer, finish) {
        while (frame < finish) withFrameMillis { frame = SystemClock.uptimeMillis() }
    }
    var settled = arrivals.size
    while (settled > 0 && arrivals[settled - 1] + WAVE_FADE > frame) settled--
    val shown = buildAnnotatedString {
        append(text, 0, settled)
        for (index in settled until text.length) {
            val share = ((frame - arrivals[index]).toFloat() / WAVE_FADE).coerceIn(0f, 1f)
            withStyle(SpanStyle(color = style.color.copy(alpha = style.color.alpha * share))) { append(text[index]) }
        }
    }
    BasicText(shown, style = style)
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
        is AssistantAction.Toggle -> {
            runCatching { Island.actions.setToggle(action.name, action.isOn) }
                .onFailure { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            return
        }
        is AssistantAction.Level -> {
            runCatching { Island.actions.setLevel(action.name, action.percent, true) }
            return
        }
        is AssistantAction.SettingsPage -> Intent(SETTINGS_PAGES[action.page] ?: Settings.ACTION_SETTINGS)
    }
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private val SETTINGS_PAGES = mapOf(
    "wifi" to Settings.ACTION_WIFI_SETTINGS,
    "bluetooth" to Settings.ACTION_BLUETOOTH_SETTINGS,
    "display" to Settings.ACTION_DISPLAY_SETTINGS,
    "sound" to Settings.ACTION_SOUND_SETTINGS,
    "battery" to Intent.ACTION_POWER_USAGE_SUMMARY,
    "apps" to Settings.ACTION_APPLICATION_SETTINGS,
    "location" to Settings.ACTION_LOCATION_SOURCE_SETTINGS,
    "notifications" to Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS,
    "storage" to Settings.ACTION_INTERNAL_STORAGE_SETTINGS,
    "accessibility" to Settings.ACTION_ACCESSIBILITY_SETTINGS,
    "security" to Settings.ACTION_SECURITY_SETTINGS,
    "network" to Settings.ACTION_WIRELESS_SETTINGS,
    "date" to Settings.ACTION_DATE_SETTINGS,
    "language" to Settings.ACTION_LOCALE_SETTINGS,
    "developer" to Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
)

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

private const val FOUND_POP_DAMPING = 0.5f
private const val FOUND_POP_STIFFNESS = 500f
private const val FOUND_TURN_LEAST = 12.0
private const val FOUND_TURN_MOST = 40.0
private const val LABEL_PACE = 3f
