package com.v.island.bubble

import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.v.island.Preferences
import com.v.island.vas.Faces

enum class DashboardGroup(val xKey: String, val yKey: String) {
    Battery(Preferences.SHIFT_BATTERY_X, Preferences.SHIFT_BATTERY_Y),
    Weather(Preferences.SHIFT_WEATHER_X, Preferences.SHIFT_WEATHER_Y),
    Data(Preferences.SHIFT_DATA_X, Preferences.SHIFT_DATA_Y),
    Connections(Preferences.SHIFT_CONNECTIONS_X, Preferences.SHIFT_CONNECTIONS_Y),
    Sliders(Preferences.SHIFT_SLIDERS_X, Preferences.SHIFT_SLIDERS_Y),
    Now(Preferences.SHIFT_NOW_X, Preferences.SHIFT_NOW_Y),
    NowOpen(Preferences.SHIFT_NOW_OPEN_X, Preferences.SHIFT_NOW_OPEN_Y),
    Toggles(Preferences.SHIFT_TOGGLES_X, Preferences.SHIFT_TOGGLES_CLOSED_Y),
    TogglesOpen(Preferences.SHIFT_TOGGLES_OPEN_X, Preferences.SHIFT_TOGGLES_OPEN_Y),
}

class ModType(val font: FontFamily, val scale: Float)

@Immutable
data class Appearance(
    val compactWidth: Float = 60f,
    val compactHeight: Float = 30f,
    val grab: Float = 3f,
    val sideWidth: Float = 0f,
    val sideHeight: Float = 30f,
    val sideTop: Float = 3f,
    val pillFill: Color = Color(0f, 0f, 0f, 0.7f),
    val accent: Color = Color.White,
    val melt: Float = MELT_MAXIMUM,
    val modWidth: Float = 40f,
    val dwellMilliseconds: Long = 5_700,
    val identity: Int = 2,
    val nowPushes: Boolean = false,
    val dateFormat: Int = 0,
    val isLockPills: Boolean = false,
    val isWakeToLock: Boolean = false,
    val blurRadius: Int = 50,
    val scrimBlurRadius: Int = 35,
    val clockFont: FontFamily = Faces.mono,
    val mainFont: FontFamily = Faces.mono,
    val statusFont: FontFamily = Faces.mono,
    val batteryPercentFont: FontFamily = Faces.mono,
    val headingFont: FontFamily = Faces.mono,
    val contentFont: FontFamily = Faces.mono,
    val clockScale: Float = 1f,
    val mainScale: Float = 1f,
    val statusScale: Float = 1f,
    val headingScale: Float = 1f,
    val contentScale: Float = 1f,
    val isBatteryWhite: Boolean = false,
    val isBatteryPercentShown: Boolean = false,
    val isFahrenheit: Boolean = false,
    val hasSidePills: Boolean = true,
    val isCallSliderShown: Boolean = false,
    val bareScale: Float = 1.15f,
    val batteryFont: FontFamily = Faces.tanker,
    val batteryScale: Float = 1.5f,
    val statsScale: Float = 1f,
    val connectorsScale: Float = 1f,
    val hasDividers: Boolean = false,
    val statusIconScales: Map<StatusIcon, Float> = emptyMap(),
    val dashboardShifts: Map<DashboardGroup, Offset> = emptyMap(),
    val togglesCallY: Float = -87f,
    val togglesCallOpenY: Float = -87f,
    val batteryGrowth: Offset = Offset.Zero,
    val connections: List<String> = Dashboard.CONNECTIONS,
    val toggles: List<String> = Dashboard.KNOBS,
    val idleTypes: Map<Mod, ModType> = emptyMap(),
    val expandedTypes: Map<Mod, ModType> = emptyMap(),
) {
    fun idleType(mod: Mod): ModType = idleTypes[mod] ?: ModType(mainFont, mainScale)

    fun expandedType(mod: Mod): ModType = expandedTypes[mod] ?: ModType(mainFont, mainScale)

    fun iconScale(icon: StatusIcon): Float = statusIconScales[icon] ?: 1f

    fun shift(group: DashboardGroup): Offset = dashboardShifts[group] ?: Offset.Zero

    companion object {
        /* Mirrors MELT_MAX in the retired js/state.js: the goo preference is a share of it. */
        const val MELT_MAXIMUM = 6f

        fun read(preferences: SharedPreferences): Appearance {
            fun value(key: String) = Preferences.get(preferences, key)
            fun scale(key: String) = (value(key).takeIf { it > 0 } ?: 100) / 100f
            fun modType(fontKey: String, sizeKey: String) = ModType(Faces.stack(value(fontKey).takeIf { it >= 0 } ?: value(Preferences.FONT_MAIN)), scale(Preferences.FONT_SIZE_MAIN) * scale(sizeKey))
            return Appearance(
                compactWidth = value(Preferences.MAIN_WIDTH).toFloat(),
                compactHeight = value(Preferences.MAIN_HEIGHT).toFloat(),
                grab = value(Preferences.MAIN_VERTICAL_OFFSET).toFloat(),
                modWidth = value(Preferences.MOD_WIDTH).toFloat(),
                sideWidth = value(Preferences.SIDE_WIDTH).toFloat(),
                sideHeight = value(Preferences.SIDE_HEIGHT).toFloat(),
                sideTop = value(Preferences.SIDE_VERTICAL_OFFSET).toFloat(),
                pillFill = Color(
                    value(Preferences.RED) / 255f,
                    value(Preferences.GREEN) / 255f,
                    value(Preferences.BLUE) / 255f,
                    value(Preferences.BACKGROUND_ALPHA) / 100f,
                ),
                accent = Color(0xFF000000 or (value(Preferences.ACCENT).toLong() and 0xFFFFFF)),
                dwellMilliseconds = maxOf(500L, value(Preferences.ALERT_DWELL) * 100L),
                identity = value(Preferences.NOTIFICATION_IDENTITY),
                nowPushes = value(Preferences.NOW_PUSHES) == 1,
                dateFormat = value(Preferences.DATE_FORMAT),
                isLockPills = value(Preferences.LOCK_PILLS) != 0,
                isWakeToLock = value(Preferences.WAKE_TO_LOCK) != 0,
                blurRadius = value(Preferences.BLUR),
                scrimBlurRadius = value(Preferences.SCRIM_BLUR),
                clockFont = Faces.stack(value(Preferences.FONT_CLOCK)),
                mainFont = Faces.stack(value(Preferences.FONT_MAIN)),
                statusFont = Faces.stack(value(Preferences.FONT_STATUS)),
                batteryPercentFont = when (value(Preferences.FONT_BATTERY_PERCENT)) {
                    1 -> Faces.glowtone
                    2 -> Faces.neonShine
                    3 -> Faces.neonSpark
                    else -> Faces.stack(value(Preferences.FONT_STATUS))
                },
                headingFont = Faces.stack(value(Preferences.FONT_NOTIFICATION_HEADING)),
                contentFont = Faces.stack(value(Preferences.FONT_NOTIFICATION_CONTENT)),
                clockScale = scale(Preferences.FONT_SIZE_CLOCK),
                mainScale = scale(Preferences.FONT_SIZE_MAIN),
                statusScale = scale(Preferences.FONT_SIZE_STATUS),
                headingScale = scale(Preferences.FONT_SIZE_NOTIFICATION_HEADING),
                contentScale = scale(Preferences.FONT_SIZE_NOTIFICATION_CONTENT),
                isBatteryWhite = value(Preferences.STATUS_BATTERY_WHITE) == 1,
                isBatteryPercentShown = value(Preferences.STATUS_BATTERY_PERCENT) != 0,
                isFahrenheit = value(Preferences.WEATHER_FAHRENHEIT) != 0,
                hasSidePills = value(Preferences.SIDE_PILLS) != 0,
                isCallSliderShown = value(Preferences.CALL_SLIDER_SHOWN) != 0,
                bareScale = scale(Preferences.SIDE_PILLS_SIZE),
                batteryFont = Faces.stack(value(Preferences.FONT_BATTERY)),
                batteryScale = scale(Preferences.FONT_SIZE_BATTERY),
                statsScale = scale(Preferences.FONT_SIZE_STATS),
                connectorsScale = scale(Preferences.FONT_SIZE_CONNECTORS),
                hasDividers = value(Preferences.QUICK_DIVIDERS) != 0,
                statusIconScales = StatusIcon.entries.associateWith { scale(it.sizeKey) },
                idleTypes = Preferences.IDLE_MOD_FONTS.mapKeys { Mod.valueOf(it.key) }.mapValues { (_, keys) -> modType(keys.first, keys.second) },
                expandedTypes = Preferences.EXPANDED_MOD_FONTS.mapKeys { Mod.valueOf(it.key) }.mapValues { (_, keys) -> modType(keys.first, keys.second) },
                dashboardShifts = DashboardGroup.entries.associateWith { Offset(value(it.xKey).toFloat(), value(it.yKey).toFloat()) },
                togglesCallY = value(Preferences.SHIFT_TOGGLES_CALL_CLOSED_Y).toFloat(),
                togglesCallOpenY = value(Preferences.SHIFT_TOGGLES_CALL_OPEN_Y).toFloat(),
                batteryGrowth = Offset(value(Preferences.SIZE_BATTERY_WIDTH).toFloat(), value(Preferences.SIZE_BATTERY_HEIGHT).toFloat()),
                connections = Preferences.connections(preferences).split(',').filter { it in Dashboard.CONNECTIONS }.distinct(),
                toggles = Preferences.toggles(preferences).split(',').filter { it in Dashboard.KNOBS || it.startsWith(Preferences.APP_TOGGLE) }.distinct(),
            )
        }
    }
}
