package com.v.island.keyboard

import android.content.ClipDescription
import android.inputmethodservice.InputMethodService
import android.os.SystemClock
import android.text.InputType
import android.view.Gravity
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
import kotlin.math.roundToInt

class KeyboardService : InputMethodService() {

    private val owner = OverlayOwner()
    private val state = KeyboardState()
    private var panel: View? = null
    private var lastShiftAt = 0L
    private var isPredicting = false
    private var isLearning = false

    override fun onCreate() {
        super.onCreate()
        Haptics.attach(this)
        ClipboardHistory.attach(this)
        Prediction.attach(this)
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
        val keys = ComposeView(this).apply { setContent { Keyboard(state, ::onKey, ::onPaste, ::onTwoFingerSwipe, ::onSuggestion) } }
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
        state.feel = KeyFeel.of(Preferences.get(preferences, Preferences.KEYBOARD_VIBRATION))
        state.feelStrength = Preferences.get(preferences, Preferences.KEYBOARD_VIBRATION_STRENGTH) / 100f
        val inputClass = info.inputType and InputType.TYPE_MASK_CLASS
        state.layer = if (inputClass == InputType.TYPE_CLASS_NUMBER || inputClass == InputType.TYPE_CLASS_PHONE) Layer.Symbols else Layer.Letters
        state.shift = ShiftState.Off
        state.isClipboardOpen = false
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        val isSecret = variation == InputType.TYPE_TEXT_VARIATION_PASSWORD || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        isPredicting = inputClass == InputType.TYPE_CLASS_TEXT && !isSecret && (info.inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) == 0
        isLearning = isPredicting && (info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) == 0
        updateAutoShift()
        updateSuggestions()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        Prediction.save()
    }

    override fun onUpdateSelection(oldSelectionStart: Int, oldSelectionEnd: Int, newSelectionStart: Int, newSelectionEnd: Int, candidatesStart: Int, candidatesEnd: Int) {
        super.onUpdateSelection(oldSelectionStart, oldSelectionEnd, newSelectionStart, newSelectionEnd, candidatesStart, candidatesEnd)
        updateAutoShift()
        if (newSelectionStart == newSelectionEnd) updateSuggestions() else state.suggestions = emptyList()
    }

    private fun updateAutoShift() {
        if (state.shift == ShiftState.Locked || state.layer != Layer.Letters) return
        val connection = currentInputConnection ?: return
        val capsMode = connection.getCursorCapsMode(currentInputEditorInfo.inputType)
        state.shift = if (capsMode != 0) ShiftState.Once else ShiftState.Off
    }

    private fun onKey(key: Key) {
        val connection = currentInputConnection ?: return
        when (key) {
            is Key.Character -> {
                if (!key.text.all { it.isLetter() }) learnTypedWord()
                connection.commitText(cased(key.text, state.shift != ShiftState.Off), 1)
                if (state.shift == ShiftState.Once) state.shift = ShiftState.Off
            }
            Key.Space -> {
                learnTypedWord()
                connection.commitText(" ", 1)
            }
            Key.Backspace -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            Key.Enter -> {
                learnTypedWord()
                sendKeyChar('\n')
            }
            Key.Shift -> {
                val now = SystemClock.uptimeMillis()
                state.shift = when {
                    state.shift == ShiftState.Once && now - lastShiftAt < SHIFT_LOCK_WINDOW -> ShiftState.Locked
                    state.shift == ShiftState.Off -> ShiftState.Once
                    else -> ShiftState.Off
                }
                lastShiftAt = now
            }
            is Key.Switch -> {
                state.layer = key.layer
                state.shift = ShiftState.Off
                updateAutoShift()
            }
            is Key.Gap -> Unit
        }
    }

    private class Words(val previous: String?, val typed: String)

    private fun readWords(): Words? {
        val before = currentInputConnection?.getTextBeforeCursor(WORDS_BEHIND, 0)?.toString() ?: return null
        val typed = before.takeLastWhile(::isWordCharacter)
        val rest = before.dropLast(typed.length)
        val gap = rest.takeLastWhile { it == ' ' }
        val previous = rest.dropLast(gap.length).takeLastWhile(::isWordCharacter).takeIf { gap.isNotEmpty() && it.isNotEmpty() }
        return Words(previous, typed)
    }

    private fun isWordCharacter(character: Char) = character.isLetter() || character == '\''

    private fun updateSuggestions() {
        val words = readWords().takeIf { isPredicting }
        state.suggestions = if (words == null) emptyList() else Prediction.suggest(words.previous, words.typed)
    }

    private fun learnTypedWord() {
        if (!isLearning) return
        val words = readWords() ?: return
        Prediction.learn(words.previous, words.typed)
    }

    private fun onSuggestion(word: String) {
        val connection = currentInputConnection ?: return
        val words = readWords() ?: return
        connection.beginBatchEdit()
        connection.deleteSurroundingText(words.typed.length, 0)
        connection.commitText("$word ", 1)
        connection.endBatchEdit()
        if (isLearning) Prediction.learn(words.previous, word)
        if (state.shift == ShiftState.Once) state.shift = ShiftState.Off
    }

    private fun exactOrZero(measureSpec: Int) = if (View.MeasureSpec.getMode(measureSpec) == View.MeasureSpec.EXACTLY) View.MeasureSpec.getSize(measureSpec) else 0

    private fun onTwoFingerSwipe(isDown: Boolean) {
        val connection = currentInputConnection ?: return
        if (isDown) {
            connection.performContextMenuAction(android.R.id.selectAll)
            connection.performContextMenuAction(android.R.id.copy)
        } else connection.performContextMenuAction(android.R.id.paste)
    }

    private fun onPaste(clip: Clip) {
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
        const val WORDS_BEHIND = 64
    }
}
