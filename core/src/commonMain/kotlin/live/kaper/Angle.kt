package live.kaper

import kotlin.math.abs
import kotlin.math.roundToInt

class Angle : Comparable<Angle> {
    companion object {
        val ZERO = Angle(0f)
    }

    val degrees: Float

    val radians: Float
        get() = toRadians(degrees)

    constructor(degrees: Float) {
        val normalized = abs(degrees) % 360
        this.degrees = if (degrees < 0f) 360f - normalized else normalized
    }

    override operator fun compareTo(other: Angle): Int = (degrees - other.degrees).roundToInt()

    operator fun plus(otherAngle: Float): Angle = Angle(degrees + otherAngle)
    operator fun plus(otherAngle: Angle): Angle = plus(otherAngle.degrees)

    operator fun minus(otherAngle: Float): Angle = Angle(degrees - otherAngle)
    operator fun minus(otherAngle: Angle): Angle = minus(otherAngle.degrees)
}
