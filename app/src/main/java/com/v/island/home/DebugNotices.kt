package com.v.island.home

import androidx.compose.ui.graphics.Color
import com.v.island.bubble.Notice

object DebugNotices {
    private class Made(val app: String, val title: String, val text: String, val minutesAgo: Long)

    private val made = listOf(
        Made("Echo", "Mara", "Are we still on for tonight?", 2),
        Made("Willow", "Design review in 15 min", "Room 4 with Sam and Ilya", 6),
        Made("Ripple", "Jonas", "Sent you a voice message", 14),
        Made("Harbor", "Lena Vogt", "The draft for the launch notes is attached", 31),
        Made("Atlas", "Your route is ready", "18 min to the studio, light traffic", 48),
        Made("Nova", "Package on its way", "Arrives tomorrow between 9 and 12", 95),
    )

    private val dismissed = mutableSetOf<String>()

    fun read(): List<Notice> {
        val now = System.currentTimeMillis()
        return made.filter { keyOf(it) !in dismissed }.map { notice ->
            val order = AppCatalog.FAKE_NAMES.indexOf(notice.app)
            val icon = AppCatalog.fakeIcon(notice.app, order)
            Notice(
                key = keyOf(notice),
                app = "generic",
                appName = notice.app,
                accent = Color.hsv(order * AppCatalog.FAKE_HUE_STEP % 360f, 0.55f, 0.82f),
                packageName = "$PACKAGE.${notice.app.lowercase()}",
                title = notice.title,
                text = notice.text,
                messages = emptyList(),
                icon = icon,
                appIcon = icon,
                picture = null,
                postedAt = now - notice.minutesAgo * 60_000L,
            )
        }
    }

    fun dismiss(key: String): Boolean {
        if (!key.startsWith(PACKAGE)) return false
        dismissed += key
        return true
    }

    fun restore() = dismissed.clear()

    private fun keyOf(notice: Made) = "$PACKAGE.${notice.app.lowercase()}"

    private const val PACKAGE = "com.v.island.fake"
}
