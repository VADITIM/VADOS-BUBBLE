package com.v.island.keyboard

import android.content.ClipDescription
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.view.Gravity
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputContentInfo
import android.widget.FrameLayout
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.FileProvider
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.v.island.OverlayOwner
import com.v.island.Preferences
import com.v.island.SamsungBlur
import com.v.island.vas.Haptic
import com.v.island.vas.Haptics
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.roundToInt

class KeyboardService : InputMethodService(), KeyboardActions {

    private val owner = OverlayOwner()
    private val state = KeyboardState()
    private var panel: View? = null
    private var lastShiftAt = 0L
    private var isPredicting = false
    private var isLearning = false
    private var isAutoCapitalising = true
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "keyboard-prediction") }
    private val main = Handler(Looper.getMainLooper())
    private var generation = 0
    private val taps = ArrayList<Tap>()
    private var pendingTap: Tap? = null

    override fun onCreate() {
        super.onCreate()
        Haptics.attach(this)
        ClipboardHistory.attach(this)
        worker.execute { Prediction.attach(this) }
        owner.start()
        window.window?.decorView?.apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
        }
    }

    override fun onDestroy() {
        owner.stop()
        ClipboardHistory.detach()
        super.onDestroy()
    }

    override fun onEvaluateFullscreenMode() = false

    override fun onCreateInputView(): View {
        val margin = dp(PANEL_MARGIN)
        // A plain View at MATCH_PARENT measured itself to the whole window height, so the panel filled the window and the keys stood at its top; it now takes only the size the panel hands it.
        val blur = object : View(this) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) = setMeasuredDimension(exactOrZero(widthMeasureSpec), exactOrZero(heightMeasureSpec))
        }
        val keys = ComposeView(this).apply { setContent { Keyboard(state, this@KeyboardService) } }
        val panel = FrameLayout(this).apply {
            addView(blur, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            addView(keys, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        this.panel = panel
        val panelParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.BOTTOM
            setMargins(margin, margin, margin, margin)
        }
        val root = FrameLayout(this).apply {
            addView(panel, panelParams)
            setOnApplyWindowInsetsListener { _, insets ->
                panelParams.bottomMargin = margin + insets.getInsets(WindowInsets.Type.navigationBars()).bottom
                panel.layoutParams = panelParams
                insets
            }
        }
        blur.addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
            SamsungBlur.apply(view, dp(BLUR_RADIUS), dp(CORNER).toFloat())
        }
        return root
    }

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        val panel = panel?.takeIf { it.isLaidOut } ?: return
        val location = IntArray(2)
        panel.getLocationInWindow(location)
        outInsets.contentTopInsets = location[1]
        outInsets.visibleTopInsets = location[1]
        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
        outInsets.touchableRegion.set(location[0], location[1], location[0] + panel.width, location[1] + panel.height)
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val preferences = Preferences.of(this)
        state.feels = FeelFor.entries.map { KeyFeel.of(Preferences.get(preferences, it.feelKey)).effect(Preferences.get(preferences, it.strengthKey) / 100f) }
        state.look = KeyLook { Preferences.get(preferences, it) }
        state.alternates = Preferences.keyboardAlternates(preferences)
        isAutoCapitalising = Preferences.get(preferences, Preferences.KEYBOARD_AUTO_CAPITALISE) == 1
        panel?.translationY = 0f
        state.panelShift = 0f
        val inputClass = info.inputType and InputType.TYPE_MASK_CLASS
        state.layer = if (inputClass == InputType.TYPE_CLASS_NUMBER || inputClass == InputType.TYPE_CLASS_PHONE) Layer.Symbols else Layer.Letters
        state.shift = ShiftState.Off
        state.isClipboardOpen = false
        taps.clear()
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        val isSecret = variation == InputType.TYPE_TEXT_VARIATION_PASSWORD || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        isPredicting = inputClass == InputType.TYPE_CLASS_TEXT && !isSecret && (info.inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) == 0
        isLearning = isPredicting && (info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) == 0
        refresh(isSuggesting = true)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        worker.execute { Prediction.save() }
    }

    override fun onWindowHidden() {
        super.onWindowHidden()
        panel?.translationY = 0f
        state.panelShift = 0f
    }

    override fun onUpdateSelection(oldSelectionStart: Int, oldSelectionEnd: Int, newSelectionStart: Int, newSelectionEnd: Int, candidatesStart: Int, candidatesEnd: Int) {
        super.onUpdateSelection(oldSelectionStart, oldSelectionEnd, newSelectionStart, newSelectionEnd, candidatesStart, candidatesEnd)
        val isSuggesting = newSelectionStart == newSelectionEnd
        if (!isSuggesting) {
            state.suggestions = emptyList()
            state.nextLetters = emptyMap()
        }
        refresh(isSuggesting)
    }

    // The caps mode, the text before the cursor and the word search ran on the main thread after every key, each read a blocking call into the app being typed in, so a slow app or a long search held the next touch; they now run on the prediction thread and only the newest result is shown.
    private fun refresh(isSuggesting: Boolean) {
        val connection = currentInputConnection ?: return
        val ticket = ++generation
        val shiftBefore = state.shift
        val isAutoShifting = isAutoCapitalising && shiftBefore != ShiftState.Locked && state.layer == Layer.Letters
        val inputType = currentInputEditorInfo.inputType
        val isGuessing = isSuggesting && isPredicting
        val typedTaps = taps.toList()
        worker.execute {
            val capsMode = if (isAutoShifting) connection.getCursorCapsMode(inputType) else 0
            val guess = if (isGuessing) readWords(connection, length = CONTEXT_BEHIND)?.let { Prediction.guess(it.typed, it.before, typedTaps) } else null
            main.post {
                if (ticket != generation) return@post
                if (isAutoShifting && state.shift == shiftBefore) {
                    state.shift = if (capsMode != 0) ShiftState.Once else ShiftState.Off
                    state.isShiftByHand = false
                }
                if (isGuessing) {
                    state.suggestions = guess?.words.orEmpty()
                    state.nextLetters = guess?.nextLetters.orEmpty()
                }
            }
        }
    }

    override fun onKey(key: Key) {
        val connection = currentInputConnection ?: return
        when (key) {
            is Key.Character -> {
                val text = cased(key.text, state.isShifted)
                val tap = pendingTap
                pendingTap = null
                if (!key.text.all { it.isLetter() }) learnTypedWord(connection, text)
                if (text.length == 1 && isWordCharacter(text[0])) taps.add(tap?.takeIf { it.character == text[0].lowercaseChar() } ?: Tap(text[0].lowercaseChar(), 0f, 0f, 0f))
                else taps.clear()
                connection.commitText(text, 1)
                if (state.shift == ShiftState.Once) state.shift = ShiftState.Off
            }
            Key.Space -> {
                learnTypedWord(connection, " ")
                taps.clear()
                connection.commitText(" ", 1)
            }
            Key.Backspace -> {
                taps.removeLastOrNull()
                sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            }
            Key.Enter -> {
                learnTypedWord(connection, "\n")
                taps.clear()
                sendKeyChar('\n')
            }
            Key.Shift -> {
                val now = SystemClock.uptimeMillis()
                state.shift = when {
                    state.shift == ShiftState.Once && now - lastShiftAt < SHIFT_LOCK_WINDOW -> ShiftState.Locked
                    state.shift == ShiftState.Off -> ShiftState.Once
                    else -> ShiftState.Off
                }
                state.isShiftByHand = state.shift != ShiftState.Off
                lastShiftAt = now
            }
            is Key.Switch -> {
                state.layer = key.layer
                state.shift = ShiftState.Off
                refresh(isSuggesting = false)
            }
            is Key.Gap -> Unit
        }
    }

    override fun onLetterTap(tap: Tap) {
        pendingTap = tap
    }

    override fun onDeleteWord() {
        val connection = currentInputConnection ?: return
        taps.clear()
        if (!connection.getSelectedText(0).isNullOrEmpty()) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            return
        }
        val before = connection.getTextBeforeCursor(WORDS_BEHIND, 0)?.toString().orEmpty()
        val spaces = before.takeLastWhile { it.isWhitespace() }
        val rest = before.dropLast(spaces.length)
        val isWordPart = { character: Char -> character.isLetterOrDigit() || character == '\'' }
        val last = rest.lastOrNull()
        val word = when {
            last == null -> ""
            isWordPart(last) -> rest.takeLastWhile(isWordPart)
            else -> rest.takeLastWhile { !isWordPart(it) && !it.isWhitespace() }
        }
        val count = spaces.length + word.length
        if (count == 0) sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) else connection.deleteSurroundingText(count, 0)
    }

    override fun onMoveCursor(steps: Int, isSelecting: Boolean) {
        val connection = currentInputConnection ?: return
        taps.clear()
        val isLeft = steps < 0
        val code = if (isLeft) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        repeat(abs(steps)) {
            if (isSelecting) {
                val shift = KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
                sendKey(connection, KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.ACTION_DOWN, shift)
                sendKey(connection, code, KeyEvent.ACTION_DOWN, shift)
                sendKey(connection, code, KeyEvent.ACTION_UP, shift)
                sendKey(connection, KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.ACTION_UP, 0)
                return@repeat
            }
            val neighbour = if (isLeft) connection.getTextBeforeCursor(1, 0) else connection.getTextAfterCursor(1, 0)
            if (neighbour.isNullOrEmpty()) return
            sendDownUpKeyEvents(code)
        }
    }

    private fun sendKey(connection: InputConnection, code: Int, action: Int, meta: Int) {
        val now = SystemClock.uptimeMillis()
        connection.sendKeyEvent(KeyEvent(now, now, action, code, 0, meta, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE))
    }

    override fun onPanelShift(pixels: Float) {
        panel?.translationY = pixels
    }

    override fun onClose() = requestHideSelf(0)

    private class Words(val typed: String, val before: String)

    private fun readWords(connection: InputConnection, separator: String = "", length: Int = WORDS_BEHIND): Words? {
        val before = connection.getTextBeforeCursor(length, 0)?.toString()?.removeSuffix(separator) ?: return null
        return Words(before.takeLastWhile(::isWordCharacter), before)
    }

    private fun isWordCharacter(character: Char) = character.isLetter() || character == '\''

    private fun learnTypedWord(connection: InputConnection, separator: String) {
        if (!isLearning) return
        val typedTaps = taps.toList()
        worker.execute {
            val words = readWords(connection, separator) ?: return@execute
            Prediction.learn(words.before.dropLast(words.typed.length), words.typed, words.typed, typedTaps)
        }
    }

    override fun onSuggestion(word: String) {
        val connection = currentInputConnection ?: return
        val words = readWords(connection) ?: return
        val after = connection.getTextAfterCursor(WORDS_BEHIND, 0)?.toString().orEmpty()
        val rest = after.takeWhile(::isWordCharacter)
        val trailingSpace = if (after.getOrNull(rest.length) == ' ') 1 else 0
        connection.beginBatchEdit()
        connection.deleteSurroundingText(words.typed.length, rest.length + trailingSpace)
        connection.commitText("$word ", 1)
        connection.endBatchEdit()
        val typedTaps = taps.toList()
        taps.clear()
        if (isLearning) worker.execute { Prediction.learn(words.before.dropLast(words.typed.length), word, words.typed, typedTaps) }
        if (state.shift == ShiftState.Once) state.shift = ShiftState.Off
    }

    private fun exactOrZero(measureSpec: Int) = if (View.MeasureSpec.getMode(measureSpec) == View.MeasureSpec.EXACTLY) View.MeasureSpec.getSize(measureSpec) else 0

    override fun onTwoFingerSwipe(isDown: Boolean) {
        val connection = currentInputConnection ?: return
        if (isDown) {
            connection.performContextMenuAction(android.R.id.selectAll)
            connection.performContextMenuAction(android.R.id.copy)
        } else connection.performContextMenuAction(android.R.id.paste)
    }

    override fun onPaste(clip: Clip) {
        val connection = currentInputConnection ?: return
        val text = clip.text
        if (text != null) {
            connection.commitText(text, 1)
            return
        }
        val file = ClipboardHistory.imageFile(clip) ?: return
        val mime = "image/" + file.extension
        val accepted = currentInputEditorInfo.contentMimeTypes.orEmpty()
        if (accepted.none { ClipDescription.compareMimeTypes(mime, it) }) {
            Haptics.play(Haptic.Dismiss)
            return
        }
        val uri = FileProvider.getUriForFile(this, "$packageName.clips", file)
        connection.commitContent(InputContentInfo(uri, ClipDescription("clip", arrayOf(mime))), InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

    private companion object {
        const val PANEL_MARGIN = 6
        const val BLUR_RADIUS = 30
        const val SHIFT_LOCK_WINDOW = 300L
        const val WORDS_BEHIND = 160
        const val CONTEXT_BEHIND = 1000
    }
}
