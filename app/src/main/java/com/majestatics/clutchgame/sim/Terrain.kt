package com.majestatics.clutchgame.sim

/** A flat or sloped road segment. [gradientPct] is rise/run in percent (10 = 10% incline). */
data class TerrainSegment(val lengthM: Float, val gradientPct: Float) {
    val gradient: Float get() = gradientPct / 100f
}

/**
 * 1D terrain profile along the direction of travel. The car's [distanceM] may become
 * negative during a roll-back before the start line; the first segment then applies.
 */
class TerrainProfile(private val segments: List<TerrainSegment>) {

    init {
        require(segments.isNotEmpty()) { "Terrain needs at least one segment" }
    }

    val lengthM: Float = segments.sumOf { it.lengthM.toDouble() }.toFloat()

    fun segmentAt(distanceM: Float): TerrainSegment {
        var cursor = 0f
        for (segment in segments) {
            cursor += segment.lengthM
            if (distanceM < cursor) return segment
        }
        return segments.last()
    }

    /** Road gradient (rise/run) at [distanceM]. Positive = uphill. */
    fun gradientAt(distanceM: Float): Float = segmentAt(distanceM).gradient

    /** Elevation relative to the start of the profile, integrated along the segments. */
    fun elevationAt(distanceM: Float): Float {
        var cursor = 0f
        var elevation = 0f
        for (segment in segments) {
            val covered = (distanceM - cursor).coerceIn(0f, segment.lengthM)
            elevation += covered * segment.gradient
            cursor += segment.lengthM
            if (distanceM <= cursor) break
        }
        return elevation
    }

    companion object {
        fun flat(lengthM: Float): TerrainProfile =
            TerrainProfile(listOf(TerrainSegment(lengthM, 0f)))
    }
}
