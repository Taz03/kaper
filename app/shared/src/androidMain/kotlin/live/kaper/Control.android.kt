package live.kaper

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
actual fun BoxScope.PlatformControls(onMove: (Float) -> Unit) = Joystick(
    modifier = Modifier
        .align(Alignment.BottomStart)
        .padding(32.dp),
    onAngleChange = onMove
)
