package live.kaper

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable

@Composable
actual fun BoxScope.PlatformControls(onMove: (Float) -> Unit) = CursorJoystick(onMove = onMove)
