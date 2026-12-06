package live.kaper

import kotlinx.serialization.Serializable
import kotlin.math.hypot

@Serializable
data class Offset(val x: Float, val y: Float) {
    fun distanceSquaredTo(other: Offset): Float {
        val dx = this.x - other.x
        val dy = this.y - other.y
        return dx * dx + dy * dy
    }

    fun distanceTo(other: Offset): Float = hypot(this.x - other.x, this.y - other.y)

    /**
     * Checks if the point is inside the offsets of the polygon.
     *
     * @param polygon The offsets of the given polygon.
     */
    fun isPointInPolygon(polygon: List<Offset>): Boolean {
        var inside = false
        val n = polygon.size

        // Loop through each edge of the polygon
        var j = n - 1
        for (i in 0 until n) {
            val pi = polygon[i]
            val pj = polygon[j]

            // Check if the ray crosses the edge's y-range
            val intersect =
                ((pi.y > y) != (pj.y > y)) && (x < (pj.x - pi.x) * (y - pi.y) / (pj.y - pi.y) + pi.x)

            if (intersect) inside = !inside
            j = i
        }

        return inside
    }
}
