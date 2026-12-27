package com.majestatics.clutchgame.sim

/** A speed-limit zone along the terrain. */
data class SpeedZone(val startM: Float, val endM: Float, val limitKmh: Float)

/** A stop sign: the car must come to a halt at [lineM] before crossing it. */
data class StopSign(val lineM: Float)

/** A traffic light at [lineM] with a repeating red/green cycle. */
data class TrafficLight(
    val lineM: Float,
    val redSeconds: Float,
    val cycleSeconds: Float,
    val offsetSeconds: Float = 0f
) {
    fun isRed(elapsedSeconds: Float): Boolean {
        val t = (elapsedSeconds + offsetSeconds) % cycleSeconds
        return t < redSeconds
    }
}

/** Immutable description of one training level. */
data class LevelDefinition(
    val id: String,
    val name: String,
    val brief: String,
    val terrain: TerrainProfile,
    /** Distance along the terrain where the car is placed at standstill. */
    val startDistanceM: Float = 0f,
    val speedZones: List<SpeedZone> = emptyList(),
    val defaultSpeedLimitKmh: Float = 50f,
    val stopSigns: List<StopSign> = emptyList(),
    val trafficLights: List<TrafficLight> = emptyList(),
    val rollbackWarnM: Float = 0.3f,
    val rollbackFailM: Float = 1.0f,
    /** Sandbox levels disable violations and failures for free practice. */
    val sandbox: Boolean = false
)

/** End-of-level breakdown: stars plus every error category. */
data class LevelResult(
    val stars: Int,
    val failed: Boolean,
    val failReason: String?,
    val stallCount: Int,
    val violations: List<String>,
    val maxRollbackM: Float,
    val speedingSeconds: Float,
    val elapsedSeconds: Float
)

/**
 * Watches a [Simulator] and turns its telemetry into violations, failures and a
 * 1-3 star rating at level completion.
 */
class LevelEvaluator(private val level: LevelDefinition) {

    var elapsedSeconds: Float = 0f
        private set
    var stallCount: Int = 0
        private set
    var maxRollbackM: Float = 0f
        private set
    var speedingSeconds: Float = 0f
        private set
    val violations: List<String> get() = _violations
    var failed: Boolean = false
        private set
    var failReason: String? = null
        private set
    var finished: Boolean = false
        private set
    var stars: Int = 0
        private set

    private val _violations = mutableListOf<String>()
    private val stoppedAtSign = mutableSetOf<Int>()
    private var prevDistanceM = Float.NaN
    private var prevStalled = false

    fun currentLimitKmh(distanceM: Float): Float =
        level.speedZones.firstOrNull { distanceM >= it.startM && distanceM <= it.endM }?.limitKmh
            ?: level.defaultSpeedLimitKmh

    fun update(state: VehicleState, dt: Float) {
        if (finished) return
        elapsedSeconds += dt

        if (state.engineStalled && !prevStalled) {
            stallCount++
            // A stall ends the level immediately.
            fail("Engine stalled")
            return
        }
        prevStalled = state.engineStalled
        maxRollbackM = maxOf(maxRollbackM, state.maxRollbackM)

        level.stopSigns.forEachIndexed { index, sign ->
            if (kotlin.math.abs(state.speedMps) < 0.2f &&
                state.distanceM >= sign.lineM - 4f && state.distanceM <= sign.lineM
            ) {
                stoppedAtSign += index
            }
        }

        if (!level.sandbox) {
            val limit = currentLimitKmh(state.distanceM)
            if (state.speedKmh > limit + 3f) {
                speedingSeconds += dt
                addViolation("Speeding (limit $limit km/h)")
            }
        }

        if (prevDistanceM.isFinite()) {
            level.stopSigns.forEachIndexed { index, sign ->
                val crossed = prevDistanceM < sign.lineM && state.distanceM >= sign.lineM
                if (crossed && index !in stoppedAtSign && state.speedMps >= 0.5f) {
                    addViolation("Failed to stop at stop sign ${index + 1}")
                }
            }
            level.trafficLights.forEachIndexed { index, light ->
                val crossed = prevDistanceM < light.lineM && state.distanceM >= light.lineM
                if (crossed && light.isRed(elapsedSeconds)) {
                    addViolation("Ran red light ${index + 1}")
                    fail("Ran a red light")
                }
            }
        }
        prevDistanceM = state.distanceM

        if (!level.sandbox && maxRollbackM > level.rollbackFailM) {
            fail("Too much roll-back (%.1f m)".format(maxRollbackM))
        }

        if (state.distanceM >= level.terrain.lengthM - 0.5f) {
            finished = true
            computeStars()
        }
    }

    private fun addViolation(message: String) {
        if (message !in _violations) _violations += message
    }

    private fun fail(reason: String) {
        failed = true
        finished = true
        failReason = reason
        stars = 0
    }

    private fun computeStars() {
        var errorPoints = stallCount + _violations.size
        if (maxRollbackM > level.rollbackWarnM) errorPoints++
        if (speedingSeconds > 1.5f) errorPoints++
        stars = when {
            errorPoints == 0 -> 3
            errorPoints <= 2 -> 2
            else -> 1
        }
    }

    fun result(): LevelResult = LevelResult(
        stars = stars,
        failed = failed,
        failReason = failReason,
        stallCount = stallCount,
        violations = violations.toList(),
        maxRollbackM = maxRollbackM,
        speedingSeconds = speedingSeconds,
        elapsedSeconds = elapsedSeconds
    )
}
