package live.kaper

import kotlinx.browser.window

actual fun platformControls(): Control {
    val hasCursor = window.matchMedia("(pointer: fine)").matches

    return if (hasCursor) Control.CURSOR else Control.JOYSTICK
}
