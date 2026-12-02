package com.v.island.home

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ExperimentalApi
import com.google.ai.edge.litertlm.ExperimentalFlags
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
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

@OptIn(ExperimentalApi::class)
class Assistant(private val context: Context, private val scope: CoroutineScope) {
    private var engine: Engine? = null
    private var loading: Job? = null
    private var polling: Job? = null
    private var sleeping: Job? = null
    private var isOpen = false
    @Volatile private var conversation: Conversation? = null

    val chat = mutableStateListOf<Answer>()
    var isChatting by mutableStateOf(false)
        private set

    var status by mutableStateOf<AssistantStatus>(AssistantStatus.Off)
        private set

    /* Opening search loaded the model onto the GPU every time and dropped it on close, and the upload stalls the GPU the whole screen draws with, so the phone froze for a second or two a few seconds into every search; it loads on the first question and stays a while after search closes. */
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
            engine != null -> status = AssistantStatus.Ready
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
            ExperimentalFlags.enableSpeculativeDecoding = true
            // Initialising blocks in native code and cannot be interrupted, so it is never cancelled; an engine that finishes loading after search closed is closed at once instead of being leaked.
            val result = withContext(NonCancellable + Dispatchers.IO) {
                runCatching {
                    Engine(EngineConfig(modelPath = Gemma.file(context).path, backend = Backend.GPU(), cacheDir = context.cacheDir.path)).apply { initialize() }
                }
            }
            result
                .onSuccess { loaded ->
                    if (isOpen) {
                        engine = loaded
                        status = AssistantStatus.Ready
                    } else withContext(Dispatchers.IO) { loaded.close() }
                }
                .onFailure { status = AssistantStatus.Failed(it.message ?: it.javaClass.simpleName) }
        }.also { loading = it }
    }

    /* Every question opened a conversation of its own and closed it, so Gemma forgot the last answer at once; one conversation is held for the chat until a new one is started or the chat expires with the model. */
    fun ask(query: String): Flow<String> {
        val config = ConversationConfig(
            systemInstruction = Contents.of(instruction()),
            samplerConfig = SamplerConfig(topK = TOP_K, topP = TOP_P, temperature = TEMPERATURE),
        )
        return flow {
            val ready = engine ?: withContext(Dispatchers.Main) { load().join(); engine } ?: throw IllegalStateException((status as? AssistantStatus.Failed)?.reason ?: "${Gemma.NAME} did not load")
            val talk = conversation ?: ready.createConversation(config).also { conversation = it }
            talk.sendMessageAsync(query).collect { message ->
                emit(message.contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text })
            }
        }.flowOn(Dispatchers.IO)
    }

    fun startChat(answer: Answer) {
        isChatting = true
        chat.add(answer)
    }

    fun newChat() {
        chat.clear()
        dropConversation()
    }

    private fun dropConversation() {
        val closing = conversation ?: return
        conversation = null
        scope.launch(NonCancellable + Dispatchers.IO) { runCatching { closing.close() } }
    }

    fun close() {
        isOpen = false
        polling?.cancel()
        sleeping?.cancel()
        if (chat.isEmpty()) isChatting = false
        if (engine == null && chat.isEmpty()) return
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
        val talk = conversation
        conversation = null
        val closing = engine ?: return
        engine = null
        if (status == AssistantStatus.Ready) status = AssistantStatus.Asleep
        scope.launch(NonCancellable + Dispatchers.IO) {
            runCatching { talk?.close() }
            closing.close()
        }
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
        const val TEMPERATURE = 0.3
        const val TOP_P = 0.95
        const val TOP_K = 40
        const val POLL = 1_000L
        const val KEEP = 180_000L
    }
}
