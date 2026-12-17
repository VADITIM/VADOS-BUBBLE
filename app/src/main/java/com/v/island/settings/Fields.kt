package com.v.island.settings

import androidx.compose.ui.graphics.Color

enum class Screen(val title: String, val accent: Color, val glyph: String) {
    SYSTEM("System", Color(0xFF5A9BFF), Glyphs.SYSTEM),
    GENERAL("General", Color(0xFF5BFD5B), Glyphs.GENERAL),
    DASHBOARD("Dashboard", Color(0xFF00C8FF), Glyphs.DASHBOARD),
    KEYBOARD("Keyboard", Color(0xFFB26BFF), Glyphs.KEYBOARD),
    LAUNCHER("Launcher", Color(0xFFFF5FA2), Glyphs.LAUNCHER),
    MOTION("Motion", Color(0xFFFF4A12), Glyphs.MOTION),
    DEBUG("Debug", Color(0xFFFFB020), Glyphs.DEBUG),
}

sealed class Field(val screen: Screen, val group: String, val section: String?) {
    class Number(screen: Screen, group: String, section: String?, val key: String, val name: String, val min: Int, val max: Int, val step: Int = 1, val scale: Int = 1, val unit: String = "") : Field(screen, group, section)
    class Toggle(screen: Screen, group: String, section: String?, val key: String, val name: String) : Field(screen, group, section)
    class Choice(screen: Screen, group: String, section: String?, val key: String, val name: String, val labels: List<String>) : Field(screen, group, section)
    class Menu(screen: Screen, group: String, section: String?, val key: String, val name: String, val labels: List<String>) : Field(screen, group, section)
    class Font(screen: Screen, group: String, section: String?, val key: String, val sizeKey: String, val name: String, val inheritsPunchPill: Boolean = false) : Field(screen, group, section)
    class Colour(screen: Screen, group: String, section: String?, val key: String, val name: String, val alphaKey: String? = null) : Field(screen, group, section)
    class Vibration(screen: Screen, group: String, section: String?, val key: String, val strengthKey: String, val name: String) : Field(screen, group, section)
    class Special(screen: Screen, group: String, section: String?, val kind: Kind, val name: String = "") : Field(screen, group, section)

    enum class Kind { CONNECTIONS, TOGGLES, LEARNED_WORDS, SHORTCUTS, ALTERNATES, SYMBOL_PAGES, KEY_PREVIEW, STATUS_DEMO }
}

// Mirrors Faces.stack: the index a font preference holds has to mean the same face on every side.
class FontFamilyEntry(val name: String, val variants: List<String>, val start: Int)

val FONT_FAMILIES: List<FontFamilyEntry> = run {
    var cursor = 0
    listOf(
        "Mono" to listOf("Regular"),
        "System" to listOf("Regular"),
        "Audiowide" to listOf("Regular"),
        "Wosker" to listOf("Regular"),
        "Striker" to listOf("Regular"),
        "Clash Display" to listOf("Extralight", "Light", "Regular", "Medium", "Semibold", "Bold"),
        "General Sans" to listOf("Extralight", "Extralight Italic", "Light", "Light Italic", "Regular", "Italic", "Medium", "Medium Italic", "Semibold", "Semibold Italic", "Bold", "Bold Italic"),
        "Tanker" to listOf("Regular"),
    ).map { (name, variants) -> FontFamilyEntry(name, variants, cursor).also { cursor += variants.size } }
}


// Mirrors KeyFeel in keyboard/KeyFeel.kt, in the same order: a vibration preference is an index into this list.
val KEY_FEELS = listOf("Off", "Tick", "Soft tick", "Click", "Double", "Triple", "Bubble", "Rise", "Fall", "Spin", "Thud")

// Mirrors Dashboard.CONNECTIONS and Preferences.CONNECTIONS_DEFAULT.
val CONNECTIONS = listOf("hotspot" to "Hotspot", "plane" to "Flight", "mobile" to "Mobile", "gps" to "Location", "wifi" to "Wi-Fi", "bluetooth" to "Bluetooth", "nfc" to "NFC", "usb" to "USB", "quickshare" to "Quick Share", "sound" to "Sound", "dnd" to "Do not disturb", "rotate" to "Auto rotate", "saver" to "Power saving", "dark" to "Dark mode", "augenkomfort" to "Eye comfort", "dim" to "Extra dim", "datasaver" to "Data saver", "aod" to "Always On Display", "audiobroadcast" to "Audio broadcast", "linkwindows" to "Link to Windows", "multicontrol" to "Multi control", "musicshare" to "Music Share", "nearby" to "Nearby devices", "dex" to "Wireless DeX")

// Mirrors Dashboard.KNOBS and Preferences.TOGGLES_DEFAULT.
val TOGGLES = listOf("augenkomfort" to "Eye comfort", "modus" to "Modes", "dim" to "Extra dim", "recording" to "Screen recorder", "rotate" to "Auto rotate", "mic" to "Microphone", "saver" to "Power saving", "comdirect" to "comdirect", "torch" to "Torch", "dnd" to "Do not disturb", "dark" to "Dark mode", "aod" to "Always On Display", "nfc" to "NFC", "qr" to "Scan QR code", "wificalling" to "Wi-Fi Calling", "securewifi" to "Secure Wi-Fi", "calltext" to "Call & text on other devices", "batteryprotection" to "Battery protection", "performance" to "Performance profile", "powershare" to "Wireless power sharing")

// The choosable characters stood in one unsorted run, so a symbol had to be hunted for; they are grouped by kind.
val CHARACTER_GROUPS: List<Pair<String, List<String>>> = listOf(
    "Digits" to "1234567890",
    "Punctuation" to ".,:;!?¿¡…'\"-_–—·•/\\|&@#*",
    "Brackets" to "()[]{}<>«»‹›",
    "Quotes and accents" to "“”„‚‘’`´^¨~",
    "Maths" to "+−=≠≈±×÷%‰≤≥∞√∑∏∫∆π∂∅∈∩∪¬",
    "Currency" to "\$€£¥¢₩₹₿₽₺₴₱₦",
    "Superscripts and fractions" to "¹²³⁴⁰ⁿ½⅓⅔¼¾⅛°′″",
    "Marks" to "§¶©®™℠†‡µ№℃℉",
    "Arrows" to "←→↑↓↔↕↖↗↘↙⇐⇒⇔↩↪",
    "Shapes" to "★☆♥♡♦♣♠●○■□▲△▼▽◆◇✓✔✗✘✦",
    "Letters" to "ßæøåœçñéèêëáàâäíìîïóòôöúùûüÿšžđ",
).map { (name, characters) -> name to characters.codePoints().toArray().map { String(Character.toChars(it)) } }

// Mirrors KeyCap in keyboard/Keyboard.kt: the limits keep a dragged character on its key.
val POSITION_LIMITS = mapOf(
    "keyboardCharacterX" to (-12..12),
    "keyboardCharacterY" to (-16..16),
    "keyboardAlternateX" to (-22..4),
    "keyboardAlternateY" to (-3..30),
)

val STATES = listOf(
    "Base" to listOf("idle" to "Idle", "clear" to "Clear", "reset" to "Reset"),
    "Mods" to listOf("media" to "Media", "timer" to "Timer", "call" to "Call", "recording" to "Recording", "download" to "Download", "upload" to "Upload", "remove-mod" to "Remove mod", "add-mod" to "Add mod"),
    "Alerts" to listOf("alert" to "Alert", "alert-stacking" to "Two from one sender"),
)

const val PUNCH_PILL = "Punch Pill"

private fun iconSize(key: String, name: String) = Field.Number(Screen.GENERAL, "Clock and Status", "Status icons", key, name, 50, 200, step = 5, unit = "%")
private fun shift(section: String, xKey: String, yKey: String, prefix: String = "") = listOf(
    Field.Number(Screen.DASHBOARD, "Modules", section, xKey, "${prefix}X-Position", -300, 300, unit = "dp"),
    Field.Number(Screen.DASHBOARD, "Modules", section, yKey, "${prefix}Y-Position", -300, 300, unit = "dp"),
).toTypedArray()
private fun keyWidth(key: String, name: String, min: Int, max: Int) = Field.Number(Screen.KEYBOARD, "Layout & Visuals", "Keys", key, name, min, max, scale = 10, unit = "keys")
// Mirrors IDLE_MOD_FONTS and EXPANDED_MOD_FONTS in Preferences.kt.
private val MOD_NAMES = mapOf("Media" to "Media", "Timer" to "Timer", "Trip" to "Navigation", "Torch" to "Torch", "Transfer" to "Transfer")
private fun modFonts(section: String, fonts: Map<String, Pair<String, String>>) = fonts.map { (mod, keys) -> Field.Font(Screen.GENERAL, PUNCH_PILL, section, keys.first, keys.second, MOD_NAMES.getValue(mod), inheritsPunchPill = true) }.toTypedArray()

// Mirrors the keys in Preferences.kt.
val FIELDS: List<Field> = run {
    val general = Screen.GENERAL
    val clock = "Clock and Status"
    val setup = "Setup & Vibration"
    val layout = "Layout & Visuals"
    listOf(
        Field.Number(general, PUNCH_PILL, "Position and size", "verticalOffsetDp", "Y-Position", 0, 200, unit = "dp"),
        Field.Number(general, PUNCH_PILL, "Position and size", "widthDp", "Width", 0, 400, unit = "dp"),
        Field.Number(general, PUNCH_PILL, "Position and size", "heightDp", "Height", 0, 120, unit = "dp"),
        Field.Number(general, PUNCH_PILL, "Position and size", "modWidthDp", "Mod width", 0, 300, unit = "dp"),
        Field.Font(general, PUNCH_PILL, "Type", "fontMain", "fontSizeMain", PUNCH_PILL),
        *modFonts("Idle Mod", com.v.island.Preferences.IDLE_MOD_FONTS),
        *modFonts("Expanded Mod", com.v.island.Preferences.EXPANDED_MOD_FONTS),
        Field.Font(general, PUNCH_PILL, "Expanded Mod", "fontNotificationHeading", "fontSizeNotificationHeading", "Alert heading"),
        Field.Font(general, PUNCH_PILL, "Expanded Mod", "fontNotificationContent", "fontSizeNotificationContent", "Alert text"),
        Field.Choice(general, PUNCH_PILL, "Alerts", "notificationIdentity", "App identity", listOf("Icon", "Name", "Both")),
        Field.Toggle(general, PUNCH_PILL, "Alerts", "lockNotes", "Lock screen notifications"),
        Field.Toggle(general, PUNCH_PILL, "Alerts", "lockPills", "Lock notifications as pills"),
        Field.Toggle(general, PUNCH_PILL, "Alerts", "wakeToLock", "Wake to the lock screen instead of always-on"),
        Field.Number(general, PUNCH_PILL, "Alerts", "alertDwellTenths", "Alert stands for", 5, 200, step = 5, scale = 10, unit = "s"),

        Field.Number(general, clock, "Position and size", "sideVerticalOffsetDp", "Y-Position", 0, 200, unit = "dp"),
        Field.Number(general, clock, "Position and size", "sideWidthDp", "Minimum width", 0, 200, unit = "dp"),
        Field.Number(general, clock, "Position and size", "sideHeightDp", "Height", 0, 120, unit = "dp"),
        // Mirrors DATE_FORMATS in js/clock.js, in the same order, each written as it reads on 28 September 2026.
        Field.Menu(general, clock, "Clock", "dateFormat", "Date format", listOf("Mo, 28.9.", "28.9.", "28.09.", "28.09.26", "28.09.2026", "28/09/26", "28/09/2026", "28-09-26", "28-09-2026", "28 Sep", "28 Sep 2026", "28. September 2026", "Mo, 28.09.26", "Mo 28 Sep", "Montag, 28.9.")),
        Field.Toggle(general, clock, "Clock", "weatherFahrenheit", "Weather in Fahrenheit"),
        Field.Font(general, clock, "Clock", "fontClock", "fontSizeClock", "Clock font"),
        Field.Special(general, clock, "Status icons", Field.Kind.STATUS_DEMO),
        // Mirrors StatusIcon in StatusBubble.kt: one size per icon the status bubble draws.
        iconSize("iconSizeUsb", "USB"),
        iconSize("iconSizeHotspot", "Hotspot"),
        iconSize("iconSizeBluetooth", "Bluetooth"),
        iconSize("iconSizeZen", "Focus mode"),
        iconSize("iconSizeWifi", "Wifi"),
        iconSize("iconSizeEthernet", "Ethernet"),
        iconSize("iconSizeMobile", "Network"),
        iconSize("iconSizeGeneration", "Data connectivity"),
        iconSize("iconSizeBattery", "Battery"),
        Field.Font(general, clock, "Status icons", "fontStatus", "fontSizeStatus", "Status font"),
        Field.Special(general, clock, "Battery", Field.Kind.STATUS_DEMO),
        Field.Choice(general, clock, "Battery", "statusBatteryWhite", "Battery colour", listOf("Colour", "White")),
        Field.Toggle(general, clock, "Battery", "statusBatteryPercent", "Battery percentage"),
        // Mirrors FONT_BATTERY_PERCENT in Preferences.kt.
        Field.Menu(general, clock, "Battery", "fontBatteryPercent", "Percentage font", listOf("Status font", "Glowtone", "Neon Shine", "Neon Spark")),

        Field.Number(general, "Behaviour", "Glass", "blurRadius", "Bubble blur", 0, 60),
        Field.Number(general, "Behaviour", "Glass", "backgroundAlpha", "Alpha", 0, 100, unit = "%"),

        Field.Number(Screen.DASHBOARD, "Dashboard", "Backdrop", "scrimBlurRadius", "Blur", 0, 150),
        Field.Toggle(Screen.DASHBOARD, "Dashboard", "Backdrop", "quickDividers", "Dividers"),
        Field.Special(Screen.DASHBOARD, "Dashboard", "Connections", Field.Kind.CONNECTIONS, "Connections"),
        Field.Special(Screen.DASHBOARD, "Dashboard", "Toggles", Field.Kind.TOGGLES, "Toggles"),
        // Mirrors DashboardGroup in bubble/Appearance.kt and the SHIFT_ and SIZE_BATTERY keys in Preferences.kt.
        *shift("Battery", "shiftBatteryX", "shiftBatteryY"),
        Field.Number(Screen.DASHBOARD, "Modules", "Battery", "sizeBatteryWidth", "Width", -120, 120, unit = "dp"),
        Field.Number(Screen.DASHBOARD, "Modules", "Battery", "sizeBatteryHeight", "Height", -120, 120, unit = "dp"),
        Field.Font(Screen.DASHBOARD, "Modules", "Battery", "fontBattery", "fontSizeBattery", "Battery font"),
        *shift("Now pill", "shiftNowX", "shiftNowY"),
        *shift("Now pill", "shiftNowOpenX", "shiftNowOpenY", "Expanded "),
        *shift("Connections", "shiftConnectionsX", "shiftConnectionsY"),
        *shift("Toggles", "shiftTogglesX", "shiftTogglesClosedY"),
        Field.Number(Screen.DASHBOARD, "Modules", "Toggles", "shiftTogglesCallClosedY", "Y in a call", -300, 300, unit = "dp"),
        *shift("Toggles", "shiftTogglesOpenX", "shiftTogglesOpenY", "Expanded "),
        Field.Number(Screen.DASHBOARD, "Modules", "Toggles", "shiftTogglesCallOpenY", "Expanded Y in a call", -300, 300, unit = "dp"),
        *shift("Weather", "shiftWeatherX", "shiftWeatherY"),
        *shift("Sliders", "shiftSlidersX", "shiftSlidersY"),
        *shift("Data usage", "shiftDataX", "shiftDataY"),

        Field.Toggle(Screen.KEYBOARD, setup, "Keyboard", "keyboardEnabled", "VAD/OS Keyboard"),
        Field.Toggle(Screen.KEYBOARD, setup, "Typing", "keyboardAutoCapitalise", "Auto capitalisation"),
        Field.Special(Screen.KEYBOARD, setup, "Typing", Field.Kind.LEARNED_WORDS),
        Field.Special(Screen.KEYBOARD, setup, "Typing", Field.Kind.SHORTCUTS, "Text shortcuts"),
        // Mirrors the KEYBOARD_VIBRATION keys in Preferences.kt and FeelFor in keyboard/KeyFeel.kt.
        Field.Vibration(Screen.KEYBOARD, setup, "Vibration", "keyboardVibration", "keyboardVibrationStrength", "Keys"),
        Field.Vibration(Screen.KEYBOARD, setup, "Vibration", "keyboardVibrationSpace", "keyboardVibrationSpaceStrength", "Space and cursor"),
        Field.Vibration(Screen.KEYBOARD, setup, "Vibration", "keyboardVibrationFunction", "keyboardVibrationFunctionStrength", "Function keys"),
        Field.Vibration(Screen.KEYBOARD, setup, "Vibration", "keyboardVibrationSwipe", "keyboardVibrationSwipeStrength", "Swipe down"),
        Field.Vibration(Screen.KEYBOARD, setup, "Vibration", "keyboardVibrationTwoFingers", "keyboardVibrationTwoFingersStrength", "Two-finger copy and paste"),
        Field.Special(Screen.KEYBOARD, layout, "Characters", Field.Kind.ALTERNATES, "Swipe characters"),
        Field.Special(Screen.KEYBOARD, layout, "Characters", Field.Kind.SYMBOL_PAGES, "Symbol keys"),
        Field.Special(Screen.KEYBOARD, layout, "Characters", Field.Kind.KEY_PREVIEW),
        // Mirrors KEYBOARD_AUTO_CAPITALISE and the KEYBOARD_*_WIDTH keys in Preferences.kt: widths in tenths of a letter key.
        Field.Number(Screen.KEYBOARD, layout, "Keys", "keyboardKeyHeight", "Key height", 34, 64, unit = "dp"),
        keyWidth("keyboardShiftWidth", "Shift width", 10, 40),
        keyWidth("keyboardBackspaceWidth", "Backspace width", 10, 40),
        keyWidth("keyboardSpaceWidth", "Space width", 30, 90),
        keyWidth("keyboardSwitchWidth", "Symbols key width", 10, 40),
        keyWidth("keyboardEnterWidth", "Enter width", 10, 40),
        Field.Colour(Screen.KEYBOARD, layout, "Colours", "keyboardKeyColor", "Keys", "keyboardKeyAlpha"),
        Field.Colour(Screen.KEYBOARD, layout, "Colours", "keyboardCharacterColor", "Characters"),
        Field.Colour(Screen.KEYBOARD, layout, "Colours", "keyboardAlternateColor", "Swipe characters"),
        Field.Colour(Screen.KEYBOARD, layout, "Colours", "keyboardFunctionColor", "Function keys"),
        Field.Colour(Screen.KEYBOARD, layout, "Colours", "keyboardClipboardColor", "Clipboard icon"),
        Field.Colour(Screen.KEYBOARD, layout, "Colours", "keyboardSuggestionColor", "Most probable word"),
        Field.Colour(Screen.KEYBOARD, layout, "Colours", "keyboardOutlineColor", "Tap outline", "keyboardOutlineAlpha"),
        // Mirrors KEYBOARD_TRANSPARENCY in Preferences.kt and panelTint in keyboard/Keyboard.kt.
        Field.Number(Screen.KEYBOARD, layout, "Panel", "keyboardTransparency", "Transparency", 0, 100, unit = "%"),

        Field.Toggle(Screen.DEBUG, "Zones", null, "alertZoneShown", "Alert pull zone"),
        Field.Toggle(Screen.DEBUG, "Zones", null, "callSliderShown", "Call slider"),
    )
}
