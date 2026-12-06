package live.kaper

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.roundToInt

@Composable
fun Game(viewModel: GameViewModel) {
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { viewportSize = it }
            .background(Color(0xFFE23D28))
    ) {
        if (viewModel.selfUuid != null) {
            var position by remember { mutableStateOf(Offset.Zero) }
            LaunchedEffect(viewModel.position[viewModel.selfUuid]) {
                viewModel.position[viewModel.selfUuid]?.let {
                    position = Offset(it.x, it.y)
                }
            }

            val desiredOffset = remember(position, viewportSize) {
                if (viewportSize == IntSize.Zero) Offset.Zero
                else {
                    val viewportCenter = Offset(
                        x = viewportSize.width / 2f,
                        y = viewportSize.height / 2f
                    )
                    // Shift the canvas by (Center - Target)
                    viewportCenter - position
                }
            }

            val textMeasurer = rememberTextMeasurer()

            Canvas(
                modifier = Modifier.fillMaxSize()
                    .graphicsLayer {
                        translationX = desiredOffset.x
                        translationY = desiredOffset.y
                    }
            ) {
                viewModel.boardRadius?.let {
                    drawCircle(
                        color = Color.LightGray,
                        radius = it,
                        center = Offset.Zero
                    )
                }

                viewModel.body.forEach { (key, value) ->
                    val playerData = viewModel.data[key] ?: return@forEach

                    val bodyPath = Path().apply {
                        moveTo(value.first().x, value.first().y)
                        value.forEach { lineTo(it.x, it.y) }
                    }

                    drawPath(
                        path = bodyPath,
                        color = Color(playerData.color).copy(alpha = 1f)
                    )
                }

                viewModel.livePath.forEach { (key, value) ->
                    if (value.isEmpty()) return@forEach
                    val playerData = viewModel.data[key] ?: return@forEach

                    val livePathPath = Path().apply {
                        moveTo(value.first().x, value.first().y)
                    }
                    value.forEach { livePathPath.lineTo(it.x, it.y) }

                    drawPath(
                        path = livePathPath,
                        color = Color(playerData.color).copy(alpha = .5f),
                        style = Stroke(width = 8f)
                    )
                }

                viewModel.position.forEach { (key, value) ->
                    if (key == viewModel.selfUuid) return@forEach

                    val playerData = viewModel.data[key] ?: return@forEach
                    val playerPosition = Offset(value.x, value.y)

                    drawCircle(
                        color = Color.White,
                        radius = 6f,
                        center = playerPosition
                    )
                    drawText(
                        textMeasurer = textMeasurer,
                        text = playerData.name,
                        topLeft = playerPosition,
                        style = TextStyle(
                            color = Color(playerData.color),
                            fontSize = TextUnit(12f, TextUnitType.Sp),
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }

                if (viewModel.data[viewModel.selfUuid] != null) drawCircle(
                    color = Color.White,
                    radius = 6f,
                    center = position
                )
            }
        }

        var areaCovered by remember { mutableStateOf(0) }
        LaunchedEffect(viewModel.body[viewModel.selfUuid]) {
            val selfUuid = viewModel.selfUuid ?: return@LaunchedEffect
            val boardRadius = viewModel.boardRadius ?: return@LaunchedEffect
            val body = viewModel.body[selfUuid] ?: return@LaunchedEffect

            val area = calculatePolygonArea(body) / 500
            val totalArea = 2 * PI * boardRadius

            areaCovered = ((area / totalArea) * 100).roundToInt()
        }

        Column(modifier = Modifier.align(Alignment.BottomStart).padding(4.dp)) {
            Text("Total players: ${viewModel.body.size}")
            Text("Area covered: $areaCovered%")
        }

        val control = remember { platformControls() }
        when(control) {
            Control.CURSOR -> CursorJoystick(Modifier.fillMaxSize()) { angle ->
                viewModel.sendAngle(Angle(angle))
            }

            Control.JOYSTICK -> Joystick(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(32.dp)
            ) { angle ->
                if (angle == -1f) viewModel.sendStopRotation()
                else viewModel.sendAngle(Angle(angle))
            }
        }
    }
}
