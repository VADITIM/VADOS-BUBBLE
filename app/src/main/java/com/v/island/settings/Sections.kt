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
import androidx.compose.foundation.shape.RoundedCornerShape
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

private val SYSTEM_GROUPS = listOf("System")
private val DEBUG_GROUPS = listOf("Bubble", "States")
private val LAUNCHER_GROUPS = listOf("Home", "Wallpaper")

private fun fieldGroupsOf(screen: Screen): List<String> = FIELDS.filter { it.screen == screen }.map { it.group }.distinct()

fun groupsOf(screen: Screen): List<String> = when (screen) {
    Screen.SYSTEM -> SYSTEM_GROUPS
    Screen.MOTION -> Tuning.sections.map { it.group }.distinct()
    Screen.LAUNCHER -> LAUNCHER_GROUPS
    Screen.DEBUG -> DEBUG_GROUPS + fieldGroupsOf(screen)
    else -> fieldGroupsOf(screen)
}

@Composable
fun GroupContent(screen: Screen, group: String, model: SettingsModel) {
    when {
        screen == Screen.SYSTEM -> SystemPage(model)
        screen == Screen.MOTION -> MotionScreen(model, group)
        screen == Screen.LAUNCHER -> LauncherGroup(group)
        screen == Screen.DEBUG && group in DEBUG_GROUPS -> DebugGroup(group, model)
        else -> FieldGroup(screen, group, model)
    }
}

// Access, service and backup were three tabs of a few rows each; they stand on one page under their own headers.
@Composable
private fun SystemPage(model: SettingsModel) {
    val access = model.access
    val panel = model.panel
    GroupTitle("Access")
    AccessCards(model)
    GroupTitle("Service")
    SettingsCard(null) {
        Column(Modifier.padding(CARD_INSET), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val isRunning = access.optBoolean("serviceRunning")
            SettingsButton(if (isRunning) "Force stop the bubbles" else "Start the bubbles", Modifier.fillMaxWidth(), ink = if (isRunning) Ink.danger else LocalAccent.current, onClick = panel::toggleBubbles)
            SettingsButton("Open app info", Modifier.fillMaxWidth(), onClick = panel::openApplicationInfo)
        }
    }
    GroupTitle("Backup")
    SettingsCard(null) {
        Column(Modifier.padding(CARD_INSET), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsButton("Save settings to a file", Modifier.fillMaxWidth(), ink = LocalAccent.current, onClick = panel::saveBackup)
            SettingsButton("Import settings from a file", Modifier.fillMaxWidth(), onClick = panel::importBackup)
        }
    }
    GroupTitle("AI")
    SettingsCard(null) {
        SettingsToggle("AI services (Gemma 4 E4B, in search only)", model.value("aiServices") == 1) { model.set("aiServices", if (it) 1 else 0) }
    }
}

// The launcher's grids and switches lived only in its own sheet on the home screen; they are written to the same store here, which the home follows as it changes.
@Composable
private fun LauncherGroup(group: String) {
    val context = LocalContext.current
    val launcher = remember { com.v.island.home.LauncherSettings(context) }
    GroupTitle(group)
    if (group == "Home") {
        SettingsCard("Grids") {
            GridRow("Home grid", com.v.island.home.GridSize.PAGES, launcher.home, launcher::chooseHome)
            GridRow("App drawer", com.v.island.home.GridSize.PAGES, launcher.drawer, launcher::chooseDrawer)
            GridRow("Folders", com.v.island.home.GridSize.FOLDERS, launcher.folder, launcher::chooseFolder)
        }
        SettingsCard("Debug") {
            SettingsToggle("Made-up apps", launcher.isDebug, launcher::chooseDebug)
        }
        return
    }
    SettingsCard("Home and lock") {
        SettingsToggle("Same wallpaper on home and lock", launcher.isWallpaperLinked, launcher::linkWallpapers)
    }
    val apps = remember {
        val manager = context.packageManager
        manager.queryIntentActivities(android.content.Intent(android.content.Intent.ACTION_GET_CONTENT).setType("image/*"), 0)
            .distinctBy { it.activityInfo.packageName }
            .map { it.activityInfo.packageName to it.loadLabel(manager).toString() }
    }
    var chosen by remember { mutableStateOf(com.v.island.home.LauncherSettings.chosenImageApp(context)) }
    SettingsCard("Image app for wallpapers") {
        apps.forEach { (packageName, label) ->
            val dot by animateColorAsState(if (packageName == chosen) LocalAccent.current else Ink.raised, tween(Tempo.STATE_MS), label = "image-app-dot")
            Row(
                Modifier.fillMaxWidth().pressable(pressedScale = 0.98f) {
                    chosen = packageName
                    com.v.island.home.LauncherSettings.chooseImageApp(context, packageName)
                }.padding(horizontal = CARD_INSET, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    SettingName(label)
                    FadingText(packageName, Type.microLabel.copy(color = Ink.textMuted))
                }
                Box(Modifier.size(12.dp).clip(Shapes.capsule).background(dot))
            }
        }
    }
}

@Composable
private fun GridRow(name: String, sizes: List<com.v.island.home.GridSize>, chosen: com.v.island.home.GridSize, onChoose: (com.v.island.home.GridSize) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = ROW_PADDING)) {
        SettingName(name)
        Box(Modifier.padding(top = 10.dp)) { Segments(sizes.map { it.label }, sizes.indexOf(chosen).coerceAtLeast(0)) { onChoose(sizes[it]) } }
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
    if (screen == Screen.KEYBOARD) SettingsCard(null) { KeyboardTryField() }
    val inGroup = FIELDS.filter { it.screen == screen && it.group == group }
    inGroup.map { it.section }.distinct().forEach { section ->
        SettingsCard(section) { CardFields(inGroup.filter { it.section == section }, model) }
    }
}

// Every run of numbers in a card shares one property editor, where the arc dials stood one per number; a card with the status demo shows it inside that editor, between the slider and the boxes.
@Composable
private fun CardFields(fields: List<Field>, model: SettingsModel) {
    var open by remember { mutableStateOf<String?>(null) }
    val toggleOpen: (String) -> Unit = { name -> open = if (open == name) null else name }
    val hasNumbers = fields.any { it is Field.Number }
    val hasDemo = fields.any { it is Field.Special && it.kind == Field.Kind.STATUS_DEMO }
    var index = 0
    while (index < fields.size) {
        val field = fields[index]
        if (field is Field.Number) {
            val run = fields.drop(index).takeWhile { it is Field.Number }.map { it as Field.Number }
            PropertyEditor(
                run.map { number -> Property(number.name, model.value(number.key), model.default(number.key), number.min, number.max, number.step, number.scale, number.unit, onChange = { model.set(number.key, it) }) },
                preview = if (hasDemo) ({ StatusDemo(model) }) else null,
            )
            index += run.size
            continue
        }
        when (field) {
            is Field.Toggle -> SettingsToggle(field.name, model.value(field.key) == 1) { model.set(field.key, if (it) 1 else 0) }
            is Field.Choice -> Column(Modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = ROW_PADDING)) {
                SettingName(field.name)
                Box(Modifier.padding(top = 10.dp)) { Segments(field.labels, model.value(field.key)) { model.set(field.key, it) } }
            }
            is Field.Menu -> {
                val styleOf: (Int) -> TextStyle = if (field.key == "fontBatteryPercent") { option -> Type.value.copy(fontFamily = batteryPercentFace(option, model)) } else { _ -> Type.value }
                DropdownRow(field.name, field.labels, model.value(field.key), styleOf) { model.set(field.key, it) }
            }
            is Field.Font -> FontField(field, model, open == field.key) { toggleOpen(field.key) }
            is Field.Colour -> ColourField(field, model, open == field.key) { toggleOpen(field.key) }
            is Field.Vibration -> VibrationField(field, model, open == field.key) { toggleOpen(field.key) }
            is Field.Special -> when (field.kind) {
                Field.Kind.CONNECTIONS -> ConnectionsField(model)
                Field.Kind.TOGGLES -> TogglesField(model)
                Field.Kind.LEARNED_WORDS -> LearnedWordsField(model)
                Field.Kind.SHORTCUTS -> ShortcutsField(model, open == field.name) { toggleOpen(field.name) }
                Field.Kind.ALTERNATES -> AlternatesField(model, open == field.name) { toggleOpen(field.name) }
                Field.Kind.SYMBOL_PAGES -> SymbolPagesField(model, open == field.name) { toggleOpen(field.name) }
                Field.Kind.KEY_PREVIEW -> KeyPreviewField(model)
                Field.Kind.STATUS_DEMO -> if (!hasNumbers) Box(Modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = ROW_PADDING), contentAlignment = Alignment.Center) { StatusDemo(model) }
            }
            is Field.Number -> Unit
        }
        index++
    }
}

// Mirrors FONT_BATTERY_PERCENT in Preferences.kt and batteryPercentFont in bubble/Appearance.kt.
private fun batteryPercentFace(option: Int, model: SettingsModel) = when (option) {
    1 -> Faces.glowtone
    2 -> Faces.neonShine
    3 -> Faces.neonSpark
    else -> Faces.stack(model.value("fontStatus"))
}

@Composable
private fun DropdownRow(name: String, labels: List<String>, chosen: Int, styleOf: (Int) -> TextStyle = { Type.value }, onChoose: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = ROW_PADDING), verticalAlignment = Alignment.CenterVertically) {
        SettingName(name, Modifier.weight(1f).padding(end = 12.dp))
        Dropdown(labels.getOrElse(chosen) { "" }, labels, chosen, styleOf = styleOf, onChoose = onChoose)
    }
}

// Every face the fonts can take, family and weight in one list, each written in itself.
private val FACE_NAMES = FONT_FAMILIES.flatMap { family -> family.variants.map { variant -> if (family.variants.size > 1) "${family.name} $variant" else family.name } }

// The face is picked from the dropdown; the name or the arrow opens the size.
@Composable
private fun FontField(field: Field.Font, model: SettingsModel, isOpen: Boolean, onToggle: () -> Unit) {
    val face = model.value(field.key)
    val size = model.value(field.sizeKey)
    val offset = if (field.inheritsPunchPill) 1 else 0
    val names = (if (field.inheritsPunchPill) listOf("$PUNCH_PILL font") else emptyList()) + FACE_NAMES
    val styleOf: (Int) -> TextStyle = { option -> if (option < offset) Type.value else Type.value.copy(fontFamily = Faces.stack(option - offset)) }
    val chosen = (face + offset).coerceIn(names.indices)
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(start = CARD_INSET, end = 6.dp, top = ROW_PADDING, bottom = ROW_PADDING), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).pressable(pressedScale = 0.98f, onClick = onToggle).padding(end = 12.dp)) {
                SettingName(field.name)
                BasicText("$size%", style = Type.value.copy(color = if (isOpen) LocalAccent.current else Ink.textMuted))
            }
            Dropdown(names[chosen], names, chosen, styleOf = styleOf) { model.set(field.key, it - offset) }
            Box(Modifier.pressable(onClick = onToggle).padding(start = 2.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)) { ExpandArrow(isOpen) }
        }
        androidx.compose.animation.AnimatedVisibility(isOpen, enter = OPEN_DOWN, exit = CLOSE_UP) {
            PropertyEditor(listOf(Property("Size", size, model.default(field.sizeKey), 50, 200, step = 5, unit = "%", onChange = { model.set(field.sizeKey, it) })))
        }
    }
}

// Mirrors StatusSlotContent, GenerationReading and MiniBattery in bubble/Bubbles.kt: each mark at the size the status pill draws it, so a change reads here before it reaches the bar.
@Composable
private fun StatusDemo(model: SettingsModel) {
    val bare = if (model.value("sidePills") == 0) model.value("sidePillsSize") / 100f else 1f
    val height = model.value("sideHeightDp").toFloat()
    fun glyphSize(key: String) = (height - 13f) * bare * model.value(key) / 100f
    val ink = Ink.textBright
    Row(
        Modifier.clip(Shapes.capsule).background(Color.Black).border(1.dp, Ink.border, Shapes.capsule).height(maxOf(height, 24f).dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        listOf(
            "iconSizeUsb" to com.v.island.bubble.Glyphs.usb,
            "iconSizeHotspot" to com.v.island.bubble.Glyphs.hotspot,
            "iconSizeBluetooth" to com.v.island.bubble.Glyphs.bluetooth,
            "iconSizeZen" to com.v.island.bubble.Glyphs.zen,
            "iconSizeWifi" to com.v.island.bubble.Glyphs.wifi,
            "iconSizeEthernet" to com.v.island.bubble.Glyphs.ethernet,
            "iconSizeMobile" to com.v.island.bubble.Glyphs.mobile,
        ).forEach { (key, glyph) -> com.v.island.bubble.GlyphIcon(glyph, ink, Modifier.size(glyphSize(key).dp)) }
        // Mirrors GENERATION_INK in bubble/Bubbles.kt: the type's letters stand as tall as the bars.
        val generationInk = glyphSize("iconSizeGeneration") * 16f / 24f
        BasicText("5G", style = TextStyle(fontFamily = Faces.stack(model.value("fontStatus")), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = (generationInk / CAP_SHARE).sp, color = ink), modifier = Modifier.padding(start = 3.dp))
        val battery = (height - 8f) * bare * model.value("iconSizeBattery") / 100f
        val fill = if (model.value("statusBatteryWhite") == 1) Ink.textBright else Ink.granted
        Box(Modifier.padding(start = 3.dp).size((battery * 1.15f).dp, (battery * 0.62f).dp).border(1.dp, Ink.textBright.copy(alpha = 0.8f), RoundedCornerShape(30)).padding(2.dp), contentAlignment = Alignment.CenterStart) {
            Box(Modifier.fillMaxWidth(DEMO_CHARGE).height((battery * 0.62f - 4f).coerceAtLeast(1f).dp).clip(RoundedCornerShape(30)).background(fill))
            if (model.value("statusBatteryPercent") != 0) BasicText(
                "${(DEMO_CHARGE * 100).toInt()}",
                style = TextStyle(fontFamily = batteryPercentFace(model.value("fontBatteryPercent"), model), fontSize = (battery * 0.42f).sp, color = Color.Black, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

private const val CAP_SHARE = 0.72f
private const val DEMO_CHARGE = 0.72f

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
            ExpandArrow(isOpen)
        }
        androidx.compose.animation.AnimatedVisibility(isOpen, enter = OPEN_DOWN, exit = CLOSE_UP) {
            Column(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ColorWheel(hsv[0], hsv[1], hsv[2], onPick = { hue, saturation ->
                    model.set(field.key, rgbOf(floatArrayOf(hue, saturation, if (hsv[2] < 0.05f) 1f else hsv[2])))
                })
                HexEntry(rgb) { model.set(field.key, it) }
                PropertyEditor(colourProperties(field.key, field.alphaKey, model, hsv, defaultHsv))
                ConfirmButton("Reset colour", Modifier.padding(horizontal = CARD_INSET).fillMaxWidth()) {
                    model.set(field.key, model.default(field.key))
                    field.alphaKey?.let { model.set(it, model.default(it)) }
                }
            }
        }
    }
}

@Composable
fun AccentColourEditor(model: SettingsModel) {
    val key = "accentColor"
    val rgb = model.value(key)
    val hsv = hsvOf(rgb)
    PropertyEditor(
        colourProperties(key, null, model, hsv, hsvOf(model.default(key))),
        preview = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ColorWheel(hsv[0], hsv[1], hsv[2], onPick = { hue, saturation ->
                    model.set(key, rgbOf(floatArrayOf(hue, saturation, if (hsv[2] < 0.05f) 1f else hsv[2])))
                })
                HexEntry(rgb) { model.set(key, it) }
            }
        },
    )
}

private fun colourProperties(key: String, alphaKey: String?, model: SettingsModel, hsv: FloatArray, defaultHsv: FloatArray) = buildList {
    add(Property("Brightness", (hsv[2] * 100).roundToInt(), (defaultHsv[2] * 100).roundToInt(), 0, 100, unit = "%", onChange = { model.set(key, rgbOf(floatArrayOf(hsv[0], hsv[1], it / 100f))) }))
    alphaKey?.let { alphaKey -> add(Property("Opacity", model.value(alphaKey), model.default(alphaKey), 0, 100, unit = "%", onChange = { model.set(alphaKey, it) })) }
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

@Composable
private fun ConnectionsField(model: SettingsModel) {
    val shown = model.connections.split(',').filter { entry -> CONNECTIONS.any { it.first == entry } }
    OrderedPicker(
        shown, CONNECTIONS.map { it.first }.filter { it !in shown }, Preferences.CONNECTIONS_DEFAULT.split(','),
        labelOf = { name -> CONNECTIONS.first { it.first == name }.second },
        glyphOf = { com.v.island.bubble.connectionGlyph(it) },
        onSave = model::saveConnections,
        columns = CONNECTION_COLUMNS,
    )
}

/* The toggle row was fixed in code, comdirect included, so neither its order nor its app could be chosen; it is picked here as the connections are, and any app can stand in it as an opener. */
@Composable
private fun TogglesField(model: SettingsModel) {
    val context = LocalContext.current
    val shown = model.toggles.split(',').filter { entry -> TOGGLES.any { it.first == entry } || entry.startsWith(Preferences.APP_TOGGLE) }
    val currentShown by rememberUpdatedState(shown)
    var isPicking by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val apps = remember { com.v.island.AppIcons.launchable(context) }
    OrderedPicker(
        shown, TOGGLES.map { it.first }.filter { it !in shown }, Preferences.TOGGLES_DEFAULT.split(','),
        labelOf = { name ->
            if (name.startsWith(Preferences.APP_TOGGLE)) com.v.island.AppIcons.label(context, name.removePrefix(Preferences.APP_TOGGLE))
            else TOGGLES.first { it.first == name }.second
        },
        glyphOf = { if (it.startsWith(Preferences.APP_TOGGLE)) null else com.v.island.bubble.knobGlyph(it, true) },
        onSave = model::saveToggles,
    ) {
        SettingsButton(if (isPicking) "Done" else "Add an app", Modifier.fillMaxWidth()) { isPicking = !isPicking }
        androidx.compose.animation.AnimatedVisibility(isPicking, enter = OPEN_DOWN, exit = CLOSE_UP) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TextEntry(query, "Search apps", Modifier.fillMaxWidth()) { query = it }
                apps.filter { query.isBlank() || it.first.contains(query.trim(), ignoreCase = true) }
                    .filter { Preferences.APP_TOGGLE + it.second !in currentShown }
                    .take(APP_ROWS)
                    .forEach { (label, packageName) ->
                        key(packageName) {
                            Row(
                                Modifier.fillMaxWidth().pressable { model.saveToggles(currentShown + (Preferences.APP_TOGGLE + packageName)) }.padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val icon = remember(packageName) { com.v.island.AppIcons.icon(context, packageName) }
                                if (icon != null) androidx.compose.foundation.Image(icon, null, Modifier.size(32.dp).clip(CircleShape))
                                FadingText(label, Type.value.copy(color = Ink.textBright), Modifier.weight(1f).padding(start = 12.dp))
                                BasicText("+", style = Type.value.copy(color = Ink.textMuted))
                            }
                        }
                    }
            }
        }
    }
}

// A tap hides or shows an entry; a long press picks it up and the drop puts it where it lands.
/* The picker was a grid of bare names on tinted capsules that looked nothing like the Dashboard; each entry stands as the Dashboard draws it, a dark circle with its glyph in colour, in order, and the rest wait underneath to be added. */
@Composable
private fun OrderedPicker(
    shown: List<String>,
    hidden: List<String>,
    default: List<String>,
    labelOf: (String) -> String,
    glyphOf: (String) -> com.v.island.bubble.Glyph?,
    onSave: (List<String>) -> Unit,
    columns: Int = PICKER_COLUMNS,
    extra: @Composable () -> Unit = {},
) {
    val currentShown by rememberUpdatedState(shown)
    var cell by remember { mutableStateOf(IntOffset(1, 1)) }
    var dragged by remember { mutableStateOf<String?>(null) }
    var drag by remember { mutableStateOf(Offset.Zero) }
    Column(Modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = ROW_PADDING), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SettingName("Shown", Modifier.weight(1f))
            BasicText("${shown.size} · tap hides, hold moves", style = Type.value)
        }
        shown.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(PICKER_GAP)) {
                row.forEach { entry ->
                    key(entry) {
                        PickerTile(
                            entry, labelOf(entry), glyphOf(entry), true,
                            Modifier
                                .weight(1f)
                                .onSizeChanged { cell = IntOffset(it.width, it.height) }
                                .zIndex(if (dragged == entry) 1f else 0f)
                                .graphicsLayer {
                                    if (dragged == entry) {
                                        translationX = drag.x
                                        translationY = drag.y
                                        scaleX = 1.08f
                                        scaleY = 1.08f
                                    }
                                }
                                .pointerInput(entry) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { dragged = entry; drag = Offset.Zero },
                                        onDrag = { change, amount -> change.consume(); drag += amount },
                                        onDragEnd = {
                                            val list = currentShown.toMutableList()
                                            val from = list.indexOf(entry)
                                            val gap = PICKER_GAP.toPx()
                                            val to = (from + (drag.x / (cell.x + gap)).roundToInt() + (drag.y / (cell.y + gap)).roundToInt() * columns).coerceIn(0, list.size - 1)
                                            list.removeAt(from)
                                            list.add(to, entry)
                                            onSave(list)
                                            dragged = null
                                        },
                                        onDragCancel = { dragged = null },
                                    )
                                },
                        ) { onSave(currentShown - entry) }
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (hidden.isNotEmpty()) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.border))
            SettingName("Add")
            hidden.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(PICKER_GAP)) {
                    row.forEach { entry ->
                        key(entry) { PickerTile(entry, labelOf(entry), glyphOf(entry), false, Modifier.weight(1f)) { onSave(currentShown + entry) } }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        extra()
        if (shown != default) ConfirmButton("Reset to default", Modifier.fillMaxWidth()) { onSave(default) }
    }
}

@Composable
private fun PickerTile(entry: String, label: String, glyph: com.v.island.bubble.Glyph?, isShown: Boolean, modifier: Modifier, onTap: () -> Unit) {
    val context = LocalContext.current
    val tint = com.v.island.vas.Palette.toggles[entry] ?: Ink.textBright
    val ink by animateColorAsState(if (isShown) tint else Ink.textFaint, tween(Tempo.STATE_MS), label = "picker-ink")
    val presence by androidx.compose.animation.core.animateFloatAsState(if (isShown) 1f else 0.55f, tween(Tempo.STATE_MS), label = "picker-presence")
    Column(modifier.pressable(onClick = onTap).graphicsLayer { alpha = presence }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.size(PICKER_CIRCLE).clip(CircleShape).background(PICKER_FILL).border(1.dp, Ink.border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (glyph != null) com.v.island.bubble.GlyphIcon(glyph, ink, Modifier.size(PICKER_CIRCLE * 0.46f))
            else {
                val icon = remember(entry) { com.v.island.AppIcons.icon(context, entry.removePrefix(Preferences.APP_TOGGLE)) }
                if (icon != null) androidx.compose.foundation.Image(icon, null, Modifier.size(PICKER_CIRCLE * 0.62f).clip(CircleShape))
            }
        }
        FadingText(label, Type.value.copy(fontSize = 11.sp, color = if (isShown) Ink.textBright else Ink.textFaint))
    }
}

private const val PICKER_COLUMNS = 4
// Mirrors the two connections a row in Connections in bubble/DashboardView.kt.
private const val CONNECTION_COLUMNS = 2
private const val APP_ROWS = 40
private val PICKER_GAP = 8.dp
private val PICKER_CIRCLE = 52.dp
/* Mirrors Appearance.pillFill at its default, so a tile here reads as the Dashboard button it stands for. */
private val PICKER_FILL = Color(0f, 0f, 0f, 0.7f)

@Composable
private fun LearnedWordsField(model: SettingsModel) {
    var isCleared by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = ROW_PADDING), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            SettingName("Learned words")
            BasicText(if (isCleared) "cleared" else "words, aim and spread", style = Type.value)
        }
        ConfirmButton("Clear") {
            model.panel.clearLearnedWords()
            isCleared = true
        }
    }
}

// The empty row for a new shortcut stood under every saved one, out of sight once there were a few; it stands at the top, and each row keeps its own id so the row being typed in stays focused as a fresh empty one opens above it.
@Composable
private fun ShortcutsField(model: SettingsModel, isOpen: Boolean, onToggle: () -> Unit) {
    var nextId by remember { mutableIntStateOf(0) }
    val rows = remember { mutableStateListOf<Triple<Int, String, String>>().apply { add(Triple(nextId++, "", "")); model.shortcuts.forEach { (shortcut, text) -> add(Triple(nextId++, shortcut, text)) } } }
    val count = rows.count { it.second.isNotEmpty() && it.third.isNotEmpty() }
    val save = { model.saveShortcuts(rows.map { it.second to it.third }) }
    ExpandRow("Text shortcuts", if (count == 0) "none" else "$count shortcut${if (count == 1) "" else "s"}", isOpen, onToggle) {
        rows.forEach { row ->
            key(row.first) {
                val (id, shortcut, text) = row
                Row(Modifier.fillMaxWidth().padding(horizontal = CARD_INSET), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    val update: (String, String) -> Unit = { nextShortcut, nextText ->
                        val index = rows.indexOfFirst { it.first == id }
                        rows[index] = Triple(id, nextShortcut, nextText)
                        if (index == 0 && (nextShortcut.isNotEmpty() || nextText.isNotEmpty())) rows.add(0, Triple(nextId++, "", ""))
                        save()
                    }
                    TextEntry(shortcut, "shortcut", Modifier.weight(1f)) { update(it.filterNot(Char::isWhitespace), text) }
                    TextEntry(text, "replaced by", Modifier.weight(1.4f)) { update(shortcut, it) }
                    if (rows.first().first != id) {
                        val confirm = rememberConfirm()
                        Box(Modifier.confirmArea(confirm).pressable {
                            confirm.press {
                                rows.removeAll { it.first == id }
                                save()
                            }
                        }.padding(6.dp)) {
                            if (confirm.isArmed) BasicText("DELETE", style = Type.label.copy(color = Ink.danger)) else StrokeGlyph(Glyphs.MINUS, Ink.danger, 18.dp)
                        }
                    }
                }
            }
        }
    }
}

private const val CHOICE_COLUMNS = 8

// A change to the keys could only be seen by leaving settings for another app's text field; the keyboard opens on the page itself, through the editor the app's root holds.
@Composable
private fun KeyboardTryField() {
    val tester = LocalKeyboardTry.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    Box(Modifier.fillMaxWidth().padding(CARD_INSET)) {
        SettingsButton(if (tester.isOpen) "Close keyboard" else "Try keyboard", Modifier.fillMaxWidth(), ink = LocalAccent.current) {
            if (tester.isOpen) {
                keyboard?.hide()
                focusManager.clearFocus()
            } else {
                tester.focus.requestFocus()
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
    ExpandRow("Swipe characters", if (chosen.isEmpty()) "Samsung" else "${chosen.size} changed", isOpen, onToggle) {
        CharacterBoard(
            rows = keyRows.map { row -> row.map { (text, _) -> text to alternateOf(text) } },
            selected = selected,
            isChanged = { row, index -> keyRows[row][index].first in chosen },
            current = alternateOf(selectedKey),
            onSelect = { row, index -> selected = row to index },
            onChoose = { character -> model.saveAlternates(if (character == defaults[selectedKey]) chosen - selectedKey else chosen + (selectedKey to character)) },
            hasNone = true,
        )
        ConfirmButton("Reset all", Modifier.padding(horizontal = CARD_INSET).fillMaxWidth()) { model.saveAlternates(emptyMap()) }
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
        ConfirmButton("Reset all", Modifier.padding(horizontal = CARD_INSET).fillMaxWidth()) { model.saveSymbolPages(defaults, isDefault = true) }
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
            SettingName("Character positions", Modifier.weight(1f))
            ConfirmButton("Reset", ink = if (isAtDefault) Ink.textFaint else LocalAccent.current) { offsetKeys.forEach { model.set(it, model.default(it)) } }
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
