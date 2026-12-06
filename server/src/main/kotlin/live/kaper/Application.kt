package live.kaper

import io.ktor.serialization.*
import io.ktor.serialization.kotlinx.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import io.ktor.websocket.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import live.kaper.game.Game
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalSerializationApi::class)
fun main(): Unit = runBlocking {
    val game = Game()

    val gameJob = with(game) {
        gameLoop()
    }

    val ktorJob = launch {
        embeddedServer(Netty, port = 8080, host = "0.0.0.0") {
            install(WebSockets) {
                contentConverter = KotlinxWebsocketSerializationConverter(ProtoBuf)
            }

            module(game)
        }.startSuspend(wait = true)
    }

    joinAll(gameJob, ktorJob)
}

fun Application.module(game: Game) = routing {
    webSocket("/ping") {
        send(Frame.Text("Pong!"))
    }

    webSocket {
        val player = receiveDeserialized<Player>()
        val uuid = game.newPlayer(player)

        sendSerialized(uuid)
        sendSerialized(game.toGameState())

        val broadcastJob = launch {
            game.gameUpdateFlow.collect(::sendSerialized)
        }

        val closeOnDeathJob = launch {
            while (isActive) {
                delay(1.seconds)
                if (!game.hasPlayer(uuid)) {
                    delay(3.seconds)
                    close(CloseReason(CloseReason.Codes.NORMAL, "You Died"))
                }
            }
        }

        incoming.consumeAsFlow()
            .filterIsInstance<Frame.Binary>()
            .mapNotNull { converter?.deserialize<Float>(it) }
            .collect { degree ->
                game.updateDesiredAngle(uuid, degree)
            }

        outgoing.invokeOnClose {
            broadcastJob.cancel()
            closeOnDeathJob.cancel()

            game.removePlayer(uuid)
        }
    }
}
