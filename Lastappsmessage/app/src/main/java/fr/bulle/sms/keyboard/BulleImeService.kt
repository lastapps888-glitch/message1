package fr.bulle.sms.keyboard

import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.ViewTreeLifecycleOwner
import androidx.lifecycle.ViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.ViewTreeSavedStateRegistryOwner
import fr.bulle.sms.R
import fr.bulle.sms.data.Settings
import fr.bulle.sms.ui.AppStyle

enum class Layer { LETTERS, SYMBOLS, EMOJI }
enum class Shift { OFF, ONCE, CAPS }

/**
 * Clavier complet Lastappsmessage (AZERTY), utilisable dans toutes les applis.
 * Aucune permission réseau : rien ne sort du téléphone, rien n'est enregistré.
 */
class BulleImeService : InputMethodService(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    // --- Compose dans un service : il faut fournir soi-même les « owners » ---
    private val registry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedState = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    // --- État du clavier, observé par l'interface ---
    var layer by mutableStateOf(Layer.LETTERS)
    var shift by mutableStateOf(Shift.OFF)
    var accents by mutableStateOf<List<String>?>(null)
    var enterLabel by mutableStateOf("↵")
    var layout by mutableStateOf(Layouts.AZERTY)
    var style by mutableStateOf(AppStyle.NORMAL)
    var swipeAlts by mutableStateOf<List<String>?>(null)

    private var lastSwipeLen = 0
    private val dicts = HashMap<String, List<Word>>()
    private val decoders = HashMap<String, SwipeDecoder>()
    private val prefs by lazy { getSharedPreferences("clavier", MODE_PRIVATE) }

    override fun onCreate() {
        super.onCreate()
        savedState.performAttach()
        savedState.performRestore(null)
        registry.currentState = Lifecycle.State.CREATED
        layout = Layouts.byId(prefs.getString("layout", null))
        style = Settings.style(this)
    }

    override fun onCreateInputView(): View {
        val view = ComposeView(this).apply { setContent { KeyboardView(this@BulleImeService) } }
        val decor = window.window?.decorView
        listOfNotNull(decor, view).forEach {
            ViewTreeLifecycleOwner.set(it, this)
            ViewTreeViewModelStoreOwner.set(it, this)
            ViewTreeSavedStateRegistryOwner.set(it, this)
        }
        registry.currentState = Lifecycle.State.RESUMED
        return view
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        style = Settings.style(this)
        clearTransient()
        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        layer = if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE) Layer.SYMBOLS else Layer.LETTERS
        enterLabel = if (enterInsertsNewLine(info)) "↵" else when (info.imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_SEND -> "➤"
            EditorInfo.IME_ACTION_SEARCH -> "🔍"
            EditorInfo.IME_ACTION_DONE -> "✓"
            else -> "→"
        }
        val caps = currentInputConnection?.getCursorCapsMode(info.inputType) ?: 0
        shift = if (caps != 0) Shift.ONCE else Shift.OFF
    }

    override fun onDestroy() {
        super.onDestroy()
        registry.currentState = Lifecycle.State.DESTROYED
        store.clear()
    }

    // --- Actions appelées par les touches ---

    /** Une lettre ou un symbole : respecte la majuscule en cours. */
    fun type(s: String) {
        val out = if (shift != Shift.OFF) s.uppercase() else s
        currentInputConnection?.commitText(out, 1)
        if (shift == Shift.ONCE) shift = Shift.OFF
        clearTransient()
    }

    /** Texte tel quel (emojis, accents déjà choisis). */
    fun commit(s: String) {
        currentInputConnection?.commitText(s, 1)
        clearTransient()
    }

    fun pickAccent(s: String) = type(s)

    fun backspace() {
        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        clearTransient()
    }

    fun space() {
        val ic = currentInputConnection ?: return
        ic.commitText(" ", 1)
        clearTransient()
        // Majuscule automatique après « . », « ! » ou « ? » suivi d'un espace
        val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
        if (before.length == 2 && before[0] in ".!?" && shift == Shift.OFF) shift = Shift.ONCE
    }

    fun enter() {
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo
        if (info == null || enterInsertsNewLine(info)) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        } else {
            ic.performEditorAction(info.imeOptions and EditorInfo.IME_MASK_ACTION)
        }
        clearTransient()
    }

    fun cycleShift(doubleTap: Boolean = false) {
        shift = when {
            doubleTap -> Shift.CAPS
            shift == Shift.OFF -> Shift.ONCE
            else -> Shift.OFF
        }
    }

    fun showPicker() {
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
    }

    private fun enterInsertsNewLine(info: EditorInfo): Boolean {
        val action = info.imeOptions and EditorInfo.IME_MASK_ACTION
        val noAction = (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        return noAction || action == EditorInfo.IME_ACTION_NONE || action == EditorInfo.IME_ACTION_UNSPECIFIED
    }

    private fun clearTransient() {
        accents = null
        swipeAlts = null
    }

    // --- Disposition ---

    fun nextLayout() {
        layout = Layouts.next(layout)
        prefs.edit().putString("layout", layout.id).apply()
        clearTransient()
    }

    // --- Saisie par glissement ---

    private fun wordsFor(lang: String): List<Word> = dicts.getOrPut(lang) {
        val res = when (lang) {
            "en" -> R.raw.words_en
            "de" -> R.raw.words_de
            else -> R.raw.words_fr
        }
        resources.openRawResource(res).bufferedReader().use { it.readText() }
            .split(Regex("\\s+")).filter { it.isNotBlank() }
            .mapIndexedNotNull { i, w -> Word.of(w, i) }
    }

    /** [path] et [rowUnits] sont exprimés en largeurs de touche. Renvoie les meilleurs mots, du plus probable au moins probable. */
    fun decodeSwipe(path: List<Offset>, rowUnits: Float): List<String> {
        val dec = decoders.getOrPut(layout.id) { SwipeDecoder(wordsFor(layout.lang), layout) }
        return dec.decode(path, rowUnits)
    }

    private fun withCase(w: String): String = when (shift) {
        Shift.OFF -> w
        Shift.ONCE -> w.replaceFirstChar { it.uppercase() }
        Shift.CAPS -> w.uppercase()
    }

    /** Insère le meilleur mot suivi d'un espace ; les autres restent proposés dans le bandeau. */
    fun commitSwipe(words: List<String>) {
        val ic = currentInputConnection ?: return
        if (words.isEmpty()) return
        val cased = words.map { withCase(it) }
        ic.commitText(cased[0] + " ", 1)
        lastSwipeLen = cased[0].length + 1
        if (shift == Shift.ONCE) shift = Shift.OFF
        accents = null
        swipeAlts = cased
    }

    /** Remplace le mot glissé par une autre proposition du bandeau. */
    fun replaceSwipe(word: String) {
        val ic = currentInputConnection ?: return
        ic.deleteSurroundingText(lastSwipeLen, 0)
        ic.commitText("$word ", 1)
        lastSwipeLen = word.length + 1
    }
}
