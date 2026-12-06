package live.kaper

import kotlinx.serialization.Serializable
import kotlin.uuid.Uuid

@Serializable
data class GameState(
    val boardRadius: Float,
    val nano: Long,
    val data: Map<Uuid, Player>,
    val body: Map<Uuid, List<Offset>>,
    val position: Map<Uuid, Offset>,
    val livePath: Map<Uuid, List<Offset>>
)
