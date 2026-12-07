package live.kaper

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.browser.window

@Composable
actual fun BoxScope.PlatformControls(onMove: (Float) -> Unit) {
    val hasCursor = window.matchMedia("(pointer: fine)").matches

    if (hasCursor) CursorJoystick(onMove = onMove)
    else Joystick(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(32.dp),
        onAngleChange = onMove
    )
}
