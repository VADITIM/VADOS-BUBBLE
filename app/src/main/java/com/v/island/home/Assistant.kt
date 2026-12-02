package com.v.island.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface AssistantStatus {
    data object Checking : AssistantStatus
    data object Unavailable : AssistantStatus
    data object Downloadable : AssistantStatus
    data class Downloading(val bytes: Long) : AssistantStatus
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

    companion object {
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
                else -> null
            }
        }
    }
}

/* Gemini Nano through AICore: on the phone, never off it. AICore refuses a caller that is not the top foreground app, so it is asked only from the launcher's own window while search is open. */
class Assistant(private val scope: CoroutineScope) {
    private var model: GenerativeModel? = null

    var status by mutableStateOf<AssistantStatus>(AssistantStatus.Checking)
        private set
    private var isWarm = false

    fun prepare() {
        scope.launch {
            status = runCatching {
                val client = model ?: Generation.getClient().also { model = it }
                when (client.checkStatus()) {
                    FeatureStatus.AVAILABLE -> AssistantStatus.Ready
                    FeatureStatus.DOWNLOADABLE -> AssistantStatus.Downloadable
                    FeatureStatus.DOWNLOADING -> AssistantStatus.Downloading(0)
                    else -> AssistantStatus.Unavailable
                }
            }.getOrElse { AssistantStatus.Failed(it.message ?: it.javaClass.simpleName) }
            if (status is AssistantStatus.Downloading) download()
        }
    }

    fun download() {
        val client = model ?: return
        scope.launch {
            runCatching {
                client.download().collect { progress ->
                    status = when (progress) {
                        is DownloadStatus.DownloadStarted -> AssistantStatus.Downloading(0)
                        is DownloadStatus.DownloadProgress -> AssistantStatus.Downloading(progress.totalBytesDownloaded)
                        is DownloadStatus.DownloadFailed -> AssistantStatus.Failed(progress.e.message ?: "Download failed")
                        else -> AssistantStatus.Ready
                    }
                }
            }.onFailure { status = AssistantStatus.Failed(it.message ?: it.javaClass.simpleName) }
        }
    }

    fun warm() {
        val client = model ?: return
        if (isWarm || status != AssistantStatus.Ready) return
        isWarm = true
        scope.launch { runCatching { client.warmup() } }
    }

    fun ask(query: String): Flow<String> {
        val client = model ?: throw IllegalStateException("Gemini Nano is not ready")
        val request = generateContentRequest(TextPart(prompt(query))) {
            temperature = TEMPERATURE
            topK = TOP_K
            maxOutputTokens = MAXIMUM_TOKENS
        }
        return client.generateContentStream(request).map { chunk -> chunk.candidates.firstOrNull()?.text.orEmpty() }
    }

    fun close() {
        model?.close()
        model = null
    }

    private fun prompt(query: String): String {
        val now = SimpleDateFormat("EEEE d MMMM yyyy, HH:mm", Locale.getDefault()).format(Date())
        return """
            You are VADOS, the assistant inside the search of a phone's home screen. It is $now.
            Answer in at most three short sentences of plain text, without markdown. For a calculation or a conversion give the result first.
            When the request asks the phone to do something, start with exactly one line from this list, then one short sentence:
            ACTION timer <seconds>
            ACTION alarm <HH:MM>
            ACTION open <app name>
            ACTION call <phone number>
            ACTION web <search terms>
            ACTION map <place>
            Request: $query
        """.trimIndent()
    }

    private companion object {
        const val TEMPERATURE = 0.3f
        const val TOP_K = 10
        const val MAXIMUM_TOKENS = 320
    }
}
