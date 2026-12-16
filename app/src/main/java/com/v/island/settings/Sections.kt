package com.v.island.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.v.island.Preferences
import com.v.island.Tuning
import com.v.island.vas.Faces
import kotlin.math.hypot
import kotlin.math.roundToInt

private val SYSTEM_GROUPS = listOf("Access", "Service", "Backup")
private val DEBUG_GROUPS = listOf("Bubble", "States")

private fun fieldGroupsOf(screen: Screen): List<String> = FIELDS.filter { it.screen == screen }.map { it.group }.distinct()

fun groupsOf(screen: Screen): List<String> = when (screen) {
    Screen.SYSTEM -> SYSTEM_GROUPS
    Screen.MOTION -> Tuning.sections.map { it.group }.distinct()
    Screen.DEBUG -> DEBUG_GROUPS + fieldGroupsOf(screen)
    else -> fieldGroupsOf(screen)
}

@Composable
fun GroupContent(screen: Screen, group: String, model: SettingsModel) {
    when {
        screen == Screen.SYSTEM -> SystemGroup(group, model)
        screen == Screen.MOTION -> MotionScreen(model, group)
        screen == Screen.DEBUG && group in DEBUG_GROUPS -> DebugGroup(group, model)
        else -> FieldGroup(screen, group, model)
    }
}

@Composable
private fun SystemGroup(group: String, model: SettingsModel) {
    val access = model.access
    val panel = model.panel
    GroupTitle(group)
    when (group) {
        "Access" -> AccessCards(model)
        "Service" -> SettingsCard(null) {
            Column(Modifier.padding(CARD_INSET), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val isRunning = access.optBoolean("serviceRunning")
                SettingsButton(if (isRunning) "Force stop the bubbles" else "Start the bubbles", Modifier.fillMaxWidth(), ink = if (isRunning) Ink.danger else LocalAccent.current, onClick = panel::toggleBubbles)
                SettingsButton("Open app info", Modifier.fillMaxWidth(), onClick = panel::openApplicationInfo)
            }
        }
        "Backup" -> SettingsCard(null) {
            Column(Modifier.padding(CARD_INSET), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsButton("Save settings to a file", Modifier.fillMaxWidth(), ink = LocalAccent.current, onClick = panel::saveBackup)
                SettingsButton("Import settings from a file", Modifier.fillMaxWidth(), onClick = panel::importBackup)
            }
        }
    }
}

@Composable
private fun AccessCards(model: SettingsModel) {
    val access = model.access
    val panel = model.panel
    SettingsCard(null) {
        StatusRow("Shizuku", if (access.optBoolean("shizuku")) "connected" else "off", access.optBoolean("shizuku"), panel::requestShizuku)
        StatusRow("Accessibility", if (access.optBoolean("accessibility")) "granted" else "blocked", access.optBoolean("accessibility"), panel::requestAccessibility)
        StatusRow("Notifications", if (access.optBoolean("postNotifications")) "granted" else "blocked", access.optBoolean("postNotifications"), panel::requestPostNotifications)
        StatusRow("Notification access", if (access.optBoolean("notificationAccess")) "granted" else "blocked", access.optBoolean("notificationAccess"), panel::requestNotificationAccess)
        StatusRow("All files", if (access.optBoolean("allFiles")) "granted" else "blocked", access.optBoolean("allFiles"), panel::requestAllFiles)
        StatusRow("Launcher", if (access.optBoolean("launcher")) "default" else "set", access.optBoolean("launcher"), panel::makeDefaultLauncher)
        StatusRow("Keyboard", if (access.optBoolean("keyboard")) "default" else "set", access.optBoolean("keyboard"), panel::makeDefaultKeyboard)
        StatusRow("Shizuku revive", if (access.optBoolean("wirelessAdb")) "paired" else "pair", access.optBoolean("wirelessAdb"), panel::pairWirelessAdb)
    }
    SettingsCard("Through Shizuku") {
        val bar = access.optString("statusBar")
        StatusRow("Status bar", when (bar) { "hidden" -> "hidden"; "unavailable" -> "no access"; else -> "showing" }, bar == "hidden", panel::toggleStatusBar)
    }
}

@Composable
private fun DebugGroup(group: String, model: SettingsModel) {
    val panel = model.panel
    GroupTitle(group)
    if (group == "Bubble") SettingsCard(null) {
        val isRunning = model.access.optBoolean("serviceRunning")
        StatusRow("Service", if (isRunning) "running" else "stopped", isRunning, null)
        Column(Modifier.padding(CARD_INSET), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsButton("Send test notification", Modifier.fillMaxWidth(), onClick = panel::testNotification)
            SettingsButton("Send 5 random notifications", Modifier.fillMaxWidth(), onClick = panel::sendDebugNotifications)
            SettingsButton("Simulate always-on alert", Modifier.fillMaxWidth(), onClick = panel::simulateDarkAlert)
        }
    } else STATES.forEach { (title, states) ->
        SettingsCard(title) {
            Column(Modifier.padding(CARD_INSET), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                states.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (name, label) -> SettingsButton(label, Modifier.weight(1f)) { panel.stage(name) } }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun FieldGroup(screen: Screen, group: String, model: SettingsModel) {
    GroupTitle(group)
    val inGroup = FIELDS.filter { it.screen == screen && it.group == group }
    inGroup.map { it.section }.distinct().forEach { section ->
        SettingsCard(section) { CardFields(inGroup.filter { it.section == section }, model) }
    }
}

// Every run of numbers in a card shares one property editor, where the arc dials stood one per number.
@Composable
private fun CardFields(fields: List<Field>, model: SettingsModel) {
    var open by remember { mutableStateOf<String?>(null) }
    val toggleOpen: (String) -> Unit = { name -> open = if (open == name) null else name }
    var index = 0
    while (index < fields.size) {
        val field = fields[index]
        if (field is Field.Number) {
            val run = fields.drop(index).takeWhile { it is Field.Number }.map { it as Field.Number }
            PropertyEditor(run.map { number ->
                Property(number.name, model.value(number.key), model.default(number.key), number.min, number.max, number.step, number.scale, number.unit, onChange = { model.set(number.key, it) })
            })
            index += run.size
            continue
        }
        when (field) {
            is Field.Toggle -> SettingsToggle(field.name, model.value(field.key) == 1) { model.set(field.key, if (it) 1 else 0) }
            is Field.Choice -> Column(Modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = ROW_PADDING)) {
                SettingName(field.name)
                Box(Modifier.padding(top = 10.dp)) { Segments(field.labels, model.value(field.key)) { model.set(field.key, it) } }
            }
            is Field.Strip -> Column(Modifier.fillMaxWidth().padding(vertical = ROW_PADDING), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingName(field.name, Modifier.padding(horizontal = CARD_INSET))
                ChipStrip(field.labels, model.value(field.key)) { model.set(field.key, it) }
            }
            is Field.Font -> FontField(field, model, open == field.key) { toggleOpen(field.key) }
            is Field.Colour -> ColourField(field, model, open == field.key) { toggleOpen(field.key) }
            is Field.Vibration -> VibrationField(field, model, open == field.key) { toggleOpen(field.key) }
            is Field.Special -> when (field.kind) {
                Field.Kind.CONNECTIONS -> ConnectionsField(model)
                Field.Kind.LEARNED_WORDS -> LearnedWordsField(model)
                Field.Kind.SHORTCUTS -> ShortcutsField(model, open == field.name) { toggleOpen(field.name) }
                Field.Kind.KEYBOARD_TRY -> KeyboardTryField()
                Field.Kind.ALTERNATES -> AlternatesField(model, open == field.name) { toggleOpen(field.name) }
                Field.Kind.SYMBOL_PAGES -> SymbolPagesField(model, open == field.name) { toggleOpen(field.name) }
                Field.Kind.KEY_PREVIEW -> KeyPreviewField(model)
            }
            is Field.Number -> Unit
        }
        index++
    }
}

@Composable
private fun FontField(field: Field.Font, model: SettingsModel, isOpen: Boolean, onToggle: () -> Unit) {
    val face = model.value(field.key)
    val size = model.value(field.sizeKey)
    val family = FONT_FAMILIES[familyOf(face)]
    val variant = family.variants.getOrElse(face - family.start) { "" }
    ExpandRow(field.name, (if (family.variants.size > 1) "${family.name} · $variant" else family.name) + " · $size%", isOpen, onToggle) {
        ChipStrip(FONT_FAMILIES.map { it.name }, familyOf(face), styleOf = { Type.value.copy(fontFamily = Faces.stack(FONT_FAMILIES[it].start)) }) { model.set(field.key, FONT_FAMILIES[it].start) }
        if (family.variants.size > 1) {
            ChipStrip(family.variants, face - family.start, styleOf = { Type.value.copy(fontFamily = Faces.stack(family.start + it)) }) { model.set(field.key, family.start + it) }
        }
        PropertyEditor(listOf(Property("Size", size, model.default(field.sizeKey), 50, 200, step = 5, unit = "%", onChange = { model.set(field.sizeKey, it) })))
    }
}

@Composable
private fun VibrationField(field: Field.Vibration, model: SettingsModel, isOpen: Boolean, onToggle: () -> Unit) {
    val feel = model.value(field.key)
    val strength = model.value(field.strengthKey)
    ExpandRow(field.name, if (feel == 0) "Off" else "${KEY_FEELS.getOrElse(feel) { "" }} · $strength%", isOpen, onToggle) {
        ChipStrip(KEY_FEELS, feel) {
            model.set(field.key, it)
            model.panel.previewKeyFeel(it, model.value(field.strengthKey))
        }
        PropertyEditor(listOf(Property("Strength", strength, model.default(field.strengthKey), 1, 100, unit = "%", onChange = { model.set(field.strengthKey, it) }, onSettle = { model.panel.previewKeyFeel(model.value(field.key), model.value(field.strengthKey)) })))
    }
}

@Composable
private fun ColourField(field: Field.Colour, model: SettingsModel, isOpen: Boolean, onToggle: () -> Unit) {
    val rgb = model.value(field.key)
    val hsv = hsvOf(rgb)
    val defaultHsv = hsvOf(model.default(field.key))
    val swatch = Color(0xFF000000 or rgb.toLong())
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().pressable(pressedScale = 0.98f, onClick = onToggle).padding(horizontal = CARD_INSET, vertical = ROW_PADDING), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(26.dp).clip(Shapes.capsule).background(swatch.copy(alpha = field.alphaKey?.let { model.value(it) / 100f } ?: 1f)).border(1.dp, Ink.borderControl, Shapes.capsule))
            SettingName(field.name, Modifier.weight(1f).padding(horizontal = 12.dp))
            SettingValue(hexOf(rgb))
        }
        androidx.compose.animation.AnimatedVisibility(isOpen, enter = OPEN_DOWN, exit = CLOSE_UP) {
            Column(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ColorWheel(hsv[0], hsv[1], hsv[2], onPick = { hue, saturation ->
                    model.set(field.key, rgbOf(floatArrayOf(hue, saturation, if (hsv[2] < 0.05f) 1f else hsv[2])))
                })
                HexEntry(rgb) { model.set(field.key, it) }
                val properties = buildList {
                    add(Property("Brightness", (hsv[2] * 100).roundToInt(), (defaultHsv[2] * 100).roundToInt(), 0, 100, unit = "%", onChange = { model.set(field.key, rgbOf(floatArrayOf(hsv[0], hsv[1], it / 100f))) }))
                    field.alphaKey?.let { alphaKey -> add(Property("Opacity", model.value(alphaKey), model.default(alphaKey), 0, 100, unit = "%", onChange = { model.set(alphaKey, it) })) }
                }
                PropertyEditor(properties)
                SettingsButton("Reset colour", Modifier.padding(horizontal = CARD_INSET).fillMaxWidth()) {
                    model.set(field.key, model.default(field.key))
                    field.alphaKey?.let { model.set(it, model.default(it)) }
                }
            }
        }
    }
}

@Composable
private fun HexEntry(rgb: Int, onHex: (Int) -> Unit) {
    var typed by remember(rgb) { mutableStateOf(hexOf(rgb)) }
    TextEntry(typed, "#RRGGBB", Modifier.width(140.dp)) { text ->
        typed = text.uppercase().take(7)
        val digits = typed.removePrefix("#")
        if (digits.length == 6 && digits.all { it in "0123456789ABCDEF" }) onHex(digits.toInt(16))
    }
}

@Composable
private fun TextEntry(text: String, placeholder: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    val accent = LocalAccent.current
    BasicTextField(
        text,
        onChange,
        modifier.clip(Shapes.capsule).background(Ink.raised).border(1.dp, Ink.borderStrong, Shapes.capsule).padding(horizontal = 14.dp, vertical = 10.dp),
        textStyle = Type.value.copy(color = Ink.textBright),
        singleLine = true,
        cursorBrush = SolidColor(accent),
        decorationBox = { inner ->
            Box {
                if (text.isEmpty()) BasicText(placeholder, style = Type.value.copy(color = Ink.textFaint))
                inner()
            }
        },
    )
}

// A tap hides or shows a connection; a long press picks it up and the drop puts it where it lands.
/* The picker was a grid of bare names where shown and hidden differed only by a border; the shown buttons stand as the Dashboard draws them, in order, and the rest wait underneath to be added. */
@Composable
private fun ConnectionsField(model: SettingsModel) {
    val shown = model.connections.split(',').filter { entry -> CONNECTIONS.any { it.first == entry } }
    val hidden = CONNECTIONS.map { it.first }.filter { it !in shown }
    val currentShown by rememberUpdatedState(shown)
    var cell by remember { mutableStateOf(IntOffset(1, 1)) }
    var dragged by remember { mutableStateOf<String?>(null) }
    var drag by remember { mutableStateOf(Offset.Zero) }
    Column(Modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = ROW_PADDING), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SettingName("Shown", Modifier.weight(1f))
            BasicText("${shown.size} · tap hides, hold moves", style = Type.value)
        }
        shown.chunked(CONNECTION_COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(CONNECTION_GAP)) {
                row.forEach { connection ->
                    key(connection) {
                        ConnectionTile(
                            connection, true,
                            Modifier
                                .weight(1f)
                                .onSizeChanged { cell = IntOffset(it.width, it.height) }
                                .zIndex(if (dragged == connection) 1f else 0f)
                                .graphicsLayer {
                                    if (dragged == connection) {
                                        translationX = drag.x
                                        translationY = drag.y
                                        scaleX = 1.08f
                                        scaleY = 1.08f
                                    }
                                }
                                .pointerInput(connection) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { dragged = connection; drag = Offset.Zero },
                                        onDrag = { change, amount -> change.consume(); drag += amount },
                                        onDragEnd = {
                                            val list = currentShown.toMutableList()
                                            val from = list.indexOf(connection)
                                            val gap = CONNECTION_GAP.toPx()
                                            val to = (from + (drag.x / (cell.x + gap)).roundToInt() + (drag.y / (cell.y + gap)).roundToInt() * CONNECTION_COLUMNS).coerceIn(0, list.size - 1)
                                            list.removeAt(from)
                                            list.add(to, connection)
                                            model.saveConnections(list)
                                            dragged = null
                                        },
                                        onDragCancel = { dragged = null },
                                    )
                                },
                        ) { model.saveConnections(currentShown - connection) }
                    }
                }
                repeat(CONNECTION_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (hidden.isNotEmpty()) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.border))
            SettingName("Add")
            hidden.chunked(CONNECTION_COLUMNS).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(CONNECTION_GAP)) {
                    row.forEach { connection ->
                        key(connection) { ConnectionTile(connection, false, Modifier.weight(1f)) { model.saveConnections(currentShown + connection) } }
                    }
                    repeat(CONNECTION_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        if (shown != Preferences.CONNECTIONS_DEFAULT.split(',')) {
            SettingsButton("Reset to default", Modifier.fillMaxWidth()) { model.saveConnections(Preferences.CONNECTIONS_DEFAULT.split(',')) }
        }
    }
}

@Composable
private fun ConnectionTile(connection: String, isShown: Boolean, modifier: Modifier, onTap: () -> Unit) {
    val tint = com.v.island.vas.Palette.toggles[connection] ?: LocalAccent.current
    val fill by animateColorAsState(if (isShown) tint.copy(alpha = 0.18f) else Ink.raised, tween(Tempo.STATE_MS), label = "connection-fill")
    val ink by animateColorAsState(if (isShown) tint else Ink.textFaint, tween(Tempo.STATE_MS), label = "connection-ink")
    Column(modifier.pressable(onClick = onTap), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.size(CONNECTION_CIRCLE).clip(CircleShape).background(fill).border(1.dp, if (isShown) tint.copy(alpha = 0.6f) else Ink.borderStrong, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            com.v.island.bubble.GlyphIcon(com.v.island.bubble.connectionGlyph(connection), ink, Modifier.size(CONNECTION_CIRCLE * 0.5f))
            if (!isShown) BasicText("+", style = Type.value.copy(color = Ink.textMuted), modifier = Modifier.align(Alignment.TopEnd).padding(end = 6.dp))
        }
        FadingText(CONNECTIONS.first { it.first == connection }.second, Type.value.copy(fontSize = 11.sp, color = if (isShown) Ink.textBright else Ink.textFaint))
    }
}

private const val CONNECTION_COLUMNS = 4
private val CONNECTION_GAP = 8.dp
private val CONNECTION_CIRCLE = 52.dp

@Composable
private fun LearnedWordsField(model: SettingsModel) {
    var isAsking by remember { mutableStateOf(false) }
    var isCleared by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = ROW_PADDING), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            SettingName("Learned words")
            BasicText(if (isCleared) "cleared" else "words, aim and spread", style = Type.value)
        }
        SettingsButton(if (isAsking) "Clear all?" else "Clear", ink = if (isAsking) Ink.danger else Ink.textBright) {
            if (!isAsking) {
                isAsking = true
            } else {
                model.panel.clearLearnedWords()
                isAsking = false
                isCleared = true
            }
        }
    }
}

@Composable
private fun ShortcutsField(model: SettingsModel, isOpen: Boolean, onToggle: () -> Unit) {
    val rows = remember { mutableStateListOf<Pair<String, String>>().apply { addAll(model.shortcuts); add("" to "") } }
    val count = rows.count { it.first.isNotEmpty() && it.second.isNotEmpty() }
    ExpandRow("Text shortcuts", if (count == 0) "none" else "$count shortcut${if (count == 1) "" else "s"}", isOpen, onToggle) {
        rows.forEachIndexed { index, (shortcut, text) ->
            Row(Modifier.fillMaxWidth().padding(horizontal = CARD_INSET), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val update: (Pair<String, String>) -> Unit = { next ->
                    rows[index] = next
                    if (index == rows.lastIndex && (next.first.isNotEmpty() || next.second.isNotEmpty())) rows.add("" to "")
                    model.saveShortcuts(rows.toList())
                }
                TextEntry(shortcut, "shortcut", Modifier.weight(1f)) { update(it.filterNot(Char::isWhitespace) to text) }
                TextEntry(text, "replaced by", Modifier.weight(1.4f)) { update(shortcut to it) }
                if (index != rows.lastIndex) {
                    Box(Modifier.pressable {
                        rows.removeAt(index)
                        model.saveShortcuts(rows.toList())
                    }.padding(6.dp)) { StrokeGlyph(Glyphs.MINUS, Ink.danger, 18.dp) }
                }
            }
        }
    }
}

private const val CHOICE_COLUMNS = 8

// A change to the keys could only be seen by leaving settings for another app's text field; the keyboard opens on the page itself.
@Composable
private fun KeyboardTryField() {
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    var isOpen by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    Row(Modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = ROW_PADDING), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        TextEntry(typed, "try the keys", Modifier.weight(1f).focusRequester(focus).onFocusChanged { isOpen = it.isFocused }) { typed = it }
        SettingsButton(if (isOpen) "Close keyboard" else "Open keyboard", ink = LocalAccent.current) {
            if (isOpen) {
                keyboard?.hide()
                focusManager.clearFocus()
            } else {
                focus.requestFocus()
                keyboard?.show()
            }
        }
    }
}

// A keyboard of keys, one picked, and every character it could take under it; shared by the second characters and the symbol pages.
@Composable
private fun CharacterBoard(rows: List<List<Pair<String, String>>>, selected: Pair<Int, Int>, isChanged: (Int, Int) -> Boolean, current: String, onSelect: (Int, Int) -> Unit, onChoose: (String) -> Unit, hasNone: Boolean) {
    val accent = LocalAccent.current
    Column(Modifier.fillMaxWidth().padding(horizontal = CARD_INSET), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Column(Modifier.fillMaxWidth().clip(Shapes.box).background(Ink.raised).padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            rows.forEachIndexed { rowIndex, row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
                    row.forEachIndexed { index, (main, second) ->
                        val isSelected = selected == rowIndex to index
                        Box(
                            Modifier.weight(1f).height(40.dp).pressable { onSelect(rowIndex, index) }.clip(Shapes.box)
                                .background(if (isSelected) Color.White.copy(alpha = 0.18f) else Ink.surface)
                                .border(1.dp, if (isSelected) accent else Ink.border, Shapes.box),
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText(main, style = TextStyle(fontSize = 16.sp, color = Ink.textBright))
                            BasicText(second, style = TextStyle(fontSize = 9.sp, color = if (isChanged(rowIndex, index)) accent else Ink.textLabel), modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 4.dp))
                        }
                    }
                }
            }
        }
        val groups = (if (hasNone) listOf("None" to listOf("")) else emptyList()) + CHARACTER_GROUPS
        groups.forEach { (name, characters) ->
            BasicText(name.uppercase(), style = Type.microLabel, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
            characters.chunked(CHOICE_COLUMNS).forEach { line ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    line.forEach { character ->
                        val isChosen = character == current
                        Box(
                            Modifier.weight(1f).height(36.dp).pressable { onChoose(character) }.clip(Shapes.box)
                                .background(if (isChosen) accent else Ink.raised).border(1.dp, if (isChosen) accent else Ink.borderStrong, Shapes.box),
                            contentAlignment = Alignment.Center,
                        ) { BasicText(character.ifEmpty { "—" }, style = TextStyle(fontSize = 14.sp, color = if (isChosen) Ink.onAccent else Ink.textBody)) }
                    }
                    repeat(CHOICE_COLUMNS - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        var typed by remember { mutableStateOf("") }
        TextEntry(typed, "or type any character", Modifier.fillMaxWidth().padding(top = 4.dp)) { text ->
            val last = text.trim().codePoints().toArray().lastOrNull()?.let { String(Character.toChars(it)) } ?: ""
            typed = last
            if (last.isNotEmpty()) onChoose(last)
        }
    }
}

@Composable
private fun AlternatesField(model: SettingsModel, isOpen: Boolean, onToggle: () -> Unit) {
    val keyRows = model.keyboardKeys
    if (keyRows.isEmpty()) return
    val chosen = model.alternates
    val defaults = keyRows.flatten().toMap()
    fun alternateOf(text: String) = chosen[text] ?: defaults[text].orEmpty()
    var selected by remember { mutableStateOf(0 to 0) }
    val selectedKey = keyRows[selected.first][selected.second].first
    ExpandRow("Second characters", if (chosen.isEmpty()) "Samsung" else "${chosen.size} changed", isOpen, onToggle) {
        CharacterBoard(
            rows = keyRows.map { row -> row.map { (text, _) -> text to alternateOf(text) } },
            selected = selected,
            isChanged = { row, index -> keyRows[row][index].first in chosen },
            current = alternateOf(selectedKey),
            onSelect = { row, index -> selected = row to index },
            onChoose = { character -> model.saveAlternates(if (character == defaults[selectedKey]) chosen - selectedKey else chosen + (selectedKey to character)) },
            hasNone = true,
        )
        SettingsButton("Reset all", Modifier.padding(horizontal = CARD_INSET).fillMaxWidth()) { model.saveAlternates(emptyMap()) }
    }
}

@Composable
private fun SymbolPagesField(model: SettingsModel, isOpen: Boolean, onToggle: () -> Unit) {
    val defaults = Preferences.KEYBOARD_SYMBOL_PAGES_DEFAULT
    val pages = defaults.mapIndexed { page, rows -> rows.mapIndexed { row, fallback -> characters(model.symbolPages.getOrNull(page)?.getOrNull(row) ?: fallback) } }
    fun isChanged(page: Int, row: Int, index: Int) = pages[page][row].getOrNull(index) != characters(defaults[page][row]).getOrNull(index)
    val changed = pages.indices.sumOf { page -> pages[page].indices.sumOf { row -> pages[page][row].indices.count { isChanged(page, row, it) } } }
    var page by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf(0 to 0) }
    ExpandRow("Symbol keys", if (changed == 0) "default" else "$changed changed", isOpen, onToggle) {
        Box(Modifier.padding(horizontal = CARD_INSET)) {
            Segments(listOf("?123", "1/2"), page) {
                page = it
                selected = 0 to 0
            }
        }
        CharacterBoard(
            rows = pages[page].map { row -> row.map { it to "" } },
            selected = selected,
            isChanged = { row, index -> isChanged(page, row, index) },
            current = pages[page].getOrNull(selected.first)?.getOrNull(selected.second).orEmpty(),
            onSelect = { row, index -> selected = row to index },
            onChoose = { character ->
                val next = pages.mapIndexed { pageIndex, rows -> rows.mapIndexed { rowIndex, keys -> keys.mapIndexed { index, key -> if (pageIndex == page && rowIndex == selected.first && index == selected.second) character else key }.joinToString("") } }
                model.saveSymbolPages(next, isDefault = false)
            },
            hasNone = false,
        )
        SettingsButton("Reset all", Modifier.padding(horizontal = CARD_INSET).fillMaxWidth()) { model.saveSymbolPages(defaults, isDefault = true) }
    }
}

private fun characters(text: String): List<String> = text.codePoints().toArray().map { String(Character.toChars(it)) }

// Mirrors KeyCap in keyboard/Keyboard.kt at twice its size: a character dragged here moves on every key.
private const val KEY_PREVIEW_SCALE = 2
private val KEY_PREVIEW_KEYS = listOf("q" to "@", "w" to "+", "r" to "=")

@Composable
private fun KeyPreviewField(model: SettingsModel) {
    val offsetKeys = POSITION_LIMITS.keys
    val isAtDefault = offsetKeys.all { model.value(it) == model.default(it) }
    fun colourOf(rgbKey: String, alphaKey: String? = null) = Color(0xFF000000 or model.value(rgbKey).toLong()).copy(alpha = alphaKey?.let { model.value(it) / 100f } ?: 1f)
    val keyFill = colourOf("keyboardKeyColor", "keyboardKeyAlpha")
    val outline = colourOf("keyboardOutlineColor", "keyboardOutlineAlpha")
    val keyHeight = (model.value("keyboardKeyHeight") * KEY_PREVIEW_SCALE).dp
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = ROW_PADDING), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SettingName("Character positions")
                BasicText("hold a character, then drag", style = Type.value)
            }
            SettingsButton("Reset", ink = if (isAtDefault) Ink.textFaint else LocalAccent.current) { offsetKeys.forEach { model.set(it, model.default(it)) } }
        }
        var drag by remember { mutableStateOf<Triple<String, String, Pair<Int, Int>>?>(null) }
        var width by remember { mutableFloatStateOf(0f) }
        Row(
            Modifier
                .fillMaxWidth()
                .clip(Shapes.box)
                .background(Color(0xFF121212).copy(alpha = 1f - model.value("keyboardTransparency") / 100f))
                .onSizeChanged { width = it.width.toFloat() }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        /* A character moved under any touch on the preview, so scrolling the page across it dragged the character off its place; it is picked up only by a hold, and a scroll cancels the hold. */
                        val first = awaitFirstDown(requireUnconsumed = false)
                        val down = awaitLongPressOrCancellation(first.id) ?: return@awaitEachGesture
                        down.consume()
                        val keyWidth = 58.dp.toPx()
                        val gap = 12.dp.toPx()
                        val left = (width - keyWidth * 3 - gap * 2) / 2f
                        val top = 16.dp.toPx()
                        val unit = KEY_PREVIEW_SCALE.dp.toPx()
                        val kinds = (0 until 3).flatMap { index ->
                            val keyLeft = left + index * (keyWidth + gap)
                            listOf(
                                "Character" to Offset(keyLeft + keyWidth / 2f + model.value("keyboardCharacterX") * unit, top + keyHeight.toPx() / 2f + model.value("keyboardCharacterY") * unit),
                                "Alternate" to Offset(keyLeft + keyWidth - 16.dp.toPx() + model.value("keyboardAlternateX") * unit, top + 17.dp.toPx() + model.value("keyboardAlternateY") * unit),
                            )
                        }
                        val kind = kinds.minBy { (_, centre) -> hypot(centre.x - down.position.x, centre.y - down.position.y) }.first
                        val xKey = "keyboard${kind}X"
                        val yKey = "keyboard${kind}Y"
                        drag = Triple(xKey, yKey, model.value(xKey) to model.value(yKey))
                        Feel.click(context)
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val travelled = change.position - down.position
                            listOf(xKey to travelled.x, yKey to travelled.y).forEachIndexed { axis, (key, distance) ->
                                val start = if (axis == 0) drag!!.third.first else drag!!.third.second
                                val limits = POSITION_LIMITS.getValue(key)
                                val next = (start + (distance / unit).roundToInt()).coerceIn(limits)
                                if (next != model.value(key)) {
                                    model.set(key, next)
                                    if (next == model.default(key) || next == limits.first || next == limits.last) Feel.click(context)
                                }
                            }
                            change.consume()
                        } while (event.changes.any { it.pressed })
                        drag = null
                        Feel.tick(context)
                    }
                }
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        ) {
            KEY_PREVIEW_KEYS.forEachIndexed { index, (main, second) ->
                val isPressed = index == 1
                Box(
                    Modifier.size(58.dp, keyHeight).clip(SquircleKey).background(keyFill)
                        .then(if (isPressed) Modifier.background(Color.White.copy(alpha = 0.16f)).border((1.5f * KEY_PREVIEW_SCALE).dp, outline, SquircleKey) else Modifier),
                ) {
                    BasicText(main, style = TextStyle(fontSize = 44.sp, color = colourOf("keyboardCharacterColor")), modifier = Modifier.align(Alignment.Center).offset((model.value("keyboardCharacterX") * KEY_PREVIEW_SCALE).dp, (model.value("keyboardCharacterY") * KEY_PREVIEW_SCALE).dp))
                    BasicText(second, style = TextStyle(fontSize = 22.sp, color = colourOf("keyboardAlternateColor")), modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 10.dp).offset((model.value("keyboardAlternateX") * KEY_PREVIEW_SCALE).dp, (model.value("keyboardAlternateY") * KEY_PREVIEW_SCALE).dp))
                }
            }
        }
    }
}

private val SquircleKey = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
