package live.kaper

import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.ktor.client.*
import io.ktor.client.plugins.websocket.*
import io.ktor.serialization.deserialize
import io.ktor.serialization.kotlinx.*
import io.ktor.util.Platform
import io.ktor.websocket.Frame
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import kotlin.math.abs
import kotlin.uuid.Uuid

class GameViewModel : ViewModel() {
    companion object {
    }

    var isLoading by mutableStateOf(false)
        private set

    var selfUuid: Uuid? by mutableStateOf(null)
        private set

    private var previousAngle = -1f
    private val angleFlow = MutableSharedFlow<Float>(
        extraBufferCapacity = 5,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    fun sendAngle(angle: Angle) = viewModelScope.launch {
        val degrees = angle.degrees

        if (previousAngle == degrees) return@launch
        angleFlow.emit(degrees)
        previousAngle = degrees
    }
    fun sendStopRotation() = viewModelScope.launch {
        angleFlow.emit(-1f)
        previousAngle = -1f
    }

    private var nano: Long = 0
    var boardRadius: Float? by mutableStateOf(null)
        private set
    val data = mutableStateMapOf<Uuid, Player>()
    val body = mutableStateMapOf<Uuid, List<Offset>>()
    val position = mutableStateMapOf<Uuid, Offset>()
    val livePath = mutableStateMapOf<Uuid, SnapshotStateList<Offset>>()

    fun start(player: Player, serverAddress: String) = viewModelScope.launch {
        if (isLoading || selfUuid != null) return@launch

        isLoading = true

        data.clear()
        body.clear()
        position.clear()
        livePath.clear()

        ktorClient.webSocket(urlString = serverAddress) {
            sendSerialized(player)
            selfUuid = receiveDeserialized<Uuid>()

            isLoading = false

            val gameState = receiveDeserialized<GameState>()
            boardRadius = gameState.boardRadius

            data.putAll(gameState.data)
            body.putAll(gameState.body)
            position.putAll(gameState.position)
            gameState.livePath.forEach { (key, value) ->
                livePath[key] = mutableStateListOf<Offset>().apply { addAll(value) }
            }

            nano = gameState.nano

            val angleSendJob = launch {
                angleFlow.collect(::sendSerialized)
            }

            incoming.receiveAsFlow()
                .filterIsInstance<Frame.Binary>()
                .mapNotNull { converter?.deserialize<GameUpdate>(it) }
                .collect { update ->
                    if (nano >= update.nano) return@collect

                    nano = update.nano

                    data.putAll(update.data)

                    update.removed.forEach {
                        data -= it
                        body -= it
                        position -= it
                        livePath -= it
                    }

                    update.position.forEach { (key, value) -> position[key] = value }
                    update.body.forEach { (key, value) -> body[key] = value }

                    update.livePath.keys
                        .filterNot(livePath::containsKey)
                        .forEach { livePath[it] = mutableStateListOf() }

                    for ((key, value) in livePath) {
                        val newOffset = update.livePath[key]

                        if (newOffset != null) value.add(newOffset)
                        else livePath -= key
                    }
                }

            angleSendJob.cancel()
            selfUuid = null
        }

        isLoading = false
    }
}

fun calculatePolygonArea(vertices: List<Offset>): Double {
    if (vertices.size < 3) return 0.0

    var sum = 0.0
    val n = vertices.size

    for (i in vertices.indices) {
        val current = vertices[i]
        val next = vertices[(i + 1) % n]

        sum += (current.x * next.y) - (next.x * current.y)
    }

    return abs(sum) / 2.0
}
