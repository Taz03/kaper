package live.kaper

import kotlin.math.PI

fun toDegrees(radians: Double): Double = radians * (180 / PI)

fun toRadians(degrees: Double): Double = degrees * (PI / 180)

fun toDegrees(radians: Float): Float = radians * (180 / PI.toFloat())

fun toRadians(degrees: Float): Float = degrees * (PI.toFloat() / 180)
