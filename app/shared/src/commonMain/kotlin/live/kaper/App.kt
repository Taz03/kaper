package live.kaper

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun App() {
    val viewModel = viewModel { GameViewModel() }

    var player: Player? by remember { mutableStateOf(null) }
    var serverAddress: String by remember { mutableStateOf("") }
    if (viewModel.selfUuid == null) Home(
        player = player,
        serverAddress = serverAddress,
        onStart = { val1, val2 ->
            player = val1
            serverAddress = val2
            viewModel.start(val1, val2)
        }
    )
    else Game(viewModel)

    if (viewModel.isLoading) Dialog(onDismissRequest = {}) {
        CircularProgressIndicator()
    }
}
