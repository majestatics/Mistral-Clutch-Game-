package com.majestatics.clutchgame.sim

import kotlin.math.max

/**
 * Static vehicle parameters for the MVP single-car model.
 * Pedal convention everywhere: 0f = fully released, 1f = fully pressed.
 */
data class VehicleSpec(
    val massKg: Float = 1200f,
    val wheelRadiusM: Float = 0.30f,
    val finalDriveRatio: Float = 3.9f,
    val maxEngineTorqueNm: Float = 180f,
    val peakTorqueRpm: Float = 2000f,
    val idleRpm: Float = 900f,
    val stallRpm: Float = 650f,
    val maxRpm: Float = 6000f,
    val engineFrictionTorqueNm: Float = 25f,
    val engineInertiaKgM2: Float = 0.30f,
    val maxClutchTorqueNm: Float = 450f,
    /** Pedal position at which clutch torque transfer begins (lower bound of the bite zone). */
    val clutchBiteStart: Float = 0.20f,
    /** Pedal position at which the clutch is fully locked (upper bound of the bite zone). */
    val clutchBiteEnd: Float = 0.55f,
    val rollingResistanceCoeff: Float = 0.015f,
    /** Tyre grip: maximum traction force = tireGripCoeff * normal force. */
    val tireGripCoeff: Float = 0.5f,
    /** Aerodynamic drag: F = aeroDragCoeff * v^2. */
    val aeroDragCoeff: Float = 0.42f,
    val maxBrakeForceN: Float = 9000f,
    val gravity: Float = 9.81f
) {
    /** Simple quadratic torque curve peaking at [peakTorqueRpm], never below 15% of peak. */
    fun torqueCurve(rpm: Float): Float {
        val x = (rpm - peakTorqueRpm) / peakTorqueRpm
        val factor = (1f - x * x).coerceIn(0.15f, 1f)
        return maxEngineTorqueNm * factor
    }

    /**
     * Clutch engagement in [0, 1] derived from the clutch pedal position.
     * 0 = fully open (pedal at/above [clutchBiteEnd]), 1 = fully locked (pedal at/below
     * [clutchBiteStart]). Between the two lies the bite-point (Schleifpunkt) zone; the
     * squared response gives a gentle initial bite and a firm lock at the top of the zone.
     */
    fun clutchEngagement(clutchPedal: Float): Float {
        val t = ((clutchBiteEnd - clutchPedal) / (clutchBiteEnd - clutchBiteStart))
            .coerceIn(0f, 1f)
        return t * t
    }

    /** Torque capacity of the clutch at a given pedal position. */
    fun clutchCapacityNm(clutchPedal: Float): Float =
        maxClutchTorqueNm * clutchEngagement(clutchPedal)

    /** Idle speed governor: gentle boost below idle rpm when the driver is off the throttle. */
    fun idleBoostTorqueNm(rpm: Float, throttle: Float): Float {
        if (throttle >= 0.05f || rpm >= idleRpm) return 0f
        return max(0f, (idleRpm - rpm) * 2f).coerceAtMost(60f)
    }
}
