package live.kaper

enum class Control {
    CURSOR, JOYSTICK
}

expect fun platformControls(): Control
