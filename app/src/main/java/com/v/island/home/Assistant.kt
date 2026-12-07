package com.v.island.home

import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import com.v.island.SystemToggles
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

sealed interface AssistantStep {
    class Piece(val text: String) : AssistantStep
    class Checking(val name: String) : AssistantStep
    class Checked(val label: String) : AssistantStep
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
    private var loaded: GemmaModel? = null
    private var engine: Engine? = null
    @Volatile private var conversation: Conversation? = null
    private val native = Mutex()
    private var loading: Job? = null
    private var polling: Job? = null
    private var sleeping: Job? = null
    private var isOpen = false
    @Volatile private var hasConversation = false

    val chat = mutableStateListOf<Answer>()
    var isChatting by mutableStateOf(false)

    var model by mutableStateOf(Gemma.model(context))
        private set

    var status by mutableStateOf<AssistantStatus>(AssistantStatus.Off)
        private set

    /* Opening search loaded the model every time and dropped it on close, and loading it stalls the phone for a second or two, so it loads on the first question and stays a while after search closes. */
    fun open() {
        isOpen = true
        sleeping?.cancel()
        refresh()
    }

    private fun refresh() {
        if (!Gemma.isEnabled(context)) {
            status = AssistantStatus.Off
            return
        }
        when {
            Gemma.isDownloading(context) -> poll()
            !Gemma.isDownloaded(context) -> status = AssistantStatus.Missing
            loaded == model -> status = AssistantStatus.Ready
            loading?.isActive == true -> status = AssistantStatus.Loading
            else -> status = AssistantStatus.Asleep
        }
    }

    /* The two models remember nothing of each other, so a switch starts a new chat and frees the one that was loaded; the other loads on the next question. */
    fun switchModel() {
        model = model.other
        Gemma.choose(context, model)
        chat.clear()
        unload()
        polling?.cancel()
        refresh()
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
        val wanted = model
        return scope.launch {
            ExperimentalFlags.enableSpeculativeDecoding = true
            // Loading blocks in native code and cannot be interrupted, so it is never cancelled; a model that finishes loading after search closed, or after a switch to the other one, is unloaded at once instead of being leaked.
            val result = withContext(NonCancellable + Dispatchers.IO) {
                native.withLock {
                    runCatching {
                        when (wanted) {
                            GemmaModel.Uncensored -> check(Gemma.load(wanted.file(context).path, TEMPERATURE.toFloat(), TOP_P.toFloat(), TOP_K)) { "${wanted.title} could not be loaded" }
                            GemmaModel.Standard -> engine = Engine(EngineConfig(modelPath = wanted.file(context).path, backend = Backend.GPU(), cacheDir = context.cacheDir.path)).apply { initialize() }
                        }
                    }
                }
            }
            result
                .onSuccess {
                    loaded = wanted
                    hasConversation = false
                    if (isOpen && wanted == model) status = AssistantStatus.Ready else unload()
                }
                .onFailure { status = AssistantStatus.Failed(it.message ?: it.javaClass.simpleName) }
        }.also { loading = it }
    }

    /* Every question opened a conversation of its own, so Gemma forgot the last answer at once; one conversation is held for the chat until a new one is started or the chat expires with the model. */
    fun ask(query: String): Flow<AssistantStep> = flow {
        if (loaded != model) withContext(Dispatchers.Main) { load().join() }
        val ready = loaded ?: throw IllegalStateException((status as? AssistantStatus.Failed)?.reason ?: "${model.title} did not load")
        native.withLock {
            var message = query
            for (round in 0..CHECK_LIMIT) {
                var text = ""
                var isHeld = true
                turn(ready, message) { piece ->
                    text += piece
                    if (!isHeld) {
                        emit(AssistantStep.Piece(piece))
                    } else if (!mayBeCheck(text)) {
                        isHeld = false
                        emit(AssistantStep.Piece(text))
                    }
                }
                val name = CHECK_LINE.find(text)?.groupValues?.get(1)?.lowercase()
                if (!isHeld || name == null || round == CHECK_LIMIT) {
                    if (isHeld) emit(AssistantStep.Piece(text))
                    break
                }
                emit(AssistantStep.Checking(checkTitle(name)))
                val result = runCatching { check(name) }.getOrElse { "could not be read" }
                emit(AssistantStep.Checked("${checkTitle(name)}: $result"))
                message = "CHECK $name: $result\nNow answer my question with this${if (round == CHECK_LIMIT - 1) ", without another CHECK" else ""}."
            }
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun turn(ready: GemmaModel, message: String, onPiece: suspend (String) -> Unit) {
        when (ready) {
            GemmaModel.Uncensored -> {
                if (!hasConversation) Gemma.forget(instruction())
                hasConversation = true
                if (!Gemma.ask(message)) throw IllegalStateException("${ready.title} could not read the question")
                while (true) {
                    val piece = Gemma.next() ?: break
                    if (piece.isNotEmpty()) onPiece(piece)
                }
            }
            GemmaModel.Standard -> {
                val config = ConversationConfig(
                    systemInstruction = Contents.of(instruction()),
                    samplerConfig = SamplerConfig(topK = TOP_K, topP = TOP_P, temperature = TEMPERATURE),
                )
                val litert = engine ?: throw IllegalStateException("${ready.title} did not load")
                val talk = conversation ?: litert.createConversation(config).also { conversation = it }
                talk.sendMessageAsync(message).collect { reply ->
                    onPiece(reply.contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text })
                }
            }
        }
    }

    private fun mayBeCheck(text: String): Boolean {
        val trimmed = text.trimStart()
        return if (trimmed.length <= CHECK.length) CHECK.startsWith(trimmed, ignoreCase = true) else trimmed.startsWith(CHECK, ignoreCase = true) && trimmed.trimEnd().lines().size == 1
    }

    private fun checkTitle(name: String) = AssistantAction.TOGGLE_NAMES[name] ?: name.replaceFirstChar { it.uppercase() }

    // A check only reads, so it runs without the tap an ACTION needs; nothing here may change the phone.
    private fun check(name: String): String = when (name) {
        "battery" -> {
            val battery = context.getSystemService(BatteryManager::class.java)
            "${battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)}%, ${if (battery.isCharging) "charging" else "not charging"}"
        }
        "storage" -> {
            val storage = StatFs(Environment.getDataDirectory().path)
            "${storage.availableBytes / GIGABYTE} GB free of ${storage.totalBytes / GIGABYTE} GB"
        }
        "apps" -> "${context.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0).size} apps installed"
        in CHECKED_SETTINGS -> when (val value = SystemToggles.read().opt(name)) {
            is Boolean -> if (value) "on" else "off"
            is Number -> "${value.toInt()}%"
            else -> "could not be read"
        }
        else -> "is not a check this phone has"
    }

    fun startChat(answer: Answer) {
        isChatting = true
        chat.add(answer)
    }

    fun newChat() {
        chat.clear()
        hasConversation = false
        val closing = conversation ?: return
        conversation = null
        scope.launch(NonCancellable + Dispatchers.IO) { native.withLock { runCatching { closing.close() } } }
    }

    fun close() {
        isOpen = false
        polling?.cancel()
        sleeping?.cancel()
        if (loaded == null && chat.isEmpty() && !isChatting) return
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
        unload()
    }

    private fun unload() {
        hasConversation = false
        val closing = loaded ?: return
        loaded = null
        val talk = conversation
        val litert = engine
        conversation = null
        engine = null
        if (status == AssistantStatus.Ready) status = AssistantStatus.Asleep
        scope.launch(NonCancellable + Dispatchers.IO) {
            native.withLock {
                when (closing) {
                    GemmaModel.Uncensored -> Gemma.unload()
                    GemmaModel.Standard -> {
                        runCatching { talk?.close() }
                        litert?.close()
                    }
                }
            }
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
            When the answer needs a fact about this phone that you do not know, reply with only this one line and nothing else, and the result comes back to you:
            CHECK <battery|storage|apps|wifi|bluetooth|mobile|plane|gps|rotate|saver|dim|brightness|volume>
        """.trimIndent()
    }

    private companion object {
        const val TEMPERATURE = 0.3
        const val TOP_P = 0.95
        const val TOP_K = 40
        const val POLL = 1_000L
        const val KEEP = 60_000L
        const val CHECK = "CHECK"
        const val CHECK_LIMIT = 3
        const val GIGABYTE = 1_000_000_000L
        val CHECK_LINE = Regex("""^\s*CHECK:?\s+(\w+)""", RegexOption.IGNORE_CASE)
        val CHECKED_SETTINGS = setOf("wifi", "bluetooth", "mobile", "plane", "gps", "rotate", "saver", "dim", "brightness", "volume")
    }
}
