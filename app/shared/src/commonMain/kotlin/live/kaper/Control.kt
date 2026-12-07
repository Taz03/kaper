package live.kaper

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable

@Composable
expect fun BoxScope.PlatformControls(onMove: (angleDegree: Float) -> Unit)
