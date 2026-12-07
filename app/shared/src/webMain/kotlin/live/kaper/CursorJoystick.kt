package live.kaper

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.atan2

/**
 * Tracks the cursor position within the full window and returns the angle in degrees
 * relative to the center of the window.
 *
 * Angle mapping:
 * - 0°   : Right (3 o'clock)
 * - 90°  : Bottom (6 o'clock)
 * - 180° : Left (9 o'clock)
 * - 270° : Top (12 o'clock)
 *
 * @return A [State] holding the current angle in degrees (0f..360f).
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun CursorJoystick(
    modifier: Modifier = Modifier,
    onMove: (angleDegrees: Float) -> Unit
) {
    var windowSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { windowSize = it }
            .onPointerEvent(PointerEventType.Move) { event ->
                event.changes.firstOrNull()?.position?.let { position ->
                    val angleDegrees = if (windowSize.width == 0 || windowSize.height == 0) {
                        0f
                    } else {
                        val centerX = windowSize.width / 2f
                        val centerY = windowSize.height / 2f

                        val deltaX = position.x - centerX
                        val deltaY = position.y - centerY

                        val radians = atan2(-deltaY, deltaX)
                        var degrees = toDegrees(radians)

                        if (degrees < 0f) degrees += 360f

                        degrees
                    }

                    onMove(angleDegrees)
                }
            }
    )
}
