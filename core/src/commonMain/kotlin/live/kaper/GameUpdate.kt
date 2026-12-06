package live.kaper

import kotlinx.serialization.Serializable
import kotlin.uuid.Uuid

@Serializable
data class GameUpdate(
    val nano: Long,
    val removed: List<Uuid>,
    val data: Map<Uuid, Player>,
    val body: Map<Uuid, List<Offset>>,
    val position: Map<Uuid, Offset>,
    val livePath: Map<Uuid, Offset>
)
