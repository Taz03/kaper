package live.kaper

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun Joystick(
    modifier: Modifier = Modifier,
    baseRadius: Dp = 72.dp,
    knobRadius: Dp = 28.dp,
    deadZoneFraction: Float = 0.1f,
    baseColor: Color = Color(0x33FFFFFF),
    baseBorderColor: Color = Color(0x88FFFFFF),
    knobColor: Color = Color(0xDDFFFFFF),
    onAngleChange: (angleDegrees: Float) -> Unit
) {
    val density = LocalDensity.current
    val baseRadiusPx = with(density) { baseRadius.toPx() }
    val knobRadiusPx = with(density) { knobRadius.toPx() }
    val maxTravelPx = (baseRadiusPx - knobRadiusPx).coerceAtLeast(1f)
    val deadZonePx = maxTravelPx * deadZoneFraction.coerceIn(0f, 0.8f)

    // Offset of the knob relative to the center of the joystick base
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    fun resetJoystick() {
        knobOffset = Offset.Zero
        onAngleChange(-1f)
    }

    fun updateFromOffset(rawOffset: Offset) {
        val distance = hypot(rawOffset.x, rawOffset.y)
        val clampedDistance = distance.coerceAtMost(maxTravelPx)

        val unitX = if (distance > 0f) rawOffset.x / distance else 0f
        val unitY = if (distance > 0f) rawOffset.y / distance else 0f

        knobOffset = Offset(
            x = unitX * clampedDistance,
            y = unitY * clampedDistance
        )

        if (clampedDistance <= deadZonePx) {
            onAngleChange(-1f)
            return
        }

        // Screen coordinates: +X is right (0°), +Y is down (90°), clockwise increases angle
        val radians = atan2(-unitY.toDouble(), unitX.toDouble())
        val degrees = ((toDegrees(radians) + 360.0) % 360.0).toFloat()

        onAngleChange(degrees)
    }

    Canvas(
        modifier = modifier
            .size(baseRadius * 2)
            .pointerInput(baseRadiusPx, knobRadiusPx, deadZonePx) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        val centered = startOffset - Offset(baseRadiusPx, baseRadiusPx)
                        updateFromOffset(centered)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        updateFromOffset(knobOffset + dragAmount)
                    },
                    onDragEnd = {
                        resetJoystick()
                    },
                    onDragCancel = {
                        resetJoystick()
                    }
                )
            }
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)

        // Outer base circle
        drawCircle(
            color = baseColor,
            radius = baseRadiusPx,
            center = center
        )
        drawCircle(
            color = baseBorderColor,
            radius = baseRadiusPx,
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )

        // Inner thumb knob
        val knobCenter = center + knobOffset
        drawCircle(
            color = knobColor,
            radius = knobRadiusPx,
            center = knobCenter
        )
    }
}
