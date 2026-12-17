package com.v.island

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject


object Preferences {

    // Mirrors the Main and Side bubbles sliders in settings/Fields.kt; Main keeps the keys the shared sliders were stored under, so its calibration carries over.
    const val MAIN_WIDTH = "widthDp"
    const val MAIN_HEIGHT = "heightDp"
    const val MAIN_VERTICAL_OFFSET = "verticalOffsetDp"
    const val MOD_WIDTH = "modWidthDp"
    const val SIDE_WIDTH = "sideWidthDp"
    const val SIDE_HEIGHT = "sideHeightDp"
    const val SIDE_VERTICAL_OFFSET = "sideVerticalOffsetDp"
    const val RED = "red"
    const val GREEN = "green"
    const val BLUE = "blue"
    const val BACKGROUND_ALPHA = "backgroundAlpha"

    





    const val ACCENT = "accentColor"

    
    const val BLUR = "blurRadius"

    





    const val SCRIM_BLUR = "scrimBlurRadius"

    
    const val NOTIFICATION_IDENTITY = "notificationIdentity"
    const val NAVIGATION_MODE = "navigationMode"

    





    const val NOW_PUSHES = "nowPushesRow"

    





    const val ALERT_DWELL = "alertDwellTenths"

    const val STATUS_BATTERY_WHITE = "statusBatteryWhite"

    const val STATUS_BATTERY_PERCENT = "statusBatteryPercent"

    const val WEATHER_FAHRENHEIT = "weatherFahrenheit"

    const val QUICK_DIVIDERS = "quickDividers"

    const val LOCK_NOTES = "lockNotes"

    const val SIDE_PILLS = "sidePills"
    const val SIDE_PILLS_SIZE = "sidePillsSize"

    const val ALERT_ZONE_SHOWN = "alertZoneShown"
    const val CALL_SLIDER_SHOWN = "callSliderShown"

    // Mirrors DATE_FORMATS in js/clock.js and the Date format labels in settings/Fields.kt: an index into that list, which is written once on the page's side.
    const val DATE_FORMAT = "dateFormat"
    const val LOCK_PILLS = "lockPills"
    const val WAKE_TO_LOCK = "wakeToLock"

    const val AI_SERVICES = "aiServices"

    // Mirrors the Keyboard labels in settings/Fields.kt and KeyFeel in keyboard/KeyFeel.kt: an index into that list.
    const val KEYBOARD_VIBRATION = "keyboardVibration"
    const val KEYBOARD_VIBRATION_STRENGTH = "keyboardVibrationStrength"
    // Mirrors the Vibration fields in settings/Fields.kt: each kind of touch in keyboard/KeyFeel.kt's FeelFor keeps its own KeyFeel index and strength.
    const val KEYBOARD_VIBRATION_SPACE = "keyboardVibrationSpace"
    const val KEYBOARD_VIBRATION_SPACE_STRENGTH = "keyboardVibrationSpaceStrength"
    const val KEYBOARD_VIBRATION_FUNCTION = "keyboardVibrationFunction"
    const val KEYBOARD_VIBRATION_FUNCTION_STRENGTH = "keyboardVibrationFunctionStrength"
    const val KEYBOARD_VIBRATION_SWIPE = "keyboardVibrationSwipe"
    const val KEYBOARD_VIBRATION_SWIPE_STRENGTH = "keyboardVibrationSwipeStrength"
    const val KEYBOARD_VIBRATION_TWO_FINGERS = "keyboardVibrationTwoFingers"
    const val KEYBOARD_VIBRATION_TWO_FINGERS_STRENGTH = "keyboardVibrationTwoFingersStrength"
    const val KEYBOARD_ENABLED = "keyboardEnabled"
    // Mirrors the Keys and Colours fields and POSITION_LIMITS in settings/Fields.kt: dp, RGB and percentages read by KeyLook in keyboard/Keyboard.kt.
    const val KEYBOARD_KEY_HEIGHT = "keyboardKeyHeight"
    const val KEYBOARD_CHARACTER_X = "keyboardCharacterX"
    const val KEYBOARD_CHARACTER_Y = "keyboardCharacterY"
    const val KEYBOARD_ALTERNATE_X = "keyboardAlternateX"
    const val KEYBOARD_ALTERNATE_Y = "keyboardAlternateY"
    const val KEYBOARD_KEY_COLOR = "keyboardKeyColor"
    const val KEYBOARD_KEY_ALPHA = "keyboardKeyAlpha"
    const val KEYBOARD_CHARACTER_COLOR = "keyboardCharacterColor"
    const val KEYBOARD_ALTERNATE_COLOR = "keyboardAlternateColor"
    const val KEYBOARD_FUNCTION_COLOR = "keyboardFunctionColor"
    const val KEYBOARD_CLIPBOARD_COLOR = "keyboardClipboardColor"
    const val KEYBOARD_SUGGESTION_COLOR = "keyboardSuggestionColor"
    const val KEYBOARD_OUTLINE_COLOR = "keyboardOutlineColor"
    const val KEYBOARD_OUTLINE_ALPHA = "keyboardOutlineAlpha"
    // Mirrors the Typing and Keys fields in settings/Fields.kt: auto capitalisation on or off, and the function keys' widths in tenths of a letter key, read by KeyLook in keyboard/Keyboard.kt.
    const val KEYBOARD_AUTO_CAPITALISE = "keyboardAutoCapitalise"
    const val KEYBOARD_SHIFT_WIDTH = "keyboardShiftWidth"
    const val KEYBOARD_BACKSPACE_WIDTH = "keyboardBackspaceWidth"
    const val KEYBOARD_SPACE_WIDTH = "keyboardSpaceWidth"
    const val KEYBOARD_SWITCH_WIDTH = "keyboardSwitchWidth"
    const val KEYBOARD_ENTER_WIDTH = "keyboardEnterWidth"
    // Mirrors the Colours field and the key preview's background in settings/Fields.kt: how much of the blur shows through the panel's tint, read by KeyLook in keyboard/Keyboard.kt.
    const val KEYBOARD_TRANSPARENCY = "keyboardTransparency"

    const val FONT_CLOCK = "fontClock"
    const val FONT_MAIN = "fontMain"
    const val FONT_STATUS = "fontStatus"
    /* Mirrors the Battery percentage font strip in settings/Fields.kt: 0 is the status font, then Glowtone, Neon Shine and Neon Spark. */
    const val FONT_BATTERY_PERCENT = "fontBatteryPercent"
    const val FONT_BATTERY = "fontBattery"
    const val FONT_STATS = "fontStats"
    const val FONT_CONNECTORS = "fontConnectors"
    const val FONT_NOTIFICATION_HEADING = "fontNotificationHeading"
    const val FONT_NOTIFICATION_CONTENT = "fontNotificationContent"

    const val FONT_SIZE_CLOCK = "fontSizeClock"
    const val FONT_SIZE_MAIN = "fontSizeMain"
    const val FONT_SIZE_STATUS = "fontSizeStatus"
    const val FONT_SIZE_BATTERY = "fontSizeBattery"
    const val FONT_SIZE_STATS = "fontSizeStats"
    const val FONT_SIZE_CONNECTORS = "fontSizeConnectors"
    const val FONT_SIZE_NOTIFICATION_HEADING = "fontSizeNotificationHeading"
    const val FONT_SIZE_NOTIFICATION_CONTENT = "fontSizeNotificationContent"

    // Mirrors Mod in bubble/MainBubble.kt and the Idle Mod and Expanded Mod cards in settings/Fields.kt: a face of -1 is the Punch Pill font, and a size multiplies the Punch Pill size.
    val IDLE_MOD_FONTS = listOf("Timer", "Trip", "Torch").associateWith { "fontIdle$it" to "fontSizeIdle$it" }
    val EXPANDED_MOD_FONTS = listOf("Media", "Timer", "Trip", "Transfer").associateWith { "fontExpanded$it" to "fontSizeExpanded$it" }

    const val ICON_SIZE_USB = "iconSizeUsb"
    const val ICON_SIZE_HOTSPOT = "iconSizeHotspot"
    const val ICON_SIZE_BLUETOOTH = "iconSizeBluetooth"
    const val ICON_SIZE_ZEN = "iconSizeZen"
    const val ICON_SIZE_WIFI = "iconSizeWifi"
    const val ICON_SIZE_ETHERNET = "iconSizeEthernet"
    const val ICON_SIZE_MOBILE = "iconSizeMobile"
    const val ICON_SIZE_GENERATION = "iconSizeGeneration"
    const val ICON_SIZE_BATTERY = "iconSizeBattery"

    // Mirrors GROUPS in tools/dashboard-layout/index.html: each Dashboard group's shift in dp, set live over adb.
    const val SHIFT_BATTERY_X = "shiftBatteryX"
    const val SHIFT_BATTERY_Y = "shiftBatteryY"
    const val SHIFT_WEATHER_X = "shiftWeatherX"
    const val SHIFT_WEATHER_Y = "shiftWeatherY"
    const val SHIFT_DATA_X = "shiftDataX"
    const val SHIFT_DATA_Y = "shiftDataY"
    const val SHIFT_CONNECTIONS_X = "shiftConnectionsX"
    const val SHIFT_CONNECTIONS_Y = "shiftConnectionsY"
    const val SHIFT_SLIDERS_X = "shiftSlidersX"
    const val SHIFT_SLIDERS_Y = "shiftSlidersY"
    const val SHIFT_NOW_X = "shiftNowX"
    const val SHIFT_NOW_Y = "shiftNowY"
    const val SHIFT_NOW_OPEN_X = "shiftNowOpenX"
    const val SHIFT_NOW_OPEN_Y = "shiftNowOpenY"
    const val SHIFT_TOGGLES_X = "shiftTogglesX"
    const val SHIFT_TOGGLES_CLOSED_Y = "shiftTogglesClosedY"
    const val SHIFT_TOGGLES_OPEN_X = "shiftTogglesOpenX"
    const val SHIFT_TOGGLES_OPEN_Y = "shiftTogglesOpenY"
    const val SHIFT_TOGGLES_CALL_CLOSED_Y = "shiftTogglesCallClosedY"
    const val SHIFT_TOGGLES_CALL_OPEN_Y = "shiftTogglesCallOpenY"
    // Mirrors SIZES in tools/dashboard-layout/index.html: dp added to the Battery pill's width and height.
    const val SIZE_BATTERY_WIDTH = "sizeBatteryWidth"
    const val SIZE_BATTERY_HEIGHT = "sizeBatteryHeight"

    private const val STORE = "island"

    private const val SONG_STORE = "lastSong"
    private const val SONG = "song"

    








    val defaults = mapOf(
        MAIN_WIDTH to 53,
        MAIN_HEIGHT to 24,
        MAIN_VERTICAL_OFFSET to 6,
        MOD_WIDTH to 20,
        SIDE_WIDTH to 0,
        SIDE_HEIGHT to 25,
        SIDE_VERTICAL_OFFSET to 5,
        RED to 0,
        GREEN to 0,
        BLUE to 0,
        BACKGROUND_ALPHA to 75,

        ACCENT to 0xFF0062,
        BLUR to 50,
        SCRIM_BLUR to 30,
        NOTIFICATION_IDENTITY to 2,
        NAVIGATION_MODE to 0,
        NOW_PUSHES to 0,
        ALERT_DWELL to 38,
        STATUS_BATTERY_WHITE to 0,
        STATUS_BATTERY_PERCENT to 0,
        WEATHER_FAHRENHEIT to 0,
        QUICK_DIVIDERS to 0,
        LOCK_NOTES to 0,
        SIDE_PILLS to 0,
        SIDE_PILLS_SIZE to 105,
        ALERT_ZONE_SHOWN to 0,
        CALL_SLIDER_SHOWN to 0,
        DATE_FORMAT to 0,
        LOCK_PILLS to 0,
        WAKE_TO_LOCK to 0,
        AI_SERVICES to 0,
        KEYBOARD_VIBRATION to 1,
        KEYBOARD_VIBRATION_STRENGTH to 70,
        KEYBOARD_VIBRATION_SPACE to 1,
        KEYBOARD_VIBRATION_SPACE_STRENGTH to 70,
        KEYBOARD_VIBRATION_FUNCTION to 1,
        KEYBOARD_VIBRATION_FUNCTION_STRENGTH to 70,
        KEYBOARD_VIBRATION_SWIPE to 3,
        KEYBOARD_VIBRATION_SWIPE_STRENGTH to 70,
        KEYBOARD_VIBRATION_TWO_FINGERS to 4,
        KEYBOARD_VIBRATION_TWO_FINGERS_STRENGTH to 100,
        KEYBOARD_ENABLED to 1,
        KEYBOARD_KEY_HEIGHT to 46,
        KEYBOARD_CHARACTER_X to 0,
        KEYBOARD_CHARACTER_Y to 0,
        KEYBOARD_ALTERNATE_X to 0,
        KEYBOARD_ALTERNATE_Y to 0,
        KEYBOARD_KEY_COLOR to 0xFFFFFF,
        KEYBOARD_KEY_ALPHA to 9,
        KEYBOARD_CHARACTER_COLOR to 0xF0F0F0,
        KEYBOARD_ALTERNATE_COLOR to 0x9A9A9A,
        KEYBOARD_FUNCTION_COLOR to 0xF0F0F0,
        KEYBOARD_CLIPBOARD_COLOR to 0xF0F0F0,
        KEYBOARD_SUGGESTION_COLOR to 0xF0F0F0,
        KEYBOARD_OUTLINE_COLOR to 0xFFFFFF,
        KEYBOARD_OUTLINE_ALPHA to 50,
        KEYBOARD_AUTO_CAPITALISE to 1,
        KEYBOARD_SHIFT_WIDTH to 20,
        KEYBOARD_BACKSPACE_WIDTH to 20,
        KEYBOARD_SPACE_WIDTH to 60,
        KEYBOARD_SWITCH_WIDTH to 15,
        KEYBOARD_ENTER_WIDTH to 15,
        KEYBOARD_TRANSPARENCY to 45,

        FONT_CLOCK to 0,
        FONT_MAIN to 0,
        FONT_STATUS to 0,
        FONT_BATTERY_PERCENT to 0,
        FONT_BATTERY to 23,
        FONT_STATS to 0,
        FONT_CONNECTORS to 0,
        FONT_NOTIFICATION_HEADING to 0,
        FONT_NOTIFICATION_CONTENT to 0,

        FONT_SIZE_CLOCK to 100,
        FONT_SIZE_MAIN to 100,
        FONT_SIZE_STATUS to 100,
        FONT_SIZE_BATTERY to 150,
        FONT_SIZE_STATS to 100,
        FONT_SIZE_CONNECTORS to 100,
        FONT_SIZE_NOTIFICATION_HEADING to 100,
        FONT_SIZE_NOTIFICATION_CONTENT to 100,
        *(IDLE_MOD_FONTS.values + EXPANDED_MOD_FONTS.values).flatMap { (font, size) -> listOf(font to -1, size to 100) }.toTypedArray(),

        ICON_SIZE_USB to 110,
        ICON_SIZE_HOTSPOT to 110,
        ICON_SIZE_BLUETOOTH to 95,
        ICON_SIZE_ZEN to 105,
        ICON_SIZE_WIFI to 120,
        ICON_SIZE_ETHERNET to 110,
        ICON_SIZE_MOBILE to 110,
        ICON_SIZE_GENERATION to 110,
        ICON_SIZE_BATTERY to 95,

        SHIFT_BATTERY_X to 6,
        SHIFT_BATTERY_Y to 21,
        SHIFT_WEATHER_X to 0,
        SHIFT_WEATHER_Y to -112,
        SHIFT_DATA_X to -180,
        SHIFT_DATA_Y to -99,
        SHIFT_CONNECTIONS_X to 0,
        SHIFT_CONNECTIONS_Y to 0,
        SHIFT_SLIDERS_X to 0,
        SHIFT_SLIDERS_Y to 0,
        SHIFT_NOW_X to 0,
        SHIFT_NOW_Y to 102,
        SHIFT_NOW_OPEN_X to 0,
        SHIFT_NOW_OPEN_Y to 0,
        SHIFT_TOGGLES_X to 0,
        SHIFT_TOGGLES_CLOSED_Y to -96,
        SHIFT_TOGGLES_OPEN_X to 0,
        SHIFT_TOGGLES_OPEN_Y to -96,
        SHIFT_TOGGLES_CALL_CLOSED_Y to -87,
        SHIFT_TOGGLES_CALL_OPEN_Y to -87,
        SIZE_BATTERY_WIDTH to -8,
        SIZE_BATTERY_HEIGHT to 0,
    )

    // Outside `defaults`: Long-valued, and it is One UI's own refresh mode held while the energy saver has the screen at 60Hz, not a setting of this app's.
    const val REFRESH_BEFORE_SAVER = "refreshBeforeSaver"

    // Outside `defaults` too: the keyboard that was the default before ours was switched on, a String, given back when ours is switched off.
    const val KEYBOARD_BEFORE = "keyboardBefore"

    // Outside `defaults` too: the DownloadManager id of the Gemma model while it downloads, a Long.
    const val GEMMA_DOWNLOAD = "gemmaDownload"

    // Outside `defaults` too: which Gemma the search's chat runs, a GemmaModel ordinal switched from the chat itself.
    const val GEMMA_MODEL = "gemmaModel"

    // Outside `defaults` too: Quick Share's own visibility (contacts or everyone) held while the Dashboard has it switched off.
    const val QUICK_SHARE_BEFORE_OFF = "quickShareBeforeOff"

    // Mirrors CONNECTIONS in settings/Fields.kt and Dashboard.CONNECTIONS: the Dashboard's connection buttons that are shown, in order, comma-separated; a String, so it lives outside the Int `defaults`.
    const val CONNECTIONS = "connections"
    const val CONNECTIONS_DEFAULT = "hotspot,plane,mobile,gps,wifi,bluetooth"

    fun connections(preferences: SharedPreferences): String =
        preferences.getString(CONNECTIONS, null) ?: CONNECTIONS_DEFAULT

    // Mirrors Dashboard.KNOBS and TOGGLES in settings/Fields.kt: the Dashboard's toggle row in order, comma-separated, an app opener written as `app:` and its package.
    const val TOGGLES = "toggles"
    const val TOGGLES_DEFAULT = "augenkomfort,modus,dim,recording,rotate,mic,saver,comdirect"
    const val APP_TOGGLE = "app:"

    fun toggles(preferences: SharedPreferences): String =
        preferences.getString(TOGGLES, null) ?: TOGGLES_DEFAULT

    const val KEYBOARD_ALTERNATES = "keyboardAlternates"

    fun keyboardAlternates(preferences: SharedPreferences): Map<String, String> {
        val json = runCatching { JSONObject(preferences.getString(KEYBOARD_ALTERNATES, null) ?: "{}") }.getOrElse { JSONObject() }
        return json.keys().asSequence().associateWith { json.getString(it) }
    }

    const val KEYBOARD_SYMBOL_PAGES = "keyboardSymbolPages"
    val KEYBOARD_SYMBOL_PAGES_DEFAULT = listOf(
        listOf("1234567890", "@#€&_-()/\"", "=!?:;'*+"),
        listOf("~`|•√π÷×¶∆", "£¥$¢^°<>{}", "%©®™✓[]\\"),
    )

    fun keyboardSymbolPages(preferences: SharedPreferences): List<List<String>> {
        val saved = runCatching { JSONArray(preferences.getString(KEYBOARD_SYMBOL_PAGES, null) ?: "[]") }.getOrElse { JSONArray() }
        return KEYBOARD_SYMBOL_PAGES_DEFAULT.mapIndexed { page, rows ->
            rows.mapIndexed { row, fallback -> saved.optJSONArray(page)?.optString(row, fallback) ?: fallback }
        }
    }

    const val KEYBOARD_SHORTCUTS = "keyboardShortcuts"

    fun keyboardShortcuts(preferences: SharedPreferences): Map<String, String> {
        val json = runCatching { JSONObject(preferences.getString(KEYBOARD_SHORTCUTS, null) ?: "{}") }.getOrElse { JSONObject() }
        return json.keys().asSequence().associateWith { json.getString(it) }
    }

    fun of(context: Context): SharedPreferences =
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE)

    fun lastSong(context: Context): JSONObject? =
        context.getSharedPreferences(SONG_STORE, Context.MODE_PRIVATE).getString(SONG, null)?.let { runCatching { JSONObject(it) }.getOrNull() }

    fun keepLastSong(context: Context, song: JSONObject) {
        context.getSharedPreferences(SONG_STORE, Context.MODE_PRIVATE).edit().putString(SONG, song.toString()).apply()
    }

    fun get(preferences: SharedPreferences, key: String): Int =
        preferences.getInt(key, defaults.getValue(key))

    fun set(preferences: SharedPreferences, key: String, value: Int) {
        if (key in defaults) preferences.edit().putInt(key, value).apply()
    }

    fun asJson(preferences: SharedPreferences): JSONObject =
        JSONObject().apply { defaults.keys.forEach { put(it, get(preferences, it)) } }

    
    fun backgroundCss(preferences: SharedPreferences): String {
        val red = get(preferences, RED)
        val green = get(preferences, GREEN)
        val blue = get(preferences, BLUE)
        val alpha = get(preferences, BACKGROUND_ALPHA) / 100f
        return "rgba($red,$green,$blue,$alpha)"
    }

    
    fun accentCss(preferences: SharedPreferences): String =
        "#%06X".format(get(preferences, ACCENT) and 0xFFFFFF)
}
