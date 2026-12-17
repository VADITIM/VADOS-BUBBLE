package com.v.island.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.v.island.MainActivity
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

// What the settings screens read and write, filled from MainActivity's state() and written back through its Panel.
@Stable
class SettingsModel(val panel: MainActivity.Panel) {
    val values = mutableStateMapOf<String, Int>()
    var defaults: Map<String, Int> = emptyMap()
        private set
    var access by mutableStateOf(JSONObject())
        private set
    var connections by mutableStateOf("")
    var toggles by mutableStateOf("")
    var keyboardKeys: List<List<Pair<String, String>>> = emptyList()
        private set
    var alternates by mutableStateOf(emptyMap<String, String>())
    var shortcuts by mutableStateOf(emptyList<Pair<String, String>>())
    var symbolPages by mutableStateOf(emptyList<List<String>>())

    fun load(state: JSONObject) {
        access = state
        val preferences = state.getJSONObject("preferences")
        preferences.keys().forEach { values[it] = preferences.getInt(it) }
        val defaultsJson = state.getJSONObject("defaults")
        defaults = defaultsJson.keys().asSequence().associateWith { defaultsJson.getInt(it) }
        connections = state.getString("connections")
        toggles = state.getString("toggles")
        val keys = state.getJSONArray("keyboardKeys")
        keyboardKeys = List(keys.length()) { row -> keys.getJSONArray(row).let { line -> List(line.length()) { line.getJSONArray(it).let { pair -> pair.getString(0) to pair.getString(1) } } } }
        alternates = state.getJSONObject("keyboardAlternates").let { json -> json.keys().asSequence().associateWith { json.getString(it) } }
        shortcuts = state.getJSONObject("keyboardShortcuts").let { json -> json.keys().asSequence().map { it to json.getString(it) }.toList() }
        symbolPages = state.getJSONArray("keyboardSymbolPages").let { pages -> List(pages.length()) { page -> pages.getJSONArray(page).let { rows -> List(rows.length()) { rows.getString(it) } } } }
    }

    fun value(key: String): Int = values[key] ?: defaults[key] ?: 0
    fun default(key: String): Int = defaults[key] ?: 0

    fun set(key: String, value: Int) {
        if (values[key] == value) return
        values[key] = value
        panel.setPreference(key, value)
    }

    fun saveShortcuts(rows: List<Pair<String, String>>) {
        shortcuts = rows
        panel.setKeyboardShortcuts(JSONObject().apply { rows.filter { it.first.isNotEmpty() && it.second.isNotEmpty() }.forEach { (shortcut, text) -> put(shortcut, text) } }.toString())
    }

    fun saveAlternates(chosen: Map<String, String>) {
        alternates = chosen
        panel.setKeyboardAlternates(JSONObject(chosen as Map<*, *>).toString())
    }

    fun saveSymbolPages(pages: List<List<String>>, isDefault: Boolean) {
        symbolPages = pages
        panel.setKeyboardSymbolPages(if (isDefault) "[]" else JSONArray(pages.map { JSONArray(it) }).toString())
    }

    fun saveConnections(order: List<String>) {
        connections = order.joinToString(",")
        panel.setConnections(connections)
    }

    fun saveToggles(order: List<String>) {
        toggles = order.joinToString(",")
        panel.setToggles(toggles)
    }

    fun accentOf(screen: Screen): Color = if (screen == Screen.GENERAL) Color(0xFF000000 or value("accentColor").toLong()) else screen.accent
}

private val NAV_ROOM = 96.dp
private val GROUP_BAR_ROOM = 56.dp

// Mirrors swipeFade in VADOS-GALLERY's SettingsSheet.kt: while the groups slide, what crosses the screen's sides fades out there instead of being cut; at rest nothing is faded.
private fun Modifier.swipeFade(pager: PagerState): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    val strength = (abs(pager.currentPageOffsetFraction) * SWIPE_FADE_RAMP).coerceAtMost(1f)
    if (strength > 0f) {
        val edge = (SWIPE_FADE_WIDTH.toPx() / size.width).coerceAtMost(0.5f)
        val faded = Color.Black.copy(alpha = 1f - strength)
        drawRect(Brush.horizontalGradient(0f to faded, edge to Color.Black, 1f - edge to Color.Black, 1f to faded), blendMode = BlendMode.DstIn)
    }
}

private val SWIPE_FADE_WIDTH = 56.dp
private const val SWIPE_FADE_RAMP = 4f

// The keyboard tester's editor sat in the scrolling page, and focusing it asked an unplaced pager page to bring it into view, which crashed; it lives at the root, outside anything that scrolls.
@Stable
class KeyboardTry {
    val focus = androidx.compose.ui.focus.FocusRequester()
    var isOpen by mutableStateOf(false)
}

val LocalKeyboardTry = androidx.compose.runtime.staticCompositionLocalOf { KeyboardTry() }

@Composable
fun SettingsApp(model: SettingsModel) {
    var screen by remember { mutableStateOf(Screen.SYSTEM) }
    var isColourOpen by remember { mutableStateOf(false) }
    val accentTarget = model.accentOf(screen)
    var accent by remember { mutableStateOf(accentTarget) }
    LaunchedEffect(accentTarget) {
        delay(Tempo.SECTION_LEAVE_MS.toLong())
        accent = accentTarget
    }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val backdrop = remember { Backdrop() }
    val confirmation = remember { Confirmation() }
    val keyboardTry = remember { KeyboardTry() }
    val pagers = Screen.entries.associateWith { rememberPagerState { groupsOf(it).size } }
    androidx.activity.compose.BackHandler(isColourOpen) { isColourOpen = false }
    CompositionLocalProvider(LocalAccent provides accent, LocalBackdrop provides backdrop, LocalConfirmation provides confirmation, LocalKeyboardTry provides keyboardTry) {
        Box(Modifier.fillMaxSize().background(Ink.ground).disarmElsewhere(confirmation)) {
            var typed by remember { mutableStateOf("") }
            androidx.compose.foundation.text.BasicTextField(typed, { typed = it }, Modifier.size(0.dp).focusRequester(keyboardTry.focus).onFocusChanged { keyboardTry.isOpen = it.isFocused })
            AnimatedContent(
                targetState = screen,
                transitionSpec = {
                    (fadeIn(tween(Tempo.SECTION_ENTER_MS, Tempo.SECTION_ENTER_DELAY_MS, Tempo.powerTwoOut)) +
                        slideInVertically(tween(Tempo.SECTION_ENTER_MS, Tempo.SECTION_ENTER_DELAY_MS, Tempo.backOut)) { it / 40 })
                        .togetherWith(fadeOut(tween(Tempo.SECTION_LEAVE_MS, easing = Tempo.powerTwoIn)))
                },
                label = "screen",
                modifier = Modifier.zIndex(-1f).fillMaxSize().backdropSource(backdrop),
            ) { shown ->
                CompositionLocalProvider(LocalAccent provides model.accentOf(shown)) {
                    ProvideEntrance {
                        val groups = groupsOf(shown)
                        val pager = pagers.getValue(shown)
                        HorizontalPager(pager, Modifier.fillMaxSize().swipeFade(pager), beyondViewportPageCount = 1, verticalAlignment = Alignment.Top) { page ->
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(top = statusTop + 20.dp, bottom = navigationBottom + NAV_ROOM + GROUP_BAR_ROOM + 24.dp)
                                    .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Column(Modifier.entrance().padding(start = 4.dp, end = TOP_BUTTONS_ROOM)) {
                                    LabelReveal(shown.title.uppercase(), Type.title)
                                }
                                GroupContent(shown, groups[page], model)
                            }
                        }
                    }
                }
            }
            Column(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        fadeIn(tween(Tempo.SECTION_ENTER_MS, Tempo.SECTION_ENTER_DELAY_MS, Tempo.powerTwoOut))
                            .togetherWith(fadeOut(tween(Tempo.SECTION_LEAVE_MS, easing = Tempo.powerTwoIn)))
                    },
                    label = "groups",
                ) { shown ->
                    val groups = groupsOf(shown)
                    CompositionLocalProvider(LocalAccent provides model.accentOf(shown)) {
                        if (groups.size > 1) GroupBar(groups, pagers.getValue(shown), Modifier.padding(horizontal = 16.dp))
                    }
                }
                SectionBar(
                    options = Screen.entries - Screen.SYSTEM,
                    active = screen,
                    onSelect = { screen = it },
                    accentOf = model::accentOf,
                )
            }
            ColourPopup(isColourOpen, model, statusTop + TOP_BUTTON + 20.dp) { isColourOpen = false }
            Row(Modifier.align(Alignment.TopEnd).padding(top = statusTop + 12.dp, end = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val swatch = Color(0xFF000000 or model.value("accentColor").toLong())
                TopButton(isColourOpen, swatch, { isColourOpen = !isColourOpen }) {
                    Box(Modifier.size(18.dp).clip(Shapes.capsule).background(swatch).border(1.5.dp, Ink.textBright.copy(alpha = 0.7f), Shapes.capsule))
                }
                val isSystem = screen == Screen.SYSTEM
                TopButton(isSystem, Screen.SYSTEM.accent, { isColourOpen = false; screen = Screen.SYSTEM }) {
                    val ink by androidx.compose.animation.animateColorAsState(if (isSystem) Screen.SYSTEM.accent else Ink.textMuted, tween(Tempo.STATE_MS), label = "system-ink")
                    StrokeGlyph(Glyphs.SYSTEM, ink, 22.dp)
                }
            }
        }
    }
}

private val TOP_BUTTON = 48.dp
private val TOP_BUTTONS_ROOM = TOP_BUTTON * 2 + 16.dp

@Composable
private fun TopButton(isActive: Boolean, accent: Color, onClick: () -> Unit, content: @Composable () -> Unit) {
    val edge by androidx.compose.animation.animateColorAsState(if (isActive) accent else Ink.border, tween(Tempo.STATE_MS), label = "top-edge")
    Box(
        Modifier.pressable(pressedScale = 0.9f, onClick = onClick).size(TOP_BUTTON).glass(Shapes.capsule).border(1.dp, edge, Shapes.capsule),
        contentAlignment = Alignment.Center,
    ) { content() }
}

// The accent had a whole tab of its own for one wheel; it opens over whatever screen is shown, from the swatch at the top, and a touch outside or back closes it.
@Composable
private fun ColourPopup(isOpen: Boolean, model: SettingsModel, top: androidx.compose.ui.unit.Dp, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        androidx.compose.animation.AnimatedVisibility(isOpen, enter = fadeIn(tween(Tempo.STATE_MS)), exit = fadeOut(tween(Tempo.STATE_MS))) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).pointerInput(Unit) { detectTapGestures { onClose() } })
        }
        androidx.compose.animation.AnimatedVisibility(
            isOpen,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = top, end = 16.dp, start = 16.dp),
            enter = fadeIn(tween(Tempo.STATE_MS)) + androidx.compose.animation.scaleIn(tween(Tempo.STATE_MS, easing = Tempo.backOut), initialScale = 0.85f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)),
            exit = fadeOut(tween(Tempo.SECTION_LEAVE_MS)) + androidx.compose.animation.scaleOut(tween(Tempo.SECTION_LEAVE_MS), targetScale = 0.92f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)),
        ) {
            CompositionLocalProvider(LocalAccent provides Color(0xFF000000 or model.value("accentColor").toLong())) {
                Column(
                    Modifier.widthIn(max = 360.dp).glass(Shapes.panel).border(1.dp, Ink.borderStrong, Shapes.panel).pointerInput(Unit) { detectTapGestures { } }.padding(vertical = 14.dp),
                ) {
                    BasicText("COLOUR", style = Type.groupTitle.copy(color = LocalAccent.current), modifier = Modifier.padding(horizontal = CARD_INSET))
                    AccentColourEditor(model)
                }
            }
        }
    }
}

@Composable
fun GroupTitle(text: String) {
    val accent = LocalAccent.current
    Row(Modifier.entrance().fillMaxWidth().padding(start = 4.dp, top = 16.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicText(text.uppercase(), style = Type.groupTitle.copy(color = accent))
        Box(Modifier.padding(start = 14.dp).weight(1f).height(1.dp).background(accent.copy(alpha = 0.45f)))
    }
}
