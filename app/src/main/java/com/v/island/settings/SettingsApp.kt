package com.v.island.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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

@Composable
fun SettingsApp(model: SettingsModel) {
    var screen by remember { mutableStateOf(Screen.SYSTEM) }
    val accentTarget = model.accentOf(screen)
    var accent by remember { mutableStateOf(accentTarget) }
    LaunchedEffect(accentTarget) {
        delay(Tempo.SECTION_LEAVE_MS.toLong())
        accent = accentTarget
    }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val backdrop = remember { Backdrop() }
    val pagers = Screen.entries.associateWith { rememberPagerState { groupsOf(it).size } }
    CompositionLocalProvider(LocalAccent provides accent, LocalBackdrop provides backdrop) {
        Box(Modifier.fillMaxSize().background(Ink.ground)) {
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
                                Column(Modifier.entrance().padding(start = 4.dp)) {
                                    LabelReveal(shown.title.uppercase(), Type.title)
                                    BasicText(shown.kicker.uppercase(), style = Type.microLabel, modifier = Modifier.padding(top = 6.dp))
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
                    active = screen,
                    onSelect = { screen = it },
                    accentOf = model::accentOf,
                )
            }
        }
    }
}

@Composable
fun GroupTitle(text: String) {
    BasicText(text.uppercase(), style = Type.groupTitle.copy(color = LocalAccent.current), modifier = Modifier.entrance().fillMaxWidth().padding(start = 4.dp, top = 16.dp, bottom = 2.dp))
}
