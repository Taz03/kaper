package live.kaper.game

import kotlinx.coroutines.CloseableCoroutineDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.newSingleThreadContext
import live.kaper.Angle
import live.kaper.GameState
import live.kaper.GameUpdate
import live.kaper.Offset
import live.kaper.Player
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class Game {
    companion object {
        private const val BOARD_RADIUS = 2_500f
        private const val INITIAL_RADIUS = 50f

        private const val TPS = 30
        private const val SPEED = 6f
        private const val ANGULAR_ACCELERATION = 10f

        /**
         * Returns a uniformly distributed random point inside a circle.
         *
         * @param radius The radius of the circle (must be >= 0).
         */
        private fun randomPointInCircle(radius: Float = BOARD_RADIUS - (2 * INITIAL_RADIUS)): Offset {
            require(radius >= 0.0) { "Radius must be non-negative." }

            // Use sqrt() so the area density remains uniform across the circle
            val r = radius * sqrt(Random.nextFloat())
            val theta = Random.nextFloat() * 2 * PI.toFloat()

            val x = r * cos(theta)
            val y = r * sin(theta)

            return Offset(x, y)
        }

        /**
         * Returns list of offsets to make a circle around the center.
         *
         * @param center The center point of the generated circle.
         * @param radius The radius of the circle to generate.
         * @param steps The number of sides the circle will have.
         */
        private fun generateCircleOffsets(
            center: Offset,
            radius: Float = INITIAL_RADIUS,
            steps: Int = (radius / 2).roundToInt()
        ): List<Offset> {
            if (steps <= 0) return emptyList()

            val offsets = mutableListOf<Offset>()
            val angleStep = (2.0 * PI / steps).toFloat()

            for (i in 0..steps) {
                val angle = i * angleStep
                val x = center.x + radius * cos(angle)
                val y = center.y + radius * sin(angle)
                offsets.add(Offset(x, y))
            }

            return offsets.toList()
        }

        fun calculatePolygonArea(vertices: List<Offset>): Float {
            var sum = 0f
            val n = vertices.size

            for (i in vertices.indices) {
                val current = vertices[i]
                val next = vertices[(i + 1) % n]

                sum += (current.x * next.y) - (next.x * current.y)
            }

            return abs(sum) / 2f
        }

        private fun integratePathIntoShape(shape: List<Offset>, path: List<Offset>): List<Offset> {
            if (shape.size < 5 || path.size < 3) return shape

            val pathStart = path.first()
            val pathEnd = path.last()

            var startIndex = -1
            var endIndex = -1
            var minStartDist = Float.MAX_VALUE
            var minEndDist = Float.MAX_VALUE

            for (i in shape.indices) {
                val distStart = shape[i].distanceSquaredTo(pathStart)
                if (distStart < minStartDist) {
                    minStartDist = distStart
                    startIndex = i
                }

                val distEnd = shape[i].distanceSquaredTo(pathEnd)
                if (distEnd < minEndDist) {
                    minEndDist = distEnd
                    endIndex = i
                }
            }

            if (startIndex == -1 || endIndex == -1) return shape

            val modifiedShape = mutableListOf<Offset>()

            var current = endIndex
            while (current != startIndex) {
                modifiedShape.add(shape[current])
                current = (current + 1) % shape.size
            }
            modifiedShape.add(shape[startIndex])

            modifiedShape.addAll(path)

            return modifiedShape
        }

        /**
         * Determines if a list of offsets represents a clockwise or counter-clockwise path.
         *
         * @param offsets The sequence of points making up the closed path.
         * @param isScreenCoordinates True if Y-axis points downwards (e.g., Android Canvas, Compose),
         *                            False for standard Cartesian (Y-axis points upwards).
         * @return True if Clockwise, False if Counter-Clockwise.
         */
        private fun isClockwise(offsets: List<Offset>, isScreenCoordinates: Boolean = true): Boolean {
            if (offsets.size < 3) return false // A path needs at least 3 points to have an orientation

            var signedArea = 0f
            for (i in offsets.indices) {
                val current = offsets[i]
                val next = offsets[(i + 1) % offsets.size] // Wrap around to the start

                // Shoelace formula component: (x1 * y2) - (x2 * y1)
                signedArea += current.x * next.y - next.x * current.y
            }

            // The signed area is half of the accumulated sum
            signedArea /= 2f

            if (abs(signedArea) < 1e-5) {
                val start = offsets.first()
                val end = offsets.last()

                return when {
                    // Horizontal or diagonal movement: compare X coordinates
                    end.x > start.x -> false   // Left to right
                    end.x < start.x -> true  // Right to left

                    // Vertical movement (X is equal): compare Y coordinates
                    else -> if (isScreenCoordinates) end.y > start.y else end.y < start.y
                }
            }

            // Coordinate system adjustment:
            // - Screen Coordinates (Y-down): Positive area = Clockwise, Negative = Counter-Clockwise
            // - Cartesian Coordinates (Y-up): Positive area = Counter-Clockwise, Negative = Clockwise
            return if (isScreenCoordinates) signedArea > 0 else signedArea < 0
        }

        /**
         * Determines if two line segments intersect using the orientation (cross-product) method.
         */
        private fun doSegmentsIntersect(p1: Offset, q1: Offset, p2: Offset, q2: Offset): Boolean {
            val o1 = orientation(p1, q1, p2)
            val o2 = orientation(p1, q1, q2)
            val o3 = orientation(p2, q2, p1)
            val o4 = orientation(p2, q2, q1)

            // General case: segments straddle each other
            if (o1 != o2 && o3 != o4) return true

            // Special collinear cases: endpoints lie directly on the other segment
            if (o1 == 0 && onSegment(p1, p2, q1)) return true
            if (o2 == 0 && onSegment(p1, q2, q1)) return true
            if (o3 == 0 && onSegment(p2, p1, q2)) return true
            if (o4 == 0 && onSegment(p2, q1, q2)) return true

            return false
        }

        /**
         * Finds the orientation of an ordered triplet (p, q, r).
         * Returns: 0 -> Collinear, 1 -> Clockwise, 2 -> Counterclockwise
         */
        private fun orientation(p: Offset, q: Offset, r: Offset): Int {
            val value = (q.y - p.y) * (r.x - q.x) - (q.x - p.x) * (r.y - q.y)
            return when {
                abs(value) < 1e-9 -> 0 // Epsilon handles floating-point inaccuracies
                value > 0 -> 1
                else -> 2
            }
        }

        /**
         * Checks if point q lies on segment pr (assuming p, q, and r are collinear).
         */
        private fun onSegment(p: Offset, q: Offset, r: Offset): Boolean =
            q.x <= max(p.x, r.x) && q.x >= min(p.x, r.x) &&
                    q.y <= max(p.y, r.y) && q.y >= min(p.y, r.y)
    }

    private var nano: Long = 0

    private val data: MutableMap<Uuid, Player> = mutableMapOf()
    private val body: MutableMap<Uuid, List<Offset>> = mutableMapOf()
    private val angle: MutableMap<Uuid, Angle> = mutableMapOf()
    private val position: MutableMap<Uuid, Offset> = mutableMapOf()
    private val livePath: MutableMap<Uuid, MutableList<Offset>> = mutableMapOf()

    private val desiredAngle = ConcurrentHashMap<Uuid, Angle>()
    private val bodyArea: MutableMap<Uuid, Float> = mutableMapOf()

    // New players or removed players will be stored here until the next tick clears them
    private val newPlayer = mutableListOf<Uuid>()
    private val removedPlayer = mutableListOf<Uuid>()

    private val _gameUpdateFlow = MutableSharedFlow<GameUpdate>(
        replay = 10,
        extraBufferCapacity = 60,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val gameUpdateFlow = _gameUpdateFlow.asSharedFlow()

    @OptIn(ExperimentalCoroutinesApi::class, DelicateCoroutinesApi::class)
    fun CoroutineScope.gameLoop(
        dispatcher: CoroutineDispatcher = newSingleThreadContext("GameLoop")
    ): Job = launch(dispatcher) {
        val nsPerTick = 1_000_000_000L / TPS
        var nextTickTime = System.nanoTime()

        while (isActive) {
            val gameUpdate = tick(nextTickTime)
            _gameUpdateFlow.emit(gameUpdate)

            newPlayer.clear()
            removedPlayer.clear()

            nextTickTime += nsPerTick
            val sleepNs = nextTickTime - System.nanoTime()

            if (sleepNs > 0) delay(sleepNs.nanoseconds)
            else if (sleepNs < -nsPerTick * 5) nextTickTime =
                System.nanoTime() // Reset clock if server fell more than 5 ticks behind
        }
    }.apply {
        invokeOnCompletion { (dispatcher as? CloseableCoroutineDispatcher)?.close() }
    }

    fun toGameState(): GameState = GameState(
        boardRadius = BOARD_RADIUS,
        nano = this.nano,
        data = this.data.toMap(),
        body = this.body.toMap(),
        position = this.position.toMap(),
        livePath = this.livePath.mapValues { (_, value) -> value.toList() }
    )

    fun hasPlayer(uuid: Uuid): Boolean = position[uuid] != null

    @OptIn(ExperimentalUuidApi::class)
    fun newPlayer(player: Player): Uuid {
        val uuid = Uuid.generateV7()

        var playerPosition: Offset = randomPointInCircle()
//        do {
//            playerPosition = randomPointInCircle()
//        } while (!body.values.toList().any(playerPosition::isPointInPolygon) || !body.values.isEmpty())

        val playerAngle = Angle(Random.nextInt(360).toFloat())

        body[uuid] = generateCircleOffsets(center = playerPosition)
        angle[uuid] = playerAngle
        position[uuid] = playerPosition
        livePath[uuid] = mutableListOf()

        desiredAngle[uuid] = playerAngle
        bodyArea[uuid] = calculatePolygonArea(body[uuid]!!)

        // Set data last so it doesn't go in update loop until everything else is initialized
        data[uuid] = player
        newPlayer.add(uuid)

        return uuid
    }

    /**
     * Update desired angle, `-1f` for setting the current angle as desired i.e. stop modifying the angle.
     *
     * @param uuid The Uuid of the player
     * @param degree The angle in degrees between 0 and 360
     */
    fun updateDesiredAngle(uuid: Uuid, degree: Float) {
        if (degree == -1f) desiredAngle[uuid] = angle[uuid] ?: Angle.ZERO
        else desiredAngle[uuid] = Angle(degree)
    }

    fun removePlayer(playerId: Uuid) {
        data -= playerId
        removedPlayer.add(playerId)

        body -= playerId
        angle -= playerId
        position -= playerId
        livePath -= playerId
        desiredAngle -= playerId
    }

    private fun tick(time: Long): GameUpdate {
        val oldPositions = position.toMap()

        for (player in oldPositions.keys) {
            updateAngle(player)
            updatePosition(player)
        }

        for (player in oldPositions.keys) {
            val oldPlayerPosition = oldPositions[player] ?: continue
            val currentPlayerPosition = position[player] ?: continue

            livePath.mapValues { (uuid, livePathOffsets) -> livePathOffsets.dropLast(if (uuid == player) 2 else 0) } // Create a copy
                .mapValues { (_, livePathOffsets) -> livePathOffsets.filter { it.x in oldPlayerPosition.x `+-` SPEED * 2 && it.y in oldPlayerPosition.y `+-` SPEED * 2 } } // Only keep the part of the path which can be reached
                .filterValues { it.size >= 2 } // Filter any empty lists
                .forEach { (uuid, offsets) ->
                    for (i in 0 until offsets.size - 1) if (
                        doSegmentsIntersect(
                            p1 = oldPlayerPosition,
                            q1 = currentPlayerPosition,
                            p2 = offsets[i],
                            q2 = offsets[i + 1]
                        )
                    ) removePlayer(uuid)
                }
        }

        val livePathUpdates = mutableMapOf<Uuid, Offset>()
        val bodyUpdates = mutableMapOf<Uuid, List<Offset>>()

        for (player in data.keys) {
            val playerPosition = position[player]!!
            val currentBody = body[player]!!.toList()
            val isPlayerInBody = playerPosition.isPointInPolygon(currentBody)

            val playerLivePath = livePath[player]!!

            if (!isPlayerInBody) {
                val livePathUpdate = if (playerLivePath.isEmpty()) oldPositions[player]!! else playerPosition

                playerLivePath.add(livePathUpdate)
                livePathUpdates[player] = livePathUpdate
                continue
            }

            val pathCopy = playerLivePath.toList()
            val pathCopyReversed = pathCopy.reversed()
            playerLivePath.clear()

            val entersPlayers = body.filterValues { bodyOffsets -> pathCopy.any { it.isPointInPolygon(bodyOffsets) } }
            for ((uuid, bodyOffsets) in entersPlayers) {
                if (uuid == player) continue

                if (position[uuid]!!.isPointInPolygon(pathCopy)) {
                    removePlayer(uuid)
                    continue
                }

                var currentList: MutableList<Offset>? = null
                for (offset in pathCopy) {
                    if (offset.isPointInPolygon(bodyOffsets)) {
                        if (currentList == null) currentList = mutableListOf(offset)
                        else currentList.add(offset)
                    } else if (currentList != null) {
                        // reverse integrate will disintegrate
                        val currentListCopy = currentList.apply { if (isClockwise(this)) reverse() }.toList()
                        body[uuid] = integratePathIntoShape(body[uuid]!!, currentListCopy)

                        bodyUpdates[uuid] = body[uuid]!!.toList()

                        currentList = null
                    }
                }
            }

            val pathIntegratedBody = integratePathIntoShape(currentBody, pathCopy)
            val pathIntegratedBodyArea = calculatePolygonArea(pathIntegratedBody)
            val reversePathIntegratedBody = integratePathIntoShape(currentBody, pathCopyReversed)
            val reversePathIntegratedBodyArea = calculatePolygonArea(reversePathIntegratedBody)

            if (pathIntegratedBodyArea >= reversePathIntegratedBodyArea) {
                body[player] = pathIntegratedBody
                bodyArea[player] = pathIntegratedBodyArea
            } else {
                body[player] = reversePathIntegratedBody
                bodyArea[player] = reversePathIntegratedBodyArea
            }

            bodyUpdates[player] = body[player]!!.toList()
        }

        return GameUpdate(
            nano = time,
            removed = removedPlayer.toList(),
            data = data.filterKeys(newPlayer::contains),
            body = bodyUpdates,
            position = position.toMap(),
            livePath = livePathUpdates
        )
    }

    private fun updateAngle(player: Uuid) {
        val targetAngle = desiredAngle[player]!!
        val currentAngle = angle[player]!!

        if (targetAngle == currentAngle) return

        var delta = targetAngle.degrees - currentAngle.degrees

        if (delta > 180) delta -= 360
        else if (delta < -180) delta += 360

        if (abs(delta) <= ANGULAR_ACCELERATION) angle[player] = targetAngle
        else angle[player] = currentAngle + sign(delta) * ANGULAR_ACCELERATION
    }

    private fun updatePosition(player: Uuid) {
        val playerAngle = angle[player]!!

        val velocityX = cos(playerAngle.radians) * SPEED
        val velocityY = -sin(playerAngle.radians) * SPEED

        val currentPosition = position[player]!!
        val nextX = currentPosition.x + velocityX
        val nextY = currentPosition.y + velocityY

        val distanceFromCenter = hypot(nextX, nextY)
        val scale = BOARD_RADIUS / distanceFromCenter
        position[player] =
            if (distanceFromCenter > BOARD_RADIUS) Offset(nextX * scale, nextY * scale) else Offset(nextX, nextY)
    }
}

infix fun Float.`+-`(delta: Float): ClosedFloatingPointRange<Float> = (this - delta)..(this + delta)
