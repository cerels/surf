package app.surf.tv.ui.remote

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type

/** Everything a TV remote, game pad or keyboard can send that the app reacts to. */
enum class RemoteKey(val digit: Int = -1) {
    Up, Down, Left, Right, Ok, Back,
    ChannelUp, ChannelDown, PageUp, PageDown,
    Menu, Guide, Info, Last, Red, Green, Yellow, Blue,
    NextPlaylist, PreviousPlaylist, Audio, Captions,
    D0(0), D1(1), D2(2), D3(3), D4(4), D5(5), D6(6), D7(7), D8(8), D9(9),
    ;

    val isDigit: Boolean get() = digit >= 0

    companion object {
        private val digits = listOf(D0, D1, D2, D3, D4, D5, D6, D7, D8, D9)

        fun of(keyCode: Int): RemoteKey? = when (keyCode) {
            in AndroidKeyEvent.KEYCODE_0..AndroidKeyEvent.KEYCODE_9 -> digits[keyCode - AndroidKeyEvent.KEYCODE_0]
            in AndroidKeyEvent.KEYCODE_NUMPAD_0..AndroidKeyEvent.KEYCODE_NUMPAD_9 ->
                digits[keyCode - AndroidKeyEvent.KEYCODE_NUMPAD_0]
            else -> named[keyCode]
        }

        private val named: Map<Int, RemoteKey> = mapOf(
            AndroidKeyEvent.KEYCODE_DPAD_UP to Up,
            AndroidKeyEvent.KEYCODE_DPAD_DOWN to Down,
            AndroidKeyEvent.KEYCODE_DPAD_LEFT to Left,
            AndroidKeyEvent.KEYCODE_DPAD_RIGHT to Right,
            AndroidKeyEvent.KEYCODE_DPAD_CENTER to Ok,
            AndroidKeyEvent.KEYCODE_ENTER to Ok,
            AndroidKeyEvent.KEYCODE_NUMPAD_ENTER to Ok,
            AndroidKeyEvent.KEYCODE_BUTTON_A to Ok,
            AndroidKeyEvent.KEYCODE_BACK to Back,
            AndroidKeyEvent.KEYCODE_ESCAPE to Back,
            AndroidKeyEvent.KEYCODE_BUTTON_B to Back,
            AndroidKeyEvent.KEYCODE_CHANNEL_UP to ChannelUp,
            AndroidKeyEvent.KEYCODE_CHANNEL_DOWN to ChannelDown,
            AndroidKeyEvent.KEYCODE_PAGE_UP to PageUp,
            AndroidKeyEvent.KEYCODE_PAGE_DOWN to PageDown,
            AndroidKeyEvent.KEYCODE_MENU to Menu,
            AndroidKeyEvent.KEYCODE_BUTTON_Y to Menu,
            AndroidKeyEvent.KEYCODE_GUIDE to Guide,
            AndroidKeyEvent.KEYCODE_TV_INPUT to Guide,
            AndroidKeyEvent.KEYCODE_INFO to Info,
            AndroidKeyEvent.KEYCODE_LAST_CHANNEL to Last,
            AndroidKeyEvent.KEYCODE_PROG_RED to Red,
            AndroidKeyEvent.KEYCODE_PROG_GREEN to Green,
            AndroidKeyEvent.KEYCODE_PROG_YELLOW to Yellow,
            AndroidKeyEvent.KEYCODE_PROG_BLUE to Blue,
            AndroidKeyEvent.KEYCODE_MEDIA_NEXT to NextPlaylist,
            AndroidKeyEvent.KEYCODE_MEDIA_PREVIOUS to PreviousPlaylist,
            AndroidKeyEvent.KEYCODE_MEDIA_AUDIO_TRACK to Audio,
            AndroidKeyEvent.KEYCODE_CAPTIONS to Captions,
        )
    }
}

/** A finished press. [long] is only set for OK, held past the system long-press delay. */
data class RemotePress(val key: RemoteKey, val repeat: Boolean = false, val long: Boolean = false)

/**
 * Turns raw key events into presses. OK fires on release so a hold can become a long press;
 * every other key fires on key-down, with repeats flagged so callers can ignore auto-repeat.
 */
class RemoteKeyReader {
    private var okPending = false

    fun read(event: KeyEvent): RemotePress? {
        val native = event.nativeKeyEvent
        val key = RemoteKey.of(native.keyCode) ?: return null
        val down = event.type == KeyEventType.KeyDown
        if (key != RemoteKey.Ok) {
            return if (down) RemotePress(key, repeat = native.repeatCount > 0) else null
        }
        return when {
            down && native.repeatCount == 0 -> {
                okPending = true
                null
            }
            down && native.repeatCount == 1 && okPending -> {
                okPending = false
                RemotePress(key, long = true)
            }
            !down && okPending -> {
                okPending = false
                RemotePress(key)
            }
            else -> null
        }
    }

    fun handles(event: KeyEvent): Boolean = RemoteKey.of(event.nativeKeyEvent.keyCode) != null
}
