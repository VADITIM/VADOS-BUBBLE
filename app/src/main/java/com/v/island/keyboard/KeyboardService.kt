package com.v.island.keyboard

import android.content.ClipDescription
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.util.Log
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
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.roundToInt

class KeyboardService : InputMethodService(), KeyboardActions {

    private val owner = OverlayOwner()
    private val state = KeyboardState()
    private var panel: View? = null
    private var blur: View? = null
    private var lastShiftAt = 0L
    private var isPredicting = false
    private var isLearning = false
    private var isAutoCapitalising = true
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "keyboard-prediction") }
    private val main = Handler(Looper.getMainLooper())
    private var generation = 0
    private val taps = ArrayList<Tap>()
    private var pendingTap: Tap? = null
    private var cursor = 0
    private var isReplacingWord = false
    private var correction: Correction? = null
    private var undo: Undo? = null
    private var isSpaceAdded = false
    private var isCorrecting = false
    private var lastTapAt = 0L
    private var isMarked = false
    private var markToken = 0
    private val corrections = ArrayList<Committed>()
    private var lastCorrection: Committed? = null
    private var revertible: Committed? = null
    private val guessTimes = ArrayList<Long>()
    private var slideText = ""
    private var slidePosition = 0
    private var shortcuts = emptyMap<String, String>()

    override fun onCreate() {
        super.onCreate()
        com.v.island.SettingsBackup.attach(applicationContext)
        Haptics.attach(this)
        ClipboardHistory.attach(this)
        worker.execute {
            val started = SystemClock.uptimeMillis()
            Prediction.attach({ path -> assets.open(path) }, File(filesDir, Prediction.LEARNED_FILE))
            Log.i(LOG_TAG, "prediction attached in ${SystemClock.uptimeMillis() - started} ms")
        }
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
        this.blur = blur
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
            view.top = state.panelTop
            SamsungBlur.apply(view, dp(BLUR_RADIUS), dp(CORNER).toFloat())
        }
        return root
    }

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        val panel = panel?.takeIf { it.isLaidOut } ?: return
        val location = IntArray(2)
        panel.getLocationInWindow(location)
        val bottom = location[1] + panel.height
        location[1] += state.panelTop
        val settled = bottom - (state.restTall * state.insetReach * resources.displayMetrics.density).roundToInt()
        val top = if (kotlin.math.abs(settled - location[1]) <= 1) location[1] else settled
        outInsets.contentTopInsets = top
        outInsets.visibleTopInsets = top
        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
        outInsets.touchableRegion.set(location[0], location[1], location[0] + panel.width, bottom)
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val preferences = Preferences.of(this)
        state.feels = FeelFor.entries.map { KeyFeel.of(Preferences.get(preferences, it.feelKey)).effect(Preferences.get(preferences, it.strengthKey) / 100f) }
        state.look = KeyLook { Preferences.get(preferences, it) }
        state.alternates = Preferences.keyboardAlternates(preferences)
        state.symbolPages = symbolPagesOf(Preferences.keyboardSymbolPages(preferences))
        shortcuts = Preferences.keyboardShortcuts(preferences)
        isAutoCapitalising = Preferences.get(preferences, Preferences.KEYBOARD_AUTO_CAPITALISE) == 1
        panel?.translationY = 0f
        state.panelShift = 0f
        val inputClass = info.inputType and InputType.TYPE_MASK_CLASS
        state.layer = if (inputClass == InputType.TYPE_CLASS_NUMBER || inputClass == InputType.TYPE_CLASS_PHONE) Layer.Symbols else Layer.Letters
        state.hasTypedSymbol = false
        state.shift = ShiftState.Off
        state.isClipboardOpen = false
        taps.clear()
        cursor = info.initialSelStart
        correction = null
        undo = null
        corrections.clear()
        lastCorrection = null
        revertible = null
        isMarked = false
        state.keptWord = null
        state.forgetting = null
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        val isSecret = variation == InputType.TYPE_TEXT_VARIATION_PASSWORD || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        val isAddress = variation == InputType.TYPE_TEXT_VARIATION_URI || variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS || variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS || variation == InputType.TYPE_TEXT_VARIATION_FILTER
        isPredicting = inputClass == InputType.TYPE_CLASS_TEXT && !isSecret && (info.inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) == 0
        isCorrecting = isPredicting && !isAddress
        isLearning = isCorrecting && (info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) == 0
        refresh(isSuggesting = true)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        currentInputConnection?.let(::unmark)
        worker.execute {
            logGuessTimes()
            Prediction.save()
        }
    }

    override fun onWindowHidden() {
        super.onWindowHidden()
        panel?.translationY = 0f
        state.panelShift = 0f
    }

    override fun onUpdateSelection(oldSelectionStart: Int, oldSelectionEnd: Int, newSelectionStart: Int, newSelectionEnd: Int, candidatesStart: Int, candidatesEnd: Int) {
        super.onUpdateSelection(oldSelectionStart, oldSelectionEnd, newSelectionStart, newSelectionEnd, candidatesStart, candidatesEnd)
        cursor = newSelectionStart
        val isSuggesting = newSelectionStart == newSelectionEnd
        if (!isSuggesting) {
            state.suggestions = emptyList()
            state.keptWord = null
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
        val at = cursor
        val isCorrectingField = isCorrecting
        val records = corrections.toList()
        worker.execute {
            val capsMode = if (isAutoShifting) connection.getCursorCapsMode(inputType) else 0
            val words = if (isGuessing) readWords(connection, length = CONTEXT_BEHIND) else null
            val rest = if (words != null) connection.getTextAfterCursor(WORDS_BEHIND, 0)?.toString().orEmpty().takeWhile(::isWordCharacter) else ""
            val isTyping = rest.isEmpty() && words != null && isTypedByTaps(words.typed, typedTaps)
            val started = System.nanoTime()
            val guess = words?.let { Prediction.guess(it.typed + rest, it.before + rest, typedTaps, !isTyping, isCorrectingField) }
            if (guess != null) guessTimes.add(System.nanoTime() - started)
            val record = if (words != null && !isTyping) records.lastOrNull { it.start == at - words.typed.length && it.word == words.typed + rest } else null
            val pending = if (words != null) guess?.correction?.let { Correction(words.typed, it, guess.alternatives, words.before.dropLast(words.typed.length)) } else null
            main.post {
                if (ticket != generation) return@post
                if (isAutoShifting && state.shift == shiftBefore) {
                    state.shift = if (capsMode != 0) ShiftState.Once else ShiftState.Off
                    state.isShiftByHand = false
                }
                if (isGuessing) {
                    val guessed = guess?.words.orEmpty()
                    state.suggestions = when {
                        record != null -> (listOf(record.typed) + guessed.filter { it != record.typed }).take(SUGGESTIONS)
                        pending != null -> (listOf(pending.word) + guessed.filter { it != pending.word }).take(SUGGESTIONS - 1)
                        else -> guessed
                    }
                    state.keptWord = pending?.typed
                    state.nextLetters = guess?.nextLetters.orEmpty()
                    isReplacingWord = guess != null && !isTyping
                    correction = pending
                    revertible = record
                }
            }
        }
    }

    override fun onKey(key: Key) {
        val connection = currentInputConnection ?: return
        unmark(connection)
        state.forgetting = null
        val lastUndo = undo
        undo = null
        val wasSpaceAdded = isSpaceAdded
        isSpaceAdded = false
        when (key) {
            is Key.Character -> {
                /* A symbol typed on the first symbols page and then the switch led on to the second page, though the symbol was all that was wanted; after one is typed the switch goes back to the letters. */
                if (state.layer == Layer.Symbols) state.hasTypedSymbol = true
                val text = cased(key.text, state.isShifted)
                val tap = pendingTap
                pendingTap = null
                if (!key.text.all { it.isLetter() }) {
                    learnTypedWord(connection, text)
                    lastCorrection = null
                }
                if (text.length == 1 && isWordCharacter(text[0])) taps.add(tap?.takeIf { it.character == text[0].lowercaseChar() } ?: Tap(text[0].lowercaseChar(), 0f, 0f, 0f))
                else taps.clear()
                /* A picked or corrected word adds its space, so a full stop or comma typed next stood apart from the word; the mark takes the added space's place and the space moves after it. */
                if (wasSpaceAdded && text in SPACE_TAKING_MARKS && connection.getTextBeforeCursor(1, 0) == " ") {
                    connection.beginBatchEdit()
                    connection.deleteSurroundingText(1, 0)
                    connection.commitText("$text ", 1)
                    connection.endBatchEdit()
                    isSpaceAdded = true
                } else connection.commitText(text, 1)
                if (state.shift == ShiftState.Once) state.shift = ShiftState.Off
            }
            Key.Space -> {
                val previous = lastCorrection
                lastCorrection = null
                if (!expandShortcut(connection) && !autocorrect(connection)) {
                    learnTypedWord(connection, " ")
                    connection.commitText(" ", 1)
                } else isSpaceAdded = true
                taps.clear()
                correction = null
                state.keptWord = null
                if (previous != null) reconsider(connection, previous)
            }
            Key.Backspace -> {
                lastCorrection = null
                if (lastUndo != null && revert(connection, lastUndo)) return
                taps.removeLastOrNull()
                sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            }
            Key.Enter -> {
                lastCorrection = null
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
                state.hasTypedSymbol = false
                state.shift = ShiftState.Off
                refresh(isSuggesting = false)
            }
            is Key.Gap -> Unit
        }
    }

    private fun expandShortcut(connection: InputConnection): Boolean {
        if (!isPredicting || shortcuts.isEmpty()) return false
        val typed = connection.getTextBeforeCursor(WORDS_BEHIND, 0)?.toString()?.takeLastWhile { !it.isWhitespace() }.orEmpty()
        if (typed.isEmpty()) return false
        val replacement = shortcuts[typed] ?: shortcuts.entries.firstOrNull { it.key.equals(typed, ignoreCase = true) }?.value ?: return false
        val committed = "$replacement "
        connection.beginBatchEdit()
        connection.deleteSurroundingText(typed.length, 0)
        connection.commitText(committed, 1)
        connection.endBatchEdit()
        undo = Undo(committed, typed, taps.toList())
        return true
    }

    private fun autocorrect(connection: InputConnection): Boolean {
        val pending = correction ?: return false
        val words = readWords(connection) ?: return false
        if (words.typed != pending.typed || !isTypedByTaps(words.typed, taps)) return false
        val committed = pending.word + " "
        val typedTaps = taps.toList()
        connection.beginBatchEdit()
        connection.deleteSurroundingText(words.typed.length, 0)
        connection.commitText(committed, 1)
        connection.endBatchEdit()
        undo = Undo(committed, words.typed, typedTaps)
        val start = absoluteCursor(connection, committed.length)?.minus(committed.length) ?: -1
        val record = Committed(start, pending.word, words.typed, pending.alternatives, pending.before)
        lastCorrection = record
        if (start >= 0) {
            corrections.add(record)
            if (corrections.size > KEPT_CORRECTIONS) corrections.removeAt(0)
            mark(connection, start, start + pending.word.length)
        }
        if (isLearning) worker.execute { Prediction.learn(pending.before, pending.word, words.typed, typedTaps) }
        return true
    }

    private fun absoluteCursor(connection: InputConnection, length: Int): Int? {
        val around = connection.getSurroundingText(length, 0, 0) ?: return null
        return if (around.offset < 0) null else around.offset + around.selectionStart
    }

    private fun mark(connection: InputConnection, start: Int, end: Int) {
        connection.setComposingRegion(start, end)
        isMarked = true
        val token = ++markToken
        main.postDelayed({ if (token == markToken) currentInputConnection?.let(::unmark) }, CORRECTED_MARK)
    }

    private fun unmark(connection: InputConnection) {
        if (!isMarked) return
        isMarked = false
        markToken++
        connection.finishComposingText()
    }

    private fun reconsider(connection: InputConnection, previous: Committed) {
        worker.execute {
            val before = connection.getTextBeforeCursor(WORDS_BEHIND, 0)?.toString() ?: return@execute
            if (!before.endsWith(" ")) return@execute
            val next = before.dropLast(1).takeLastWhile(::isWordCharacter)
            if (next.isEmpty() || !before.dropLast(next.length + 1).endsWith("${previous.word} ")) return@execute
            val better = Prediction.reconsider(previous.before, previous.alternatives, next) ?: return@execute
            main.post { swap(previous, better, next) }
        }
    }

    private fun swap(previous: Committed, better: String, next: String) {
        val connection = currentInputConnection ?: return
        val tail = "${previous.word} $next "
        if (connection.getTextBeforeCursor(tail.length, 0)?.toString() != tail) return
        unmark(connection)
        connection.beginBatchEdit()
        connection.deleteSurroundingText(tail.length, 0)
        connection.commitText("$better $next ", 1)
        connection.endBatchEdit()
        undo = null
        corrections.remove(previous)
        if (previous.start < 0) return
        corrections.add(Committed(previous.start, better, previous.typed, previous.alternatives, previous.before))
        mark(connection, previous.start, previous.start + better.length)
    }

    private fun revert(connection: InputConnection, undo: Undo): Boolean {
        val before = connection.getTextBeforeCursor(undo.committed.length, 0)?.toString() ?: return false
        if (before != undo.committed) return false
        connection.beginBatchEdit()
        connection.deleteSurroundingText(undo.committed.length, 0)
        connection.commitText(undo.typed, 1)
        connection.endBatchEdit()
        taps.clear()
        taps.addAll(undo.taps)
        corrections.removeAll { it.typed == undo.typed && it.word + " " == undo.committed }
        return true
    }

    private fun isTypedByTaps(typed: String, typedTaps: List<Tap>): Boolean {
        val offset = typedTaps.size - typed.length
        return offset >= 0 && typed.indices.all { typedTaps[offset + it].character == typed[it].lowercaseChar() }
    }

    private fun jumpToWrongWord(connection: InputConnection, from: Int, text: String) {
        val wrong = wordPattern.findAll(text).firstOrNull { match ->
            val word = match.value
            val isBesideDigit = text.getOrNull(match.range.first - 1)?.isDigit() == true || text.getOrNull(match.range.last + 1)?.isDigit() == true
            word.length > 1 && !isBesideDigit && !word.all { it.isUpperCase() } && !Prediction.isKnown(word)
        } ?: return
        val target = from + wrong.range.last + 1
        connection.setSelection(target, target)
    }

    private fun keep(word: String) {
        if (isLearning) worker.execute { Prediction.keep(word) }
    }

    override fun onLetterTap(tap: Tap) {
        val now = SystemClock.uptimeMillis()
        pendingTap = Tap(tap.character, tap.offsetX, tap.offsetY, tap.rowPitch, now - lastTapAt < HURRIED_TAP)
        lastTapAt = now
    }

    override fun onForget(word: String) {
        state.forgetting = null
        worker.execute { Prediction.forget(word) }
        refresh(isSuggesting = true)
    }

    override fun onDeleteWord() {
        val connection = currentInputConnection ?: return
        unmark(connection)
        taps.clear()
        undo = null
        lastCorrection = null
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

    // The cursor's neighbours were read after each arrow key, but the key lands in the app later, so the reads trailed the cursor; the slide now walks its own copy of the text taken when it starts.
    override fun onMoveCursor(steps: Int, isSelecting: Boolean, isStart: Boolean): Boolean {
        val connection = currentInputConnection ?: return false
        unmark(connection)
        taps.clear()
        undo = null
        lastCorrection = null
        if (isStart) {
            val before = connection.getTextBeforeCursor(SLIDE_REACH, 0)?.toString().orEmpty()
            slideText = before + connection.getTextAfterCursor(SLIDE_REACH, 0)?.toString().orEmpty()
            slidePosition = before.length
        }
        val isLeft = steps < 0
        val code = if (isLeft) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        var isWordPassed = false
        repeat(abs(steps)) {
            val next = slidePosition + if (isLeft) -1 else 1
            if (next < 0 || next > slideText.length) return isWordPassed
            slidePosition = next
            val isEdge = if (isLeft) isSlideWord(next) && !isSlideWord(next - 1) else isSlideWord(next - 1) && !isSlideWord(next)
            if (isEdge) isWordPassed = true
            sendArrow(connection, code, isSelecting)
        }
        return isWordPassed
    }

    override fun onMoveLine(lines: Int, isSelecting: Boolean) {
        val connection = currentInputConnection ?: return
        unmark(connection)
        taps.clear()
        undo = null
        lastCorrection = null
        val code = if (lines < 0) KeyEvent.KEYCODE_DPAD_UP else KeyEvent.KEYCODE_DPAD_DOWN
        repeat(abs(lines)) { sendArrow(connection, code, isSelecting) }
    }

    private fun sendArrow(connection: InputConnection, code: Int, isSelecting: Boolean) {
        if (!isSelecting) {
            sendDownUpKeyEvents(code)
            return
        }
        val shift = KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
        sendKey(connection, KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.ACTION_DOWN, shift)
        sendKey(connection, code, KeyEvent.ACTION_DOWN, shift)
        sendKey(connection, code, KeyEvent.ACTION_UP, shift)
        sendKey(connection, KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.ACTION_UP, 0)
    }

    private fun isSlideWord(index: Int) = slideText.getOrNull(index)?.let { it.isLetterOrDigit() || it == '\'' } == true

    private fun sendKey(connection: InputConnection, code: Int, action: Int, meta: Int) {
        val now = SystemClock.uptimeMillis()
        connection.sendKeyEvent(KeyEvent(now, now, action, code, 0, meta, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE))
    }

    override fun onPanelShift(pixels: Float) {
        panel?.translationY = pixels
    }

    override fun onPanelTop(pixels: Int) {
        blur?.top = pixels
        panel?.invalidate()
    }

    override fun onClose() = requestHideSelf(0)

    private class Words(val typed: String, val before: String)
    private class Correction(val typed: String, val word: String, val alternatives: List<Prediction.Scored>, val before: String)
    private class Committed(val start: Int, val word: String, val typed: String, val alternatives: List<Prediction.Scored>, val before: String)
    private class Undo(val committed: String, val typed: String, val taps: List<Tap>)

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
            if (!isTypedByTaps(words.typed, typedTaps)) return@execute
            Prediction.learn(words.before.dropLast(words.typed.length), words.typed, words.typed, typedTaps)
        }
    }

    override fun onSuggestion(word: String) {
        val connection = currentInputConnection ?: return
        unmark(connection)
        state.forgetting = null
        val words = readWords(connection) ?: return
        val after = connection.getTextAfterCursor(WRONG_WORD_REACH, 0)?.toString().orEmpty()
        val rest = after.takeWhile(::isWordCharacter)
        val trailingSpace = if (after.getOrNull(rest.length) == ' ') 1 else 0
        connection.beginBatchEdit()
        connection.deleteSurroundingText(words.typed.length, rest.length + trailingSpace)
        connection.commitText("$word ", 1)
        connection.endBatchEdit()
        val typedTaps = taps.toList()
        val isKept = word == correction?.typed || word == revertible?.typed
        revertible?.let { if (word == it.typed) corrections.remove(it) }
        val previous = lastCorrection
        lastCorrection = null
        taps.clear()
        correction = null
        revertible = null
        state.keptWord = null
        if (isReplacingWord) {
            val from = cursor - words.typed.length + word.length + 1
            val remaining = after.drop(rest.length + trailingSpace)
            worker.execute { jumpToWrongWord(connection, from, remaining) }
        }
        if (isLearning) worker.execute { Prediction.learn(words.before.dropLast(words.typed.length), word, words.typed, typedTaps) }
        if (isKept) keep(word)
        if (previous != null && !isReplacingWord) reconsider(connection, previous)
        if (state.shift == ShiftState.Once) state.shift = ShiftState.Off
        isSpaceAdded = !isReplacingWord
    }

    private fun exactOrZero(measureSpec: Int) = if (View.MeasureSpec.getMode(measureSpec) == View.MeasureSpec.EXACTLY) View.MeasureSpec.getSize(measureSpec) else 0

    override fun onTwoFingerSwipe(isDown: Boolean) {
        val connection = currentInputConnection ?: return
        unmark(connection)
        if (isDown) {
            connection.performContextMenuAction(android.R.id.selectAll)
            connection.performContextMenuAction(android.R.id.copy)
        } else if (!pasteNewestImage(connection)) connection.performContextMenuAction(android.R.id.paste)
    }

    /* A two-finger paste only pasted the clipboard, so a screenshot just taken had to be shared into the app by hand; whichever is newer of the latest screenshot and the latest copy is pasted, an image only where the field takes one. */
    private fun pasteNewestImage(connection: InputConnection): Boolean {
        val copiedClip = ClipboardHistory.clips.maxByOrNull { it.id }
        val clipboardAt = getSystemService(android.content.ClipboardManager::class.java).primaryClipDescription?.timestamp ?: 0L
        val copiedAt = maxOf(clipboardAt, copiedClip?.id ?: 0L)
        val screenshot = newestScreenshot()
        if (screenshot != null && screenshot.lastModified() > copiedAt) {
            val staged = File(File(cacheDir, PASTED).apply { mkdirs() }, "screenshot." + screenshot.extension.lowercase())
            if (runCatching { screenshot.copyTo(staged, overwrite = true) }.isFailure) return false
            return commitImage(connection, staged)
        }
        if (copiedClip == null || copiedClip.id < clipboardAt - CLIP_TOLERANCE) return false
        val file = ClipboardHistory.imageFile(copiedClip) ?: return false
        return commitImage(connection, file)
    }

    private fun newestScreenshot(): File? {
        if (!android.os.Environment.isExternalStorageManager()) return null
        return listOf(android.os.Environment.DIRECTORY_DCIM, android.os.Environment.DIRECTORY_PICTURES)
            .flatMap { File(android.os.Environment.getExternalStoragePublicDirectory(it), "Screenshots").listFiles().orEmpty().toList() }
            .filter { it.isFile && it.extension.lowercase() in SCREENSHOT_TYPES }
            .maxByOrNull { it.lastModified() }
    }

    private fun commitImage(connection: InputConnection, file: File): Boolean {
        val extension = file.extension.lowercase()
        val mime = "image/" + if (extension == "jpg") "jpeg" else extension
        if (currentInputEditorInfo.contentMimeTypes.orEmpty().none { ClipDescription.compareMimeTypes(mime, it) }) return false
        val uri = FileProvider.getUriForFile(this, "$packageName.clips", file)
        return connection.commitContent(InputContentInfo(uri, ClipDescription("clip", arrayOf(mime))), InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)
    }

    override fun onPaste(clip: Clip) {
        val connection = currentInputConnection ?: return
        unmark(connection)
        taps.clear()
        lastCorrection = null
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

    private fun logGuessTimes() {
        if (guessTimes.isEmpty()) return
        val sorted = guessTimes.sorted()
        Log.i(LOG_TAG, "prediction ${sorted.size} guesses, p50 ${sorted[sorted.size / 2] / 1000} µs, p99 ${sorted[(sorted.size - 1) * 99 / 100] / 1000} µs")
        guessTimes.clear()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

    private companion object {
        val SPACE_TAKING_MARKS = setOf(".", ",", "!", "?", ";", ":")
        const val PANEL_MARGIN = 6
        // Mirrors the pasted cache-path in res/xml/clips.xml.
        const val PASTED = "pasted"
        val SCREENSHOT_TYPES = setOf("png", "jpg", "jpeg", "webp")
        const val CLIP_TOLERANCE = 2000L
        const val BLUR_RADIUS = 30
        const val SHIFT_LOCK_WINDOW = 300L
        const val WORDS_BEHIND = 160
        const val CONTEXT_BEHIND = 1000
        const val WRONG_WORD_REACH = 4000
        const val KEPT_CORRECTIONS = 20
        const val CORRECTED_MARK = 1500L
        const val HURRIED_TAP = 120L
        const val SLIDE_REACH = 5000
        const val LOG_TAG = "IslandBubble"
        // Mirrors LIMIT in Prediction.kt: the strip's slots.
        const val SUGGESTIONS = 3
        // Mirrors Prediction's word pattern, so a word the service jumps to is the word the engine reads.
        val wordPattern = Regex("\\p{L}+(?:'\\p{L}+)*")
    }
}
