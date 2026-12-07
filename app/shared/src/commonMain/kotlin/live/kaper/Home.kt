package live.kaper

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlin.time.Clock

private val colors = listOf(
    Color(0xFFF25C66),
    Color(0xFF4F83F1),
    Color(0xFF34D399),
    Color(0xFFFB923C),
    Color(0xFFA78BFA),
    Color(0xFFF472B6),
    Color(0xFF22D3EE),
    Color(0xFFFACC15)
)

@Composable
fun Home(
    player: Player?,
    serverAddress: String,
    onStart: (Player, String) -> Unit
) = Column(
    modifier = Modifier.fillMaxSize()
        .verticalScroll(rememberScrollState())
        .windowInsetsPadding(WindowInsets.systemBars)
        .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    horizontalAlignment = Alignment.CenterHorizontally
) {
    Text(
        text = "Kaper",
        style = MaterialTheme.typography.displayLargeEmphasized
    )

    Spacer(Modifier.height(50.dp))

    var name by remember { mutableStateOf(player?.name.orEmpty()) }
    TextField(
        value = name,
        onValueChange = { name = it.trimStart() },
        placeholder = { Text("Name") },
        supportingText = {
            if (name.trim().length < 3) Text(
                text = "Name should be at least 3 characters long",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelMedium
            )
        }
    )

    var serverAddress by rememberSaveable { mutableStateOf(serverAddress) }
    TextField(
        value = serverAddress,
        onValueChange = { serverAddress = it.trim() },
        placeholder = { Text("Server address") },
        supportingText = {
            Column {
                if (serverAddress.isEmpty()) Text(
                    text = "Server address cannot be empty",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelMedium
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val coroutineScope = rememberCoroutineScope()
                    var testingPing by remember { mutableStateOf(false) }
                    var ping by remember { mutableStateOf(0) }

                    Button(
                        onClick = {
                            coroutineScope.launch {
                                testingPing = true

                                runCatching {
                                    val startTime = Clock.System.now().toEpochMilliseconds()

                                    ktorClient.webSocket("${serverAddress.trimEnd('/')}/ping") {
                                        val res = (incoming.receive() as? Frame.Text)?.readText()

                                        if (res == "Pong!") {
                                            val endTime = Clock.System.now().toEpochMilliseconds()
                                            ping = (endTime - startTime).toInt()
                                        }
                                    }
                                }

                                testingPing = false
                            }
                        },
                        enabled = !testingPing
                    ) {
                        Text("Test ping")
                    }

                    Text("$ping ms")
                }
            }
        }
    )

    var selectedColor by remember { mutableStateOf(player?.color?.let(::Color) ?: colors.first()) }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        colors.forEach {
            ColorBox(it, it == selectedColor) { selectedColor = it }
        }
    }

    Button(
        onClick = { onStart(Player(name.trim(), selectedColor.value), serverAddress) },
        modifier = Modifier.widthIn(max = 500.dp),
        enabled = name.length >= 3 && serverAddress.isNotBlank()
    ) {
        Text("Play")
    }
}

@Composable
private fun ColorBox(
    color: Color,
    isSelected: Boolean,
    onSelect: (Color) -> Unit
) = Box(
    modifier = Modifier.size(40.dp)
        .clickable { onSelect(color) }
        .then(
            if (isSelected) Modifier.border(
                width = 4.dp,
                color = Color.Black,
                shape = MaterialTheme.shapes.medium
            )
            else Modifier
        )
        .background(color = color, shape = MaterialTheme.shapes.medium)
)
