package com.v.island.home

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface AssistantStatus {
    data object Off : AssistantStatus
    data object Missing : AssistantStatus
    data class Downloading(val bytes: Long, val total: Long) : AssistantStatus
    data object Asleep : AssistantStatus
    data object Loading : AssistantStatus
    data object Ready : AssistantStatus
    data class Failed(val reason: String) : AssistantStatus
}

sealed interface AssistantAction {
    val label: String

    data class Timer(val seconds: Int) : AssistantAction {
        override val label get() = "Timer ${seconds / 60}:${"%02d".format(seconds % 60)}"
    }

    data class Alarm(val hour: Int, val minute: Int) : AssistantAction {
        override val label get() = "Alarm ${"%02d:%02d".format(hour, minute)}"
    }

    data class Open(val app: String) : AssistantAction {
        override val label get() = "Open $app"
    }

    data class Call(val number: String) : AssistantAction {
        override val label get() = "Call $number"
    }

    data class Web(val terms: String) : AssistantAction {
        override val label get() = "Search the web: $terms"
    }

    data class Place(val place: String) : AssistantAction {
        override val label get() = "Map: $place"
    }

    data class Toggle(val name: String, val isOn: Boolean) : AssistantAction {
        override val label get() = "Turn ${TOGGLE_NAMES[name] ?: name} ${if (isOn) "on" else "off"}"
    }

    data class Level(val name: String, val percent: Int) : AssistantAction {
        override val label get() = "Set ${name.replaceFirstChar { it.uppercase() }} to $percent%"
    }

    data class SettingsPage(val page: String) : AssistantAction {
        override val label get() = "Open ${page.replaceFirstChar { it.uppercase() }} settings"
    }

    companion object {
        val TOGGLE_NAMES = mapOf(
            "wifi" to "Wi-Fi", "bluetooth" to "Bluetooth", "mobile" to "Mobile data", "plane" to "Airplane mode", "gps" to "Location",
            "rotate" to "Auto-rotate", "saver" to "Power saving", "dim" to "Extra dim", "hotspot" to "Hotspot",
        )
        private val LEVELS = setOf("brightness", "volume")
        private val WORD_GAP = Regex("""\s+""")
        private val LINE = Regex("""^\s*ACTION:?\s+(\w+)\s+(.+?)\s*$""", RegexOption.IGNORE_CASE)
        private val CLOCK = Regex("""(\d{1,2})[:.](\d{2})""")

        fun parse(line: String): AssistantAction? {
            val match = LINE.find(line) ?: return null
            val argument = match.groupValues[2].trim()
            return when (match.groupValues[1].lowercase()) {
                "timer" -> argument.filter { it.isDigit() }.toIntOrNull()?.takeIf { it > 0 }?.let(::Timer)
                "alarm" -> CLOCK.find(argument)?.let { Alarm(it.groupValues[1].toInt().coerceIn(0, 23), it.groupValues[2].toInt().coerceIn(0, 59)) }
                "open" -> Open(argument)
                "call" -> argument.filter { it.isDigit() || it == '+' }.takeIf { it.length >= 3 }?.let(::Call)
                "web" -> Web(argument)
                "map" -> Place(argument)
                "setting" -> {
                    val parts = argument.lowercase().split(WORD_GAP)
                    val name = parts.firstOrNull()?.takeIf { it in TOGGLE_NAMES } ?: return null
                    Toggle(name, parts.getOrNull(1) != "off")
                }
                "level" -> {
                    val parts = argument.lowercase().split(WORD_GAP)
                    val name = parts.firstOrNull()?.takeIf { it in LEVELS } ?: return null
                    Level(name, parts.getOrNull(1)?.filter { it.isDigit() }?.toIntOrNull()?.coerceIn(0, 100) ?: return null)
                }
                "settings" -> SettingsPage(argument.lowercase().trim())
                else -> null
            }
        }
    }
}

class Assistant(private val context: Context, private val scope: CoroutineScope) {
    private var isLoaded = false
    private val native = Mutex()
    private var loading: Job? = null
    private var polling: Job? = null
    private var sleeping: Job? = null
    private var isOpen = false
    @Volatile private var hasConversation = false

    val chat = mutableStateListOf<Answer>()
    var isChatting by mutableStateOf(false)

    var status by mutableStateOf<AssistantStatus>(AssistantStatus.Off)
        private set

    /* Opening search loaded the model every time and dropped it on close, and loading it stalls the phone for a second or two, so it loads on the first question and stays a while after search closes. */
    fun open() {
        isOpen = true
        sleeping?.cancel()
        if (!Gemma.isEnabled(context)) {
            status = AssistantStatus.Off
            return
        }
        when {
            Gemma.isDownloading(context) -> poll()
            !Gemma.isDownloaded(context) -> status = AssistantStatus.Missing
            isLoaded -> status = AssistantStatus.Ready
            loading?.isActive == true -> status = AssistantStatus.Loading
            else -> status = AssistantStatus.Asleep
        }
    }

    fun download() {
        Gemma.download(context)
        poll()
    }

    private fun poll() {
        if (polling?.isActive == true) return
        polling = scope.launch {
            while (true) {
                val progress = Gemma.progress(context) ?: break
                status = AssistantStatus.Downloading(progress.bytes, progress.total)
                delay(POLL)
            }
            if (!isOpen) return@launch
            if (Gemma.isDownloaded(context)) load() else status = AssistantStatus.Missing
        }
    }

    private fun load(): Job {
        loading?.takeIf { it.isActive }?.let { return it }
        status = AssistantStatus.Loading
        return scope.launch {
            // Loading blocks in native code and cannot be interrupted, so it is never cancelled; a model that finishes loading after search closed is unloaded at once instead of being leaked.
            val isDone = withContext(NonCancellable + Dispatchers.IO) {
                native.withLock { Gemma.load(Gemma.file.path, TEMPERATURE, TOP_P, TOP_K) }
            }
            when {
                !isDone -> status = AssistantStatus.Failed("${Gemma.NAME} could not be loaded")
                isOpen -> {
                    isLoaded = true
                    hasConversation = false
                    status = AssistantStatus.Ready
                }
                else -> withContext(NonCancellable + Dispatchers.IO) { native.withLock { Gemma.unload() } }
            }
        }.also { loading = it }
    }

    /* Every question opened a conversation of its own, so Gemma forgot the last answer at once; one conversation is held for the chat until a new one is started or the chat expires with the model. */
    fun ask(query: String): Flow<String> = flow {
        if (!isLoaded) withContext(Dispatchers.Main) { load().join() }
        if (!isLoaded) throw IllegalStateException((status as? AssistantStatus.Failed)?.reason ?: "${Gemma.NAME} did not load")
        native.withLock {
            if (!hasConversation) Gemma.forget(instruction())
            hasConversation = true
            if (!Gemma.ask(query)) throw IllegalStateException("${Gemma.NAME} could not read the question")
            while (true) {
                val piece = Gemma.next() ?: break
                if (piece.isNotEmpty()) emit(piece)
            }
        }
    }.flowOn(Dispatchers.IO)

    fun startChat(answer: Answer) {
        isChatting = true
        chat.add(answer)
    }

    fun newChat() {
        chat.clear()
        hasConversation = false
    }

    fun close() {
        isOpen = false
        polling?.cancel()
        sleeping?.cancel()
        if (!isLoaded && chat.isEmpty() && !isChatting) return
        sleeping = scope.launch {
            delay(KEEP)
            release()
        }
    }

    fun release() {
        isOpen = false
        polling?.cancel()
        sleeping?.cancel()
        chat.clear()
        isChatting = false
        hasConversation = false
        if (!isLoaded) return
        isLoaded = false
        if (status == AssistantStatus.Ready) status = AssistantStatus.Asleep
        scope.launch(NonCancellable + Dispatchers.IO) { native.withLock { Gemma.unload() } }
    }

    private fun instruction(): String {
        val now = SimpleDateFormat("EEEE d MMMM yyyy, HH:mm", Locale.getDefault()).format(Date())
        return """
            You are VADOS, the assistant inside the search of a phone's home screen, in a chat that remembers what was said. It is $now.
            Answer in at most three short sentences unless asked for more of plain text, without markdown. For a calculation or a conversion give the result first.
            When the request asks the phone to do something, start with exactly one line from this list, then one short sentence:
            ACTION timer <seconds>
            ACTION alarm <HH:MM>
            ACTION open <app name>
            ACTION call <phone number>
            ACTION web <search terms>
            ACTION map <place>
            ACTION setting <wifi|bluetooth|mobile|plane|gps|rotate|saver|dim|hotspot> <on|off>
            ACTION level <brightness|volume> <percent>
            ACTION settings <wifi|bluetooth|display|sound|battery|apps|location|notifications|storage|accessibility|security|network|date|language|developer>
        """.trimIndent()
    }

    private companion object {
        const val TEMPERATURE = 0.3f
        const val TOP_P = 0.95f
        const val TOP_K = 40
        const val POLL = 1_000L
        const val KEEP = 60_000L
    }
}
